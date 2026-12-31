package com.sigec.regulatory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import com.sigec.access.JdbcIdentityPermissions;
import com.sigec.notification.MailpitSmtpGateway;
import com.sigec.notification.SmtpOutboxDispatcher;
import com.sigec.notification.SmtpOutboxDispatcher.DispatchResult;
import com.sigec.regulatory.DeclarativeRuleCalculator.Fact;
import com.sigec.regulatory.RuleDefinitionValidator.Kind;
import com.sigec.regulatory.RuleDefinitionValidator.ValueType;

class RegulatorySimulationNotificationTest {
    private static final String ISSUER = "https://id.example.test/realms/sigec";
    private static final String MAILPIT_IMAGE = "axllent/mailpit:v1.27.5@sha256:"
            + "5921fa3c3f0a34eb000a89ac8279d1f9d711e486a9a8fd094f7db5a1920256ab";
    private static final Clock BUSINESS_CLOCK = Clock.fixed(Instant.parse("2026-12-31T18:00:00Z"), ZoneOffset.UTC);

    @Test
    void comparesSyntheticVersionsWithoutChangingHistoryAndDeliversAfterSmtpRecovery() throws Exception {
        try (PostgreSQLContainer database = new PostgreSQLContainer("postgres:18.7")
                .withDatabaseName("sigec_regulatory_simulation")
                .withUsername("sigec_migrator")
                .withPassword(UUID.randomUUID().toString());
                GenericContainer<?> mailpit = new GenericContainer<>(DockerImageName.parse(MAILPIT_IMAGE))
                        .withExposedPorts(1025, 8025)) {
            database.start();
            mailpit.start();
            Flyway previous = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("010").load();
            assertThat(previous.migrate().migrationsExecuted).isEqualTo(10);
            Flyway current = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("011").load();
            assertThat(current.migrate().migrationsExecuted).isEqualTo(1);
            current.validate();

            PGSimpleDataSource owner = source(database.getJdbcUrl(), database.getUsername(), database.getPassword());
            DataSource regulatory = roleSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword(), "sigec_regulatory_service");
            DataSource identityReader = roleSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword(), "sigec_identity_reader");
            DataSource worker = roleSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword(), "sigec_notify_worker");
            try (Connection connection = owner.getConnection(); Statement sql = connection.createStatement()) {
                UUID country = id(sql, "INSERT INTO ref.country(code,name,active) "
                        + "VALUES ('ZZ','Synthetic country',true) RETURNING id");
                UUID currency = id(sql, "INSERT INTO ref.currency(code,name,minor_units,active) "
                        + "VALUES ('EUR','Synthetic currency',2,true) RETURNING id");
                UUID bank = id(sql, "INSERT INTO org.institution(code,name,kind,status,country_id) "
                        + "VALUES ('SYN_BANK','Synthetic bank','BANK','ACTIVE','" + country + "') RETURNING id");
                UUID foreignBank = id(sql, "INSERT INTO org.institution(code,name,kind,status,country_id) "
                        + "VALUES ('OTHER_BANK','Other synthetic bank','BANK','ACTIVE','" + country
                        + "') RETURNING id");
                UUID scope = id(sql, "INSERT INTO access.scope(kind,institution_id) "
                        + "VALUES ('INSTITUTION','" + bank + "') RETURNING id");
                UUID foreignScope = id(sql, "INSERT INTO access.scope(kind,institution_id) "
                        + "VALUES ('INSTITUTION','" + foreignBank + "') RETURNING id");
                UUID maker = person(sql, "Synthetic maker");
                UUID checker = person(sql, "Synthetic checker");
                UUID outsider = person(sql, "Synthetic outsider");
                UUID makerAccount = account(sql, maker, "maker");
                UUID checkerAccount = account(sql, checker, "checker");
                UUID outsiderAccount = account(sql, outsider, "outsider");
                UUID makerRole = role(sql, "REG_MAKER");
                UUID checkerRole = role(sql, "REG_CHECKER");
                UUID submitPermission = permission(sql, "SUBMIT");
                UUID approvePermission = permission(sql, "APPROVE");
                rolePermission(sql, makerRole, submitPermission);
                rolePermission(sql, checkerRole, approvePermission);
                grant(sql, makerAccount, makerRole, scope);
                grant(sql, checkerAccount, checkerRole, scope);
                grant(sql, outsiderAccount, checkerRole, foreignScope);
                sql.execute("INSERT INTO notify.regulatory_address(account_id,address,status) VALUES "
                        + "('" + makerAccount + "','maker@example.test','ACTIVE'),"
                        + "('" + checkerAccount + "','checker@example.test','ACTIVE'),"
                        + "('" + outsiderAccount + "','outsider@example.test','ACTIVE')");
                assertThatThrownBy(() -> sql.execute("INSERT INTO notify.regulatory_address"
                        + "(account_id,address,status) VALUES ('" + makerAccount
                        + "','real@example.com','ACTIVE')"))
                        .isInstanceOf(SQLException.class);
                policy(sql, "REG_SUBMITTED", checkerRole, scope);
                policy(sql, "REG_APPROVED", makerRole, scope);
                policy(sql, "REG_REJECTED", makerRole, scope);
                policy(sql, "REG_ACTIVATED", makerRole, scope);
                UUID legal = id(sql, "INSERT INTO reg.legal_text(authority,reference,article,published_on,"
                        + "source,digest) VALUES ('Synthetic authority','Synthetic text','1','2026-12-01',"
                        + "'Synthetic source',repeat('c',64)) RETURNING id");
                UUID rule = id(sql, "INSERT INTO reg.rule(code,family,description,result_type) "
                        + "VALUES ('SYN_RATE','RATE','Synthetic ratio','MONEY') RETURNING id");
                Draft old = draft(sql, rule, bank, currency, legal, maker, 1,
                        "2026-12-01", "2027-01-01", "0.70");
                String oldDigest = new RegulatoryFingerprint().compute(connection, old.version);
                sql.execute("INSERT INTO reg.simulation(request_id,context,result,tested_digest,status) "
                        + "VALUES ('" + old.request + "','{\"synthetic\":true}'::jsonb,'{}'::jsonb,'"
                        + oldDigest + "','PASS')");

                RuleDefinitionValidator validator = new RuleDefinitionValidator(
                        Map.of("base", new ValueType(Kind.MONEY, "EUR")), Set.of("EUR"));
                RegulatoryChangeService changes = new RegulatoryChangeService(regulatory,
                        new JdbcIdentityPermissions(identityReader), (code, dsl) -> validator.validate(dsl),
                        new JdbcRegulatoryRecipientPlan(), BUSINESS_CLOCK);
                assertThat(changes.submit(old.request, ISSUER, "maker", "Synthetic old submission",
                        UUID.randomUUID())).isEqualTo(oldDigest);
                changes.approve(old.request, ISSUER, "checker", "Synthetic old approval", UUID.randomUUID());
                assertThat(changes.activateDue(old.request, UUID.randomUUID())).isTrue();
                assertThat(value(sql, "SELECT count(*) FROM notify.outbox WHERE institution_id='" + foreignBank
                        + "'")).isEqualTo("0");

                UUID execution = id(sql, "INSERT INTO reg.execution(object_type,object_id,reference_date,"
                        + "inputs,result,rounding,engine_version,correlation_id) VALUES ('SYNTHETIC','"
                        + UUID.randomUUID() + "','2026-12-15','{}'::jsonb,"
                        + "'{\"amount\":\"420000.00\"}'::jsonb,'EXACT','test','" + UUID.randomUUID()
                        + "') RETURNING id");
                sql.execute("INSERT INTO reg.executed_version(execution_id,version_id,position,result,digest) "
                        + "VALUES ('" + execution + "','" + old.version + "',1,"
                        + "'{\"amount\":\"420000.00\"}'::jsonb,'" + oldDigest + "')");
                Draft next = draft(sql, rule, bank, currency, legal, maker, 2,
                        "2027-01-01", null, "0.80");
                DeclarativeRuleCalculator calculator = new DeclarativeRuleCalculator(
                        Map.of("base", new ValueType(Kind.MONEY, "EUR")), Set.of("EUR"));
                RegulatorySimulationService simulations = new RegulatorySimulationService(regulatory,
                        new JdbcIdentityPermissions(identityReader), calculator, BUSINESS_CLOCK);
                var blocked = simulations.compare(next.request, old.version, ISSUER, "maker",
                        Map.of(), UUID.randomUUID());
                assertThat(blocked.status()).isEqualTo("BLOCKED");
                assertThat(blocked.reason()).isEqualTo("EVALUATION_BLOCKED");
                assertThat(value(sql, "SELECT count(*) FROM audit.event WHERE object_id='"
                        + blocked.simulationId() + "' AND object_type='REG_SIMULATION'"))
                        .isEqualTo("1");
                var report = simulations.compare(next.request, old.version, ISSUER, "maker",
                        Map.of("base", new Fact(new ValueType(Kind.MONEY, "EUR"), "600000.00")),
                        UUID.randomUUID());
                assertThat(report.status()).isEqualTo("PASS");
                assertThat(report.oldValue()).isEqualTo("420000.0000");
                assertThat(report.newValue()).isEqualTo("480000.0000");
                assertThat(report.delta()).isEqualTo("60000.0000");
                assertThat(value(sql, "SELECT status FROM reg.simulation WHERE id='" + report.simulationId()
                        + "'")).isEqualTo("PASS");
                assertThat(value(sql, "SELECT count(*) FROM audit.event WHERE object_id='"
                        + report.simulationId() + "' AND object_type='REG_SIMULATION'")).isEqualTo("1");
                assertThat(value(sql, "SELECT result->>'amount' FROM reg.execution WHERE id='" + execution
                        + "'")).isEqualTo("420000.00");
                assertThat(value(sql, "SELECT count(*) FROM reg.executed_version WHERE execution_id='"
                        + execution + "' AND digest='" + oldDigest + "'")).isEqualTo("1");

                changes.submit(next.request, ISSUER, "maker", "Synthetic new submission", UUID.randomUUID());
                assertThat(value(sql, "SELECT status FROM reg.rule_version WHERE id='" + next.version + "'"))
                        .isEqualTo("SUBMITTED");
                SmtpOutboxDispatcher delivery = dispatcher(worker,
                        new MailpitSmtpGateway(mailpit.getHost(), mailpit.getMappedPort(1025)),
                        Clock.systemUTC());
                assertThat(delivery.dispatchOne()).isEqualTo(DispatchResult.ACCEPTED);
                assertThat(delivery.dispatchOne()).isEqualTo(DispatchResult.ACCEPTED);
                assertThat(delivery.dispatchOne()).isEqualTo(DispatchResult.ACCEPTED);
                assertThat(value(sql, "SELECT count(*) FROM notify.outbox WHERE status='PENDING' "
                        + "AND object_id='" + next.version + "'")).isEqualTo("1");
                SmtpOutboxDispatcher offline = dispatcher(worker, mail -> {
                    throw new IOException("Synthetic SMTP outage");
                }, Clock.systemUTC());
                assertThat(offline.dispatchOne()).isEqualTo(DispatchResult.RETRY);
                assertThat(value(sql, "SELECT status FROM reg.change_request WHERE id='" + next.request + "'"))
                        .isEqualTo("SUBMITTED");
                assertThat(dispatcher(worker,
                        new MailpitSmtpGateway(mailpit.getHost(), mailpit.getMappedPort(1025)),
                        Clock.offset(Clock.systemUTC(), Duration.ofMinutes(10))).dispatchOne())
                        .isEqualTo(DispatchResult.ACCEPTED);
                assertThat(value(sql, "SELECT status FROM notify.outbox WHERE object_id='" + next.version + "'"))
                        .isEqualTo("ACCEPTED_SMTP");
                assertThat(value(sql, "SELECT attempt_count FROM notify.outbox WHERE object_id='"
                        + next.version + "'")).isEqualTo("2");
                HttpResponse<String> messages = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                        URI.create("http://" + mailpit.getHost() + ":" + mailpit.getMappedPort(8025)
                                + "/api/v1/messages")).GET().build(), HttpResponse.BodyHandlers.ofString());
                assertThat(messages.statusCode()).isEqualTo(200);
                assertThat(messages.body()).contains("checker@example.test", "maker@example.test");
                assertThat(messages.body()).doesNotContain("outsider@example.test", "600000.00");

                Draft rejected = draft(sql, rule, bank, currency, legal, maker, 3,
                        "2027-02-01", null, "0.75");
                assertThat(simulations.compare(rejected.request, old.version, ISSUER, "maker",
                        Map.of("base", new Fact(new ValueType(Kind.MONEY, "EUR"), "600000.00")),
                        UUID.randomUUID()).status()).isEqualTo("PASS");
                changes.submit(rejected.request, ISSUER, "maker", "Synthetic rejected submission",
                        UUID.randomUUID());
                changes.reject(rejected.request, ISSUER, "checker", "Synthetic rejection",
                        UUID.randomUUID());
                assertThat(value(sql, "SELECT status FROM reg.rule_version WHERE id='"
                        + rejected.version + "'")).isEqualTo("REJECTED");
                assertThat(delivery.dispatchOne()).isEqualTo(DispatchResult.ACCEPTED);
                assertThat(delivery.dispatchOne()).isEqualTo(DispatchResult.ACCEPTED);
                assertThat(value(sql, "SELECT count(*) FROM notify.outbox WHERE object_id='"
                        + rejected.version + "' AND status='ACCEPTED_SMTP'"))
                        .isEqualTo("2");
            }
        }
    }

    private static SmtpOutboxDispatcher dispatcher(DataSource worker,
            SmtpOutboxDispatcher.SmtpGateway gateway, Clock clock) {
        return new SmtpOutboxDispatcher(worker, gateway, clock, 2,
                Duration.ofSeconds(30), Duration.ofSeconds(1));
    }

    private static Draft draft(Statement sql, UUID rule, UUID bank, UUID currency, UUID legal,
            UUID maker, int number, String from, String to, String rate) throws SQLException {
        String end = to == null ? "NULL" : "'" + to + "'";
        String dsl = """
                {"schemaVersion":1,"parameters":[{"name":"rate","type":"RATIO","value":"%s"}],
                 "conditions":[{"literal":{"type":"BOOLEAN","value":true}}],"exemptions":[],
                 "formula":{"op":"MUL","args":[{"fact":"base"},{"parameter":"rate"}]}}
                """.formatted(rate);
        UUID version = id(sql, "INSERT INTO reg.rule_version(rule_id,version,status,effective_from,effective_to,"
                + "priority,digest,dsl,dsl_version,reference_date_kind,effective_zone) VALUES ('" + rule
                + "'," + number + ",'DRAFT','" + from + "'," + end + ",5,repeat('0',64),'" + dsl
                + "'::jsonb,'1','CONTRACT','UTC') RETURNING id");
        sql.execute("INSERT INTO reg.rule_scope(version_id,institution_id,operation_kind,currency_id) "
                + "VALUES ('" + version + "','" + bank + "','TRANSFER','" + currency + "')");
        sql.execute("INSERT INTO reg.legal_reference(version_id,text_id,article) "
                + "VALUES ('" + version + "','" + legal + "','1')");
        UUID request = id(sql, "INSERT INTO reg.change_request(version_id,action,status,reason,"
                + "submitted_digest,effective_on,maker_id) VALUES ('" + version + "','UPDATE',"
                + "'DRAFT','Synthetic draft',repeat('0',64),'" + from + "','" + maker + "') RETURNING id");
        return new Draft(version, request);
    }

    private static void policy(Statement sql, String event, UUID role, UUID scope) throws SQLException {
        UUID policy = id(sql, "INSERT INTO notify.policy(event_type,channel,scope_id,version,status) "
                + "VALUES ('" + event + "','SMTP','" + scope + "',1,'ACTIVE') RETURNING id");
        sql.execute("INSERT INTO notify.policy_recipient(policy_id,role_id,scope_id,recipient_type) "
                + "VALUES ('" + policy + "','" + role + "','" + scope + "','TO')");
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
        return id(sql, "INSERT INTO access.role(code,label,status) VALUES ('" + code
                + "','Synthetic role','ACTIVE') RETURNING id");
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

    private static PGSimpleDataSource source(String url, String user, String password) {
        PGSimpleDataSource source = new PGSimpleDataSource();
        source.setURL(url);
        source.setUser(user);
        source.setPassword(password);
        return source;
    }

    private static DataSource roleSource(String url, String user, String password, String role) {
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
