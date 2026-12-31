package com.sigec.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sigec.audit.AuditedCommandAction.AuditActor;
import com.sigec.audit.AuditedCommandAction.AuditChange;
import com.sigec.audit.AuditedCommandAction.AuditEvent;
import com.sigec.audit.AuditedCommandAction.MutationOutcome;
import com.sigec.workflow.IdempotentCommandRunner;
import com.sigec.workflow.IdempotentCommandRunner.CommandKey;
import com.sigec.workflow.IdempotentCommandRunner.CommandResult;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

class AuditedCommandActionTest {

    @Test
    void auditFailureRollsBackMutationAndIdempotencyAndRuntimeCannotRewriteEvidence() throws Exception {
        try (PostgreSQLContainer database = new PostgreSQLContainer("postgres:18.7")
                .withDatabaseName("sigec_audit")
                .withUsername("sigec_migrator")
                .withPassword(UUID.randomUUID().toString())) {
            database.start();
            Flyway flyway = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("004").load();
            assertEquals(4, flyway.migrate().migrationsExecuted);
            flyway.validate();

            UUID bank;
            UUID dossier;
            String password = UUID.randomUUID().toString();
            try (Connection owner = owner(database); Statement sql = owner.createStatement()) {
                sql.execute("CREATE ROLE sigec_audit_app LOGIN PASSWORD '" + password + "'");
                sql.execute("GRANT sigec_runtime TO sigec_audit_app");
                UUID country = id(sql, "INSERT INTO ref.country(code,name,active) "
                        + "VALUES ('ZZ','Synthetic',true) RETURNING id");
                UUID currency = id(sql, "INSERT INTO ref.currency(code,name,minor_units,active) "
                        + "VALUES ('ZZZ','Synthetic',2,true) RETURNING id");
                bank = id(sql, "INSERT INTO org.institution(code,name,kind,status) "
                        + "VALUES ('BANK_A','Synthetic','BANK','ACTIVE') RETURNING id");
                UUID party = id(sql, "INSERT INTO dom.party(institution_id,reference,kind,name,country_id) "
                        + "VALUES ('" + bank + "','P1','CLIENT','Synthetic','" + country + "') RETURNING id");
                dossier = id(sql, "INSERT INTO dom.domiciliation(institution_id,reference,direction,"
                        + "currency_id,amount,status,client_id,lock_version) VALUES ('" + bank
                        + "','D1','EXPORT','" + currency + "',1.00,'DRAFT','" + party + "',0) RETURNING id");
            }

            PGSimpleDataSource app = new PGSimpleDataSource();
            app.setURL(database.getJdbcUrl());
            app.setUser("sigec_audit_app");
            app.setPassword(password);
            IdempotentCommandRunner runner = new IdempotentCommandRunner(app);
            AuditActor actor = new AuditActor(null, "synthetic-person-1", "HUMAN",
                    "{\"roles\":[\"BANK_MAKER\"]}", bank);
            IdempotentCommandRunner.AuthorizationCheck authorization = connection -> {
                try (PreparedStatement check = connection.prepareStatement(
                        "SELECT id FROM org.institution WHERE id=?")) {
                    check.setObject(1, bank);
                    try (ResultSet rows = check.executeQuery()) {
                        if (!rows.next()) {
                            throw new SQLException("Institution outside verified scope");
                        }
                    }
                }
            };
            CommandKey first = new CommandKey(bank, "synthetic-client", "POST",
                    "/api/v1/dossiers/" + dossier + "/submit", "audit-001");
            byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
            assertEquals(200, runner.execute(first, body, authorization,
                    transition(dossier, actor, "DRAFT", "SUBMITTED", 0)).status());

            try (Connection owner = owner(database); Statement sql = owner.createStatement()) {
                assertEquals("SUBMITTED", text(sql, "SELECT status FROM dom.domiciliation WHERE id='" + dossier + "'"));
                assertEquals("1", text(sql, "SELECT count(*) FROM audit.event WHERE object_id='" + dossier + "'"));
                assertEquals("\"DRAFT\"", text(sql, "SELECT before_value::text FROM audit.detail"));
                assertEquals("\"SUBMITTED\"", text(sql, "SELECT after_value::text FROM audit.detail"));
                assertEquals("synthetic-person-1", text(sql, "SELECT actor_identity FROM audit.event"));
                assertEquals("BANK_MAKER", text(sql,
                        "SELECT role_snapshot->'roles'->>0 FROM audit.event"));
                assertEquals("1", text(sql, "SELECT count(*) FROM workflow.idempotency_record"));
                sql.execute("REVOKE INSERT ON audit.detail FROM sigec_runtime");
            }

            CommandKey second = new CommandKey(bank, "synthetic-client", "POST",
                    first.targetPath(), "audit-002");
            assertThrows(AuditUnavailableException.class, () -> runner.execute(second, body, authorization,
                    transition(dossier, actor, "SUBMITTED", "APPROVED", 1)));
            try (Connection owner = owner(database); Statement sql = owner.createStatement()) {
                assertEquals("SUBMITTED", text(sql, "SELECT status FROM dom.domiciliation WHERE id='" + dossier + "'"));
                assertEquals("1", text(sql, "SELECT lock_version FROM dom.domiciliation WHERE id='" + dossier + "'"));
                assertEquals("1", text(sql, "SELECT count(*) FROM audit.event"));
                assertEquals("1", text(sql, "SELECT count(*) FROM audit.detail"));
                assertEquals("1", text(sql, "SELECT count(*) FROM workflow.idempotency_record"));
                sql.execute("GRANT INSERT ON audit.detail TO sigec_runtime");
            }
            assertEquals(200, runner.execute(second, body, authorization,
                    transition(dossier, actor, "SUBMITTED", "APPROVED", 1)).status());

            try (Connection runtime = app.getConnection(); Statement sql = runtime.createStatement()) {
                assertFalse(Boolean.parseBoolean(text(sql,
                        "SELECT has_table_privilege(current_user,'audit.event','UPDATE')")));
                assertFalse(Boolean.parseBoolean(text(sql,
                        "SELECT has_table_privilege(current_user,'audit.detail','DELETE')")));
                assertFalse(Boolean.parseBoolean(text(sql,
                        "SELECT has_table_privilege(current_user,'audit.event','TRUNCATE')")));
                assertThrows(SQLException.class, () -> sql.execute("UPDATE audit.event SET action='ALTERED'"));
                assertThrows(SQLException.class, () -> sql.execute("DELETE FROM audit.detail"));
                assertThrows(SQLException.class, () -> sql.execute("TRUNCATE audit.event"));
            }
            try (Connection owner = owner(database); Statement sql = owner.createStatement()) {
                assertEquals("2", text(sql, "SELECT count(*) FROM audit.event"));
                assertEquals("2", text(sql, "SELECT count(*) FROM audit.detail"));
                assertEquals("2", text(sql, "SELECT count(*) FROM workflow.idempotency_record"));
                assertThrows(SQLException.class, () -> sql.execute("UPDATE audit.event SET action='ALTERED'"));
            }
        }
    }

