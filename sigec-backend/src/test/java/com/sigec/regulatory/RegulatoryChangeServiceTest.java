package com.sigec.regulatory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.security.access.AccessDeniedException;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.sigec.access.JdbcIdentityPermissions;
import com.sigec.regulatory.RegulatoryChangeService.Recipient;
import com.sigec.regulatory.RuleDefinitionValidator.Kind;
import com.sigec.regulatory.RuleDefinitionValidator.ValueType;

class RegulatoryChangeServiceTest {
    private static final String ISSUER = "https://id.example.test/realms/sigec";
    private static final String DSL = """
            {"schemaVersion":1,"parameters":[],
             "conditions":[{"literal":{"type":"BOOLEAN","value":true}}],
             "exemptions":[],"formula":{"fact":"base"}}
            """;
    private static final Instant BEFORE_DUE = Instant.parse("2026-12-30T12:00:00Z");
    private static final Instant DUE = Instant.parse("2027-01-01T00:00:01Z");

    @Test
    void submissionApprovalAndIdempotentActivationKeepAuditAndOutboxAtomic() throws Exception {
        try (PostgreSQLContainer database = new PostgreSQLContainer("postgres:18.7")
                .withDatabaseName("sigec_regulatory_cycle")
                .withUsername("sigec_migrator")
                .withPassword(UUID.randomUUID().toString())) {
            database.start();
            Flyway previous = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("009").load();
            assertThat(previous.migrate().migrationsExecuted).isEqualTo(9);
            Flyway current = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("010").load();
            assertThat(current.migrate().migrationsExecuted).isEqualTo(1);
            current.validate();

            PGSimpleDataSource source = new PGSimpleDataSource();
            source.setURL(database.getJdbcUrl());
            source.setUser(database.getUsername());
            source.setPassword(database.getPassword());
            PGSimpleDataSource regulatory = roleSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword(), "sigec_regulatory_service");
            PGSimpleDataSource identityReader = roleSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword(), "sigec_identity_reader");
            AtomicBoolean noRecipients = new AtomicBoolean();
            try (Connection connection = source.getConnection(); Statement sql = connection.createStatement()) {
                UUID country = id(sql, "INSERT INTO ref.country(code,name,active) "
                        + "VALUES ('ZZ','Synthetic country',true) RETURNING id");
                UUID currency = id(sql, "INSERT INTO ref.currency(code,name,minor_units,active) "
                        + "VALUES ('ZZZ','Synthetic currency',2,true) RETURNING id");
                UUID bank = id(sql, "INSERT INTO org.institution(code,name,kind,status,country_id) "
                        + "VALUES ('SYN_BANK','Synthetic bank','BANK','ACTIVE','" + country + "') RETURNING id");
                UUID scope = id(sql, "INSERT INTO access.scope(kind,institution_id) "
                        + "VALUES ('INSTITUTION','" + bank + "') RETURNING id");
                UUID maker = person(sql, "Synthetic maker");
                UUID checker = person(sql, "Synthetic checker");
                UUID makerAccount = account(sql, maker, "maker");
                UUID makerAlternate = account(sql, maker, "maker-alternate");
                UUID checkerAccount = account(sql, checker, "checker");
                UUID makerRole = role(sql, "REG_MAKER");
                UUID checkerRole = role(sql, "REG_CHECKER");
                UUID approveRole = role(sql, "REG_MAKER_ALTERNATE");
                UUID submit = permission(sql, "SUBMIT");
                UUID approve = permission(sql, "APPROVE");
                rolePermission(sql, makerRole, submit);
                rolePermission(sql, checkerRole, approve);
                rolePermission(sql, approveRole, approve);
                grant(sql, makerAccount, makerRole, scope);
                grant(sql, makerAlternate, approveRole, scope);
                grant(sql, checkerAccount, checkerRole, scope);
                UUID legal = id(sql, "INSERT INTO reg.legal_text(authority,reference,article,published_on,"
                        + "source,digest) VALUES ('Synthetic authority','Synthetic text','1','2026-12-01',"
                        + "'Synthetic source',repeat('c',64)) RETURNING id");
                UUID rule = id(sql, "INSERT INTO reg.rule(code,family,description,result_type) "
                        + "VALUES ('SYN_LIMIT','LIMIT','Synthetic limit','MONEY') RETURNING id");
                Draft first = draft(sql, rule, bank, currency, legal, maker, 1);
                simulation(sql, connection, first);

                RuleDefinitionValidator validator = new RuleDefinitionValidator(
                        Map.of("base", new ValueType(Kind.MONEY, "ZZZ")), Set.of("ZZZ"));
                RegulatoryChangeService.RecipientPlan recipients = (ignored, versionId, eventType) ->
                        noRecipients.get() ? List.of() : List.of(new Recipient(bank, "reviewer@example.test"));
                RegulatoryChangeService service = service(regulatory, identityReader, validator, recipients,
                        BEFORE_DUE);
                String digest = service.submit(first.request, ISSUER, "maker", "Synthetic submission", UUID.randomUUID());
                assertThat(digest).hasSize(64);
                assertThat(value(sql, "SELECT status FROM reg.rule_version WHERE id='" + first.version + "'"))
                        .isEqualTo("SUBMITTED");
                assertThat(value(sql, "SELECT submitted_digest FROM reg.change_request WHERE id='"
                        + first.request + "'")).isEqualTo(digest);
                assertThatThrownBy(() -> sql.execute("UPDATE reg.rule_version SET dsl='{}'::jsonb WHERE id='"
                        + first.version + "'"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> sql.execute("INSERT INTO reg.rule_scope(version_id) VALUES ('"
                        + first.version + "')"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> sql.execute("UPDATE reg.simulation SET status='FAIL' WHERE request_id='"
                        + first.request + "'"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> service.approve(first.request, ISSUER, "maker-alternate",
                        "Self approval", UUID.randomUUID())).isInstanceOf(AccessDeniedException.class);
                assertThat(value(sql, "SELECT count(*) FROM reg.decision")).isEqualTo("0");
                try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
                    CountDownLatch start = new CountDownLatch(1);
                    Future<Boolean> left = executor.submit(() -> approveOnce(service, first.request, start));
                    Future<Boolean> right = executor.submit(() -> approveOnce(service, first.request, start));
                    start.countDown();
                    assertThat(List.of(left.get(), right.get())).containsExactlyInAnyOrder(true, false);
                }
                assertThat(value(sql, "SELECT count(*) FROM reg.decision WHERE request_id='" + first.request + "'"))
                        .isEqualTo("1");
                assertThat(value(sql, "SELECT status FROM reg.rule_version WHERE id='" + first.version + "'"))
                        .isEqualTo("APPROVED_SCHEDULED");
                assertThat(value(sql, "SELECT status FROM reg.activation WHERE request_id='" + first.request + "'"))
                        .isEqualTo("PENDING");
                assertThatThrownBy(() -> service.activateDue(first.request, UUID.randomUUID()))
                        .isInstanceOf(IllegalStateException.class).hasMessageContaining("Date d'effet");
                RegulatoryChangeService scheduler = service(regulatory, identityReader, validator, recipients, DUE);
                assertThat(scheduler.activateDue(first.request, UUID.randomUUID())).isTrue();
                assertThat(scheduler.activateDue(first.request, UUID.randomUUID())).isFalse();
                assertThat(value(sql, "SELECT status FROM reg.rule_version WHERE id='" + first.version + "'"))
                        .isEqualTo("ACTIVE");
                assertThat(value(sql, "SELECT count(*) FROM audit.event WHERE object_id='" + first.version + "'"))
                        .isEqualTo("3");
                assertThat(value(sql, "SELECT count(*) FROM audit.detail d JOIN audit.event e ON e.id=d.event_id "
                        + "WHERE e.object_id='" + first.version + "'"))
                        .isEqualTo("18");
                assertThat(value(sql, "SELECT count(*) FROM notify.outbox WHERE object_id='" + first.version + "'"))
                        .isEqualTo("3");
                assertThatThrownBy(() -> sql.execute("UPDATE reg.rule_version SET priority=9 WHERE id='"
                        + first.version + "'"))
                        .isInstanceOf(SQLException.class);
                assertThatThrownBy(() -> sql.execute("UPDATE reg.legal_text SET reference='Changed' WHERE id='"
                        + legal + "'"))
                        .isInstanceOf(SQLException.class);

                Draft second = draft(sql, rule, bank, currency, legal, maker, 2);
                simulation(sql, connection, second);
                service.submit(second.request, ISSUER, "maker", "Synthetic conflict", UUID.randomUUID());
                assertThatThrownBy(() -> service.approve(second.request, ISSUER, "checker",
                        "Conflicting approval", UUID.randomUUID()))
                        .isInstanceOf(IllegalStateException.class).hasMessageContaining("Conflit");
                assertThat(value(sql, "SELECT status FROM reg.change_request WHERE id='" + second.request + "'"))
                        .isEqualTo("SUBMITTED");
                service.reject(second.request, ISSUER, "checker", "Synthetic rejection", UUID.randomUUID());
                assertThat(value(sql, "SELECT status FROM reg.rule_version WHERE id='" + second.version + "'"))
                        .isEqualTo("REJECTED");
                assertThat(value(sql, "SELECT count(*) FROM reg.activation WHERE request_id='" + second.request + "'"))
                        .isEqualTo("0");

                Draft third = draft(sql, rule, bank, currency, legal, maker, 3);
                simulation(sql, connection, third);
                try (Connection tamper = regulatory.getConnection(); Statement direct = tamper.createStatement()) {
                    tamper.setAutoCommit(false);
                    direct.execute("UPDATE reg.change_request SET status='SUBMITTED',"
                            + "submitted_digest=repeat('0',64) WHERE id='" + third.request + "'");
                    assertThatThrownBy(() -> direct.execute("UPDATE reg.rule_version "
                            + "SET status='SUBMITTED',digest=repeat('0',64) WHERE id='" + third.version + "'"))
                            .isInstanceOf(SQLException.class);
                    tamper.rollback();
                }
                noRecipients.set(true);
                assertThatThrownBy(() -> service.submit(third.request, ISSUER, "maker",
                        "Missing notification", UUID.randomUUID()))
                        .isInstanceOf(IllegalStateException.class).hasMessageContaining("Destinataires");
                assertThat(value(sql, "SELECT status FROM reg.rule_version WHERE id='" + third.version + "'"))
                        .isEqualTo("DRAFT");
                noRecipients.set(false);
                sql.execute("CREATE FUNCTION fail_reg_outbox() RETURNS trigger LANGUAGE plpgsql AS $$ "
                        + "BEGIN RAISE EXCEPTION 'Synthetic outbox failure'; END $$");
                sql.execute("CREATE TRIGGER fail_reg_outbox BEFORE INSERT ON notify.outbox "
                        + "FOR EACH ROW EXECUTE FUNCTION fail_reg_outbox()");
                assertThatThrownBy(() -> service.submit(third.request, ISSUER, "maker",
                        "Outbox failure", UUID.randomUUID()))
                        .isInstanceOf(RuntimeException.class);
                assertThat(value(sql, "SELECT status FROM reg.rule_version WHERE id='" + third.version + "'"))
                        .isEqualTo("DRAFT");
                assertThat(value(sql, "SELECT count(*) FROM audit.event WHERE object_id='" + third.version + "'"))
                        .isEqualTo("0");

                sql.execute("SET ROLE sigec_regulatory_service");
                assertThat(value(sql, "SELECT count(*) FROM reg.rule_version")).isEqualTo("3");
                assertThatThrownBy(() -> sql.execute("UPDATE reg.rule_version SET dsl='{}'::jsonb WHERE id='"
                        + first.version + "'"))
                        .isInstanceOf(SQLException.class)
                        .extracting(error -> ((SQLException) error).getSQLState()).isEqualTo("42501");
                sql.execute("RESET ROLE");
            }
        }
    }

