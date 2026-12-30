package com.sigec.database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

class FlywayMigrationTest {

    @Test
    void migratesFreshPostgresAndRestrictsRuntimeRole() throws SQLException {
        try (PostgreSQLContainer database = new PostgreSQLContainer("postgres:18.7")
                .withDatabaseName("sigec_test")
                .withUsername("sigec_migrator")
                .withPassword(UUID.randomUUID().toString())) {
            database.start();

            Flyway first = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("001").load();
            assertEquals(1, first.migrate().migrationsExecuted);
            try (Connection connection = connect(database); Statement sql = connection.createStatement()) {
                assertEquals("ref.country", value(sql, "SELECT to_regclass('ref.country')::text"));
                assertEquals("24:8", value(sql, "SELECT numeric_precision || ':' || numeric_scale "
                        + "FROM information_schema.columns WHERE table_schema='dom' "
                        + "AND table_name='domiciliation' AND column_name='amount'"));
                assertEquals("30:12", value(sql, "SELECT numeric_precision || ':' || numeric_scale "
                        + "FROM information_schema.columns WHERE table_schema='ref' "
                        + "AND table_name='exchange_rate' AND column_name='rate'"));
            }

            Flyway complete = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("002").load();
            assertEquals(1, complete.migrate().migrationsExecuted);
            complete.validate();
            assertNotNull(complete.info().current());

            try (Connection connection = connect(database); Statement sql = connection.createStatement()) {
                assertEquals("2", value(sql, "SELECT count(*) FROM flyway_schema_history WHERE success"));
                assertEquals("3", value(sql, "SELECT count(*) FROM pg_constraint WHERE conname IN "
                        + "('currency_minor_units_nonnegative','document_size_nonnegative',"
                        + "'outbox_attempt_count_nonnegative')"));
                assertEquals("false", value(sql, "SELECT has_table_privilege('sigec_runtime', 'audit.event', 'UPDATE')::text"));
                assertEquals("true", value(sql, "SELECT has_table_privilege('sigec_runtime', 'audit.event', 'INSERT')::text"));
                assertEquals("false", value(sql, "SELECT has_table_privilege('sigec_runtime', 'reg.rule_version', 'UPDATE')::text"));
                assertEquals("false", value(sql, "SELECT has_table_privilege('sigec_runtime', 'ref.exchange_rate', 'UPDATE')::text"));
                assertEquals("false", value(sql, "SELECT has_table_privilege('sigec_runtime', 'fx.quota', 'UPDATE')::text"));
                assertEquals("false", value(sql, "SELECT has_table_privilege('sigec_runtime', 'notify.policy', 'UPDATE')::text"));
                assertEquals("true", value(sql, "SELECT has_table_privilege('sigec_audit_reader', 'audit.event', 'SELECT')::text"));

                sql.execute("SET ROLE sigec_runtime");
                sql.execute("INSERT INTO audit.event (actor_identity, actor_kind, role_snapshot, action, "
                        + "object_type, object_id, result, channel, correlation_id) "
                        + "VALUES ('synthetic', 'TEST', '{}'::jsonb, 'TEST', 'TEST', "
                        + "gen_random_uuid(), 'SUCCESS', 'TEST', gen_random_uuid())");
                assertEquals("42501", assertThrows(SQLException.class,
                        () -> sql.execute("UPDATE audit.event SET action='ALTERED'")).getSQLState());
                assertEquals("42501", assertThrows(SQLException.class,
                        () -> sql.execute("TRUNCATE audit.event")).getSQLState());
                assertEquals("42501", assertThrows(SQLException.class,
                        () -> sql.execute("CREATE TABLE ref.forbidden (id integer)")).getSQLState());
                sql.execute("RESET ROLE");
                assertEquals("1", value(sql, "SELECT count(*) FROM audit.event"));
                assertTrue(assertThrows(SQLException.class,
                        () -> sql.execute("UPDATE audit.event SET action='ALTERED'"))
                        .getMessage().contains("Append-only"));
                assertTrue(assertThrows(SQLException.class,
                        () -> sql.execute("TRUNCATE audit.anchor_event"))
                        .getMessage().contains("Append-only"));
                assertEquals("23514", assertThrows(SQLException.class,
                        () -> sql.execute("INSERT INTO ref.currency(code,name,minor_units,active) "
                                + "VALUES ('ZZZ','Synthetic',-1,true)")).getSQLState());
            }
        }
    }

    private static Connection connect(PostgreSQLContainer database) throws SQLException {
        return DriverManager.getConnection(database.getJdbcUrl(), database.getUsername(), database.getPassword());
    }

    private static String value(Statement sql, String query) throws SQLException {
        try (ResultSet rows = sql.executeQuery(query)) {
            assertTrue(rows.next());
            return rows.getString(1);
        }
    }
}
