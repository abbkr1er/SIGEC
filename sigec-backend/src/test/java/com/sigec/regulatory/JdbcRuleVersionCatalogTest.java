package com.sigec.regulatory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.sigec.regulatory.RuleResolutionException.Reason;
import com.sigec.regulatory.RuleVersionResolver.Candidate;
import com.sigec.regulatory.RuleVersionResolver.Context;
import com.sigec.regulatory.RuleVersionResolver.ReferenceDateKind;

class JdbcRuleVersionCatalogTest {
    private static final String DIGEST = "b".repeat(64);
    private final JdbcRuleVersionCatalog catalog = new JdbcRuleVersionCatalog();
    private final RuleVersionResolver resolver = new RuleVersionResolver();

    @Test
    void migratesExistingCatalogAndRequiresApprovalActivationDateBasisAndUniquePriority() throws Exception {
        try (PostgreSQLContainer database = new PostgreSQLContainer("postgres:18.7")
                .withDatabaseName("sigec_rules")
                .withUsername("sigec_migrator")
                .withPassword(UUID.randomUUID().toString())) {
            database.start();
            Flyway previous = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("008").load();
            assertThat(previous.migrate().migrationsExecuted).isEqualTo(8);

            PGSimpleDataSource source = new PGSimpleDataSource();
            source.setURL(database.getJdbcUrl());
            source.setUser(database.getUsername());
            source.setPassword(database.getPassword());
            try (Connection connection = source.getConnection(); Statement sql = connection.createStatement()) {
                UUID country = id(sql, "INSERT INTO ref.country(code,name,active) "
                        + "VALUES ('ZZ','Synthetic country',true) RETURNING id");
                UUID currency = id(sql, "INSERT INTO ref.currency(code,name,minor_units,active) "
                        + "VALUES ('ZZZ','Synthetic currency',2,true) RETURNING id");
                UUID bank = id(sql, "INSERT INTO org.institution(code,name,kind,status,country_id) "
                        + "VALUES ('SYN_BANK','Synthetic bank','BANK','ACTIVE','" + country + "') RETURNING id");
                UUID maker = id(sql, "INSERT INTO access.person(display_name,status) "
                        + "VALUES ('Synthetic maker','ACTIVE') RETURNING id");
                UUID checker = id(sql, "INSERT INTO access.person(display_name,status) "
                        + "VALUES ('Synthetic checker','ACTIVE') RETURNING id");
                UUID rule = id(sql, "INSERT INTO reg.rule(code,family,description,result_type) "
                        + "VALUES ('SYN_LIMIT','LIMIT','Synthetic limit','MONEY') RETURNING id");
                UUID first = version(sql, rule, 1);

                Flyway current = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                        database.getPassword()).target("009").load();
                assertThat(current.migrate().migrationsExecuted).isEqualTo(1);
                current.validate();

                sql.execute("INSERT INTO reg.rule_scope(version_id,institution_id,operation_kind,currency_id) "
                        + "VALUES ('" + first + "','" + bank + "','TRANSFER','" + currency + "')");
                Context context = context(country, bank, currency, Instant.parse("2027-01-15T00:00:00Z"));
                fails(Reason.ABSENT, connection, context);
                UUID request = approval(sql, first, maker, checker);
                fails(Reason.ABSENT, connection, context);
                activate(sql, request);
                fails(Reason.INVALID_CATALOG, connection, context);
                sql.execute("UPDATE reg.rule_version SET reference_date_kind='CONTRACT' WHERE id='" + first + "'");
                assertThat(selected(connection, context).versionId()).isEqualTo(first);
                assertThat(selected(connection, context).matchedScopeIds()).hasSize(1);
                fails(Reason.ABSENT, connection,
                        context(country, bank, currency, Instant.parse("2026-12-29T00:00:00Z")));
                Context atEnd = new Context("LIMIT", country, bank, "BANK", "TRANSFER", currency, null,
                        Map.of(ReferenceDateKind.CONTRACT, LocalDate.parse("2027-02-01")), context.knownAt());
                fails(Reason.ABSENT, connection, atEnd);
                assertThatThrownBy(() -> sql.execute("UPDATE reg.rule_version SET reference_date_kind='OTHER' "
                        + "WHERE id='" + first + "'"))
                        .isInstanceOf(SQLException.class)
                        .extracting(error -> ((SQLException) error).getSQLState()).isEqualTo("23514");

                UUID second = version(sql, rule, 2);
                sql.execute("UPDATE reg.rule_version SET reference_date_kind='CONTRACT' WHERE id='" + second + "'");
                sql.execute("INSERT INTO reg.rule_scope(version_id) VALUES ('" + second + "')");
                UUID secondRequest = approval(sql, second, maker, checker);
                sql.execute("INSERT INTO reg.activation(request_id,scheduled_at,activated_at,status) "
                        + "VALUES ('" + secondRequest + "','2026-12-27 00:00:00+00',"
                        + "'2026-12-27 00:00:00+00','ACTIVATED')");
                assertThat(selected(connection, context).versionId()).isEqualTo(first);
                activate(sql, secondRequest);
                fails(Reason.CONFLICT, connection, context);
            }
        }
    }

    private RuleVersionResolver.Resolution selected(Connection connection, Context context) {
        List<Candidate> candidates = catalog.load(connection, context.family());
        return resolver.resolveRequired(context, candidates);
    }

    private void fails(Reason expected, Connection connection, Context context) {
        assertThatThrownBy(() -> selected(connection, context))
                .isInstanceOfSatisfying(RuleResolutionException.class,
                        failure -> assertThat(failure.reason()).isEqualTo(expected));
    }

    private static UUID version(Statement sql, UUID rule, int number) throws SQLException {
        return id(sql, "INSERT INTO reg.rule_version(rule_id,version,status,effective_from,effective_to,"
                + "priority,digest,dsl,dsl_version) VALUES ('" + rule + "'," + number + ",'ACTIVE',"
                + "'2027-01-01','2027-02-01',5,repeat('b',64),'{}'::jsonb,'1') RETURNING id");
    }

    private static UUID approval(Statement sql, UUID version, UUID maker, UUID checker) throws SQLException {
        UUID request = id(sql, "INSERT INTO reg.change_request(version_id,action,status,reason,"
                + "submitted_digest,effective_on,maker_id) VALUES ('" + version + "','UPDATE',"
                + "'SUBMITTED','Synthetic request',repeat('b',64),'2027-01-01','" + maker + "') RETURNING id");
        sql.execute("INSERT INTO reg.decision(request_id,checker_id,decision,reason,digest,decided_at) "
                + "VALUES ('" + request + "','" + checker + "','APPROVED','Synthetic approval',"
                + "repeat('b',64),'2026-12-28 00:00:00+00')");
        return request;
    }

    private static void activate(Statement sql, UUID request) throws SQLException {
        sql.execute("INSERT INTO reg.activation(request_id,scheduled_at,activated_at,status) "
                + "VALUES ('" + request + "','2026-12-30 00:00:00+00',"
                + "'2026-12-30 00:00:00+00','ACTIVATED')");
    }

    private static Context context(UUID country, UUID bank, UUID currency, Instant knownAt) {
        return new Context("LIMIT", country, bank, "BANK", "TRANSFER", currency, null,
                Map.of(ReferenceDateKind.CONTRACT, LocalDate.parse("2027-01-15")), knownAt);
    }

    private static UUID id(Statement sql, String insert) throws SQLException {
        try (ResultSet row = sql.executeQuery(insert)) {
            row.next();
            return row.getObject(1, UUID.class);
        }
    }
}