    private static RegulatoryChangeService service(DataSource regulatory, DataSource identityReader,
            RuleDefinitionValidator validator, RegulatoryChangeService.RecipientPlan plan, Instant now) {
        return new RegulatoryChangeService(regulatory, new JdbcIdentityPermissions(identityReader),
                (ruleCode, dsl) -> validator.validate(dsl), plan, Clock.fixed(now, ZoneOffset.UTC));
    }

    private static boolean approveOnce(RegulatoryChangeService service, UUID requestId,
            CountDownLatch start) throws InterruptedException {
        start.await();
        try {
            service.approve(requestId, ISSUER, "checker", "Synthetic approval", UUID.randomUUID());
            return true;
        } catch (AccessDeniedException | IllegalStateException | SQLException expected) {
            return false;
        }
    }

    private static PGSimpleDataSource roleSource(String url, String user, String password, String role) {
        PGSimpleDataSource source = new PGSimpleDataSource() {
            @Override
            public Connection getConnection() throws SQLException {
                Connection connection = super.getConnection();
                try (Statement statement = connection.createStatement()) {
                    statement.execute("SET ROLE " + role);
                    return connection;
                } catch (SQLException failure) {
                    connection.close();
                    throw failure;
                }
            }
        };
        source.setURL(url);
        source.setUser(user);
        source.setPassword(password);
        return source;
    }

