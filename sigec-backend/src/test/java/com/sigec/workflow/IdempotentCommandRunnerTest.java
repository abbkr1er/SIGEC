package com.sigec.workflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sigec.shared.IdempotencyConflictException;
import com.sigec.shared.StaleVersionException;
import com.sigec.workflow.IdempotentCommandRunner.CommandKey;
import com.sigec.workflow.IdempotentCommandRunner.CommandResult;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

class IdempotentCommandRunnerTest {

    @Test
    void concurrentReplayRunsOneVersionedMutationAndOneAuditEvent() throws Exception {
        try (PostgreSQLContainer database = new PostgreSQLContainer("postgres:18.7")
                .withDatabaseName("sigec_commands")
                .withUsername("sigec_migrator")
                .withPassword(UUID.randomUUID().toString())) {
            database.start();
            Flyway previousSchema = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("003").load();
            assertEquals(3, previousSchema.migrate().migrationsExecuted);

            UUID bank;
            UUID dossier;
            String appPassword = UUID.randomUUID().toString();
            try (Connection owner = connect(database); Statement sql = owner.createStatement()) {
                sql.execute("CREATE ROLE sigec_app_test LOGIN PASSWORD '" + appPassword + "'");
                sql.execute("GRANT sigec_runtime TO sigec_app_test");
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

            Flyway flyway = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("004").load();
            assertEquals(1, flyway.migrate().migrationsExecuted);
            flyway.validate();

            PGSimpleDataSource app = new PGSimpleDataSource();
            app.setURL(database.getJdbcUrl());
            app.setUser("sigec_app_test");
            app.setPassword(appPassword);
            IdempotentCommandRunner runner = new IdempotentCommandRunner(app);
            CommandKey key = new CommandKey(bank, "synthetic-client", "POST",
                    "/api/v1/dossiers/" + dossier + "/submit", "req-001");
            byte[] body = "{\"status\":\"SUBMITTED\"}".getBytes(StandardCharsets.UTF_8);
            AtomicInteger actionCount = new AtomicInteger();
            AtomicInteger authorizationCount = new AtomicInteger();
            IdempotentCommandRunner.AuthorizationCheck authorization = connection -> {
                authorizationCount.incrementAndGet();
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
            IdempotentCommandRunner.CommandAction action = connection -> {
                actionCount.incrementAndGet();
                try (PreparedStatement update = connection.prepareStatement(
                        "UPDATE dom.domiciliation SET status='SUBMITTED',lock_version=lock_version+1 "
                                + "WHERE id=? AND lock_version=0")) {
                    update.setObject(1, dossier);
                    IdempotentCommandRunner.requireVersionMatch(update.executeUpdate());
                }
                try (PreparedStatement audit = connection.prepareStatement(
                        "INSERT INTO audit.event(actor_identity,actor_kind,role_snapshot,institution_id,"
                                + "action,object_type,object_id,result,channel,correlation_id) "
                                + "VALUES ('synthetic','TEST','{}'::jsonb,?,'SUBMIT','DOSSIER',?,"
                                + "'SUCCESS','TEST',?)")) {
                    audit.setObject(1, bank);
                    audit.setObject(2, dossier);
                    audit.setObject(3, UUID.randomUUID());
                    audit.executeUpdate();
                }
                return new CommandResult(200, "{\"status\":\"SUBMITTED\"}",
                        "/api/v1/dossiers/" + dossier, "\"version-1\"");
            };

            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);
            try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
                java.util.concurrent.Callable<CommandResult> call = () -> {
                    ready.countDown();
                    start.await();
                    return runner.execute(key, body, authorization, action);
                };
                Future<CommandResult> first = pool.submit(call);
                Future<CommandResult> second = pool.submit(call);
                ready.await(10, TimeUnit.SECONDS);
                start.countDown();
                CommandResult result = first.get(30, TimeUnit.SECONDS);
                assertEquals(result, second.get(30, TimeUnit.SECONDS));
                assertEquals("/api/v1/dossiers/" + dossier, result.location());
                assertEquals("\"version-1\"", result.etag());
            }
            assertEquals(1, actionCount.get());
            assertEquals(2, authorizationCount.get());
            assertEquals(new CommandResult(200, "{\"status\": \"SUBMITTED\"}",
                    "/api/v1/dossiers/" + dossier, "\"version-1\""),
                    runner.execute(key, body, authorization, action));
            assertEquals(1, actionCount.get());
            assertEquals(3, authorizationCount.get());
            assertThrows(SQLException.class, () -> runner.execute(key, body,
                    connection -> { throw new SQLException("Denied on replay"); }, action));
            assertEquals(1, actionCount.get());
            assertThrows(IdempotencyConflictException.class,
                    () -> runner.execute(key, "{\"status\":\"DIFFERENT\"}".getBytes(StandardCharsets.UTF_8),
                            authorization, action));
            CommandKey anotherKey = new CommandKey(bank, "synthetic-client", "POST",
                    key.targetPath(), "req-002");
            assertThrows(StaleVersionException.class,
                    () -> runner.execute(anotherKey, body, authorization, action));

            CommandKey failingKey = new CommandKey(bank, "synthetic-client", "POST",
                    key.targetPath(), "req-003");
            assertEquals("23502", assertThrows(SQLException.class,
                    () -> runner.execute(failingKey, body, authorization, connection -> {
                        try (PreparedStatement update = connection.prepareStatement(
                                "UPDATE dom.domiciliation SET status='OTHER',lock_version=lock_version+1 "
                                        + "WHERE id=? AND lock_version=1")) {
                            update.setObject(1, dossier);
                            IdempotentCommandRunner.requireVersionMatch(update.executeUpdate());
                        }
                        try (Statement brokenAudit = connection.createStatement()) {
                            brokenAudit.execute("INSERT INTO audit.event(actor_identity,institution_id) "
                                    + "VALUES ('synthetic','" + bank + "')");
                        }
                        return new CommandResult(200, "{}");
                    })).getSQLState());

            try (Connection unfinished = app.getConnection(); Statement sql = unfinished.createStatement()) {
                unfinished.setAutoCommit(false);
                sql.execute("SELECT set_config('sigec.institution_id','" + bank + "',true)");
                sql.execute("INSERT INTO workflow.idempotency_record(institution_id,client_key,"
                        + "http_method,target_path,idempotency_key,request_digest) VALUES ('" + bank
                        + "','synthetic-client','POST','" + key.targetPath() + "','req-004','"
                        + "c".repeat(64) + "')");
                assertThrows(SQLException.class, unfinished::commit);
                unfinished.rollback();
            }

            try (Connection owner = connect(database); Statement sql = owner.createStatement()) {
                assertEquals("1", text(sql, "SELECT lock_version FROM dom.domiciliation WHERE id='" + dossier + "'"));
                assertEquals("SUBMITTED", text(sql, "SELECT status FROM dom.domiciliation WHERE id='" + dossier + "'"));
                assertEquals("1", text(sql, "SELECT count(*) FROM audit.event WHERE object_id='" + dossier + "'"));
                assertEquals("1", text(sql, "SELECT count(*) FROM workflow.idempotency_record"));
                assertThrows(SQLException.class, () -> sql.execute(
                        "UPDATE workflow.idempotency_record SET response_status=201"));
            }
        }
    }

    private static Connection connect(PostgreSQLContainer database) throws SQLException {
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