    private static AuditedCommandAction transition(UUID dossier, AuditActor actor, String before,
            String after, int version) {
        return new AuditedCommandAction(connection -> {
            String previous;
            try (PreparedStatement read = connection.prepareStatement(
                    "SELECT status FROM dom.domiciliation WHERE id=? FOR UPDATE")) {
                read.setObject(1, dossier);
                try (ResultSet rows = read.executeQuery()) {
                    if (!rows.next()) {
                        throw new SQLException("Missing dossier");
                    }
                    previous = rows.getString(1);
                }
            }
            assertEquals(before, previous);
            try (PreparedStatement update = connection.prepareStatement(
                    "UPDATE dom.domiciliation SET status=?,lock_version=lock_version+1 "
                            + "WHERE id=? AND lock_version=?")) {
                update.setString(1, after);
                update.setObject(2, dossier);
                update.setInt(3, version);
                IdempotentCommandRunner.requireVersionMatch(update.executeUpdate());
            }
            AuditEvent event = new AuditEvent(actor, "STATUS_CHANGE", "DOSSIER", dossier,
                    Integer.toString(version + 1), "API", "Synthetic transition", UUID.randomUUID(),
                    null, List.of(new AuditChange("status", json(previous), json(after), "STRING", null)));
            return new MutationOutcome(new CommandResult(200, "{\"status\":" + json(after) + "}"), event);
        });
    }

    private static String json(String value) {
        return "\"" + value + "\"";
    }

    private static Connection owner(PostgreSQLContainer database) throws SQLException {
        return DriverManager.getConnection(database.getJdbcUrl(), database.getUsername(), database.getPassword());
    }

    private static UUID id(Statement sql, String query) throws SQLException {
        return UUID.fromString(text(sql, query));
    }

    private static String text(Statement sql, String query) throws SQLException {
        try (ResultSet rows = sql.executeQuery(query)) {
            rows.next();
            return rows.getString(1);
        }
    }
}