    private static Draft draft(Statement sql, UUID rule, UUID bank, UUID currency, UUID legal,
            UUID maker, int number) throws SQLException {
        UUID version = id(sql, "INSERT INTO reg.rule_version(rule_id,version,status,effective_from,effective_to,"
                + "priority,digest,dsl,dsl_version,reference_date_kind,effective_zone) VALUES ('" + rule
                + "'," + number + ",'DRAFT','2027-01-01','2027-02-01',5,repeat('0',64),'" + DSL
                + "'::jsonb,'1','CONTRACT','UTC') RETURNING id");
        sql.execute("INSERT INTO reg.rule_scope(version_id,institution_id,operation_kind,currency_id) "
                + "VALUES ('" + version + "','" + bank + "','TRANSFER','" + currency + "')");
        sql.execute("INSERT INTO reg.legal_reference(version_id,text_id,article) "
                + "VALUES ('" + version + "','" + legal + "','1')");
        UUID request = id(sql, "INSERT INTO reg.change_request(version_id,action,status,reason,"
                + "submitted_digest,effective_on,maker_id) VALUES ('" + version + "','UPDATE',"
                + "'DRAFT','Synthetic draft',repeat('0',64),'2027-01-01','" + maker + "') RETURNING id");
        return new Draft(version, request);
    }

    private static void simulation(Statement sql, Connection connection, Draft draft) throws SQLException {
        String digest = new RegulatoryFingerprint().compute(connection, draft.version);
        sql.execute("INSERT INTO reg.simulation(request_id,context,result,tested_digest,status) "
                + "VALUES ('" + draft.request + "','{}'::jsonb,'{}'::jsonb,'" + digest + "','PASS')");
    }

    private static UUID person(Statement sql, String name) throws SQLException {
        return id(sql, "INSERT INTO access.person(display_name,status) VALUES ('" + name
                + "','ACTIVE') RETURNING id");
    }

    private static UUID account(Statement sql, UUID person, String subject) throws SQLException {
        return id(sql, "INSERT INTO access.account(person_id,issuer,subject,kind,status) VALUES ('"
                + person + "','" + ISSUER + "','" + subject + "','HUMAN','ACTIVE') RETURNING id");
    }

    private static UUID role(Statement sql, String code) throws SQLException {
        return id(sql, "INSERT INTO access.role(code,label,status) VALUES ('" + code + "','Synthetic role','ACTIVE') RETURNING id");
    }

    private static UUID permission(Statement sql, String action) throws SQLException {
        return id(sql, "INSERT INTO access.permission(code,action,resource) VALUES ('REG_" + action
                + "','" + action + "','reg.change_request') RETURNING id");
    }

    private static void rolePermission(Statement sql, UUID role, UUID permission) throws SQLException {
        sql.execute("INSERT INTO access.role_permission(role_id,permission_id,valid_from) VALUES ('"
                + role + "','" + permission + "',CURRENT_TIMESTAMP - INTERVAL '1 day')");
    }

    private static void grant(Statement sql, UUID account, UUID role, UUID scope) throws SQLException {
        sql.execute("INSERT INTO access.grant_record(account_id,role_id,scope_id,valid_from,status,reason) "
                + "VALUES ('" + account + "','" + role + "','" + scope
                + "',CURRENT_TIMESTAMP - INTERVAL '1 day','ACTIVE','Synthetic grant')");
    }

    private static UUID id(Statement sql, String insert) throws SQLException {
        try (ResultSet row = sql.executeQuery(insert)) {
            row.next();
            return row.getObject(1, UUID.class);
        }
    }

    private static String value(Statement sql, String query) throws SQLException {
        try (ResultSet row = sql.executeQuery(query)) {
            row.next();
            return row.getString(1).trim();
        }
    }

    private record Draft(UUID version, UUID request) { }
}
