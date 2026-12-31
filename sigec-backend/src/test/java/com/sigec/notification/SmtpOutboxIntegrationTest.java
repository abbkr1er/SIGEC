package com.sigec.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sigec.audit.AuditedCommandAction;
import com.sigec.audit.AuditedCommandAction.AuditActor;
import com.sigec.audit.AuditedCommandAction.AuditChange;
import com.sigec.audit.AuditedCommandAction.AuditEvent;
import com.sigec.audit.AuditedCommandAction.MutationOutcome;
import com.sigec.notification.SmtpOutboxDispatcher.DispatchResult;
import com.sigec.notification.SmtpOutboxWriter.MailEvent;
import com.sigec.workflow.IdempotentCommandRunner;
import com.sigec.workflow.IdempotentCommandRunner.CommandKey;
import com.sigec.workflow.IdempotentCommandRunner.CommandResult;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

class SmtpOutboxIntegrationTest {

    private static final String MAILPIT_IMAGE = "axllent/mailpit:v1.27.5@sha256:"
            + "5921fa3c3f0a34eb000a89ac8279d1f9d711e486a9a8fd094f7db5a1920256ab";

    @Test
    void outboxIsAtomicAndRetriesToMailpitOrDurableAlert() throws Exception {
        try (PostgreSQLContainer database = new PostgreSQLContainer("postgres:18.7")
                .withDatabaseName("sigec_smtp")
                .withUsername("sigec_migrator")
                .withPassword(UUID.randomUUID().toString());
                GenericContainer<?> mailpit = new GenericContainer<>(DockerImageName.parse(MAILPIT_IMAGE))
                        .withExposedPorts(1025, 8025)) {
            database.start();
            mailpit.start();
            Flyway previous = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("004").load();
            assertEquals(4, previous.migrate().migrationsExecuted);

            UUID bank;
            UUID dossier;
            String runtimePassword = UUID.randomUUID().toString();
            String workerPassword = UUID.randomUUID().toString();
            try (Connection owner = owner(database); Statement sql = owner.createStatement()) {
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
                sql.execute("INSERT INTO notify.outbox(event_key,event_type,object_type,object_id,"
                        + "correlation_id,payload,status,available_at,attempt_count) VALUES "
                        + "('legacy','SYNTHETIC','DOSSIER','" + dossier + "','" + UUID.randomUUID()
                        + "','{}'::jsonb,'LEASED',now(),0)");
            }
            Flyway flyway = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("005").load();
            assertEquals(1, flyway.migrate().migrationsExecuted);
            flyway.validate();
            try (Connection owner = owner(database); Statement sql = owner.createStatement()) {
                assertEquals("1", text(sql, "SELECT count(*) FROM notify.outbox "
                        + "WHERE recipient_address IS NULL"));
            }
            try (Connection owner = owner(database); Statement sql = owner.createStatement()) {
                sql.execute("CREATE ROLE sigec_mail_app LOGIN PASSWORD '" + runtimePassword + "'");
                sql.execute("GRANT sigec_runtime TO sigec_mail_app");
                sql.execute("CREATE ROLE sigec_mail_worker_test LOGIN PASSWORD '" + workerPassword + "'");
                sql.execute("GRANT sigec_notify_worker TO sigec_mail_worker_test");
            }

            PGSimpleDataSource runtime = dataSource(database, "sigec_mail_app", runtimePassword);
            PGSimpleDataSource worker = dataSource(database, "sigec_mail_worker_test", workerPassword);
            IdempotentCommandRunner runner = new IdempotentCommandRunner(runtime);
            IdempotentCommandRunner.AuthorizationCheck authorized = connection -> {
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
            CommandKey first = key(bank, dossier, "mail-001");
            byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
            assertEquals(200, runner.execute(first, body, authorized,
                    transition(bank, dossier, "DRAFT", "SUBMITTED", 0, "event-A")).status());
            try (Connection owner = owner(database); Statement sql = owner.createStatement()) {
                assertEquals("1", text(sql, "SELECT count(*) FROM notify.outbox "
                        + "WHERE recipient_address IS NOT NULL"));
                assertEquals("1", text(sql, "SELECT count(*) FROM audit.event"));
                assertEquals("PENDING", text(sql, "SELECT status FROM notify.outbox "
                        + "WHERE recipient_address IS NOT NULL"));
            }

            SmtpOutboxDispatcher.SmtpGateway offline = mail -> {
                throw new IOException("Synthetic SMTP outage");
            };
            try (Connection owner = owner(database); Statement sql = owner.createStatement()) {
                sql.execute("REVOKE INSERT ON audit.detail FROM sigec_notify_worker");
            }
            SmtpOutboxDispatcher firstAttempt = dispatcher(worker, offline, Clock.systemUTC());
            assertThrows(SQLException.class, firstAttempt::dispatchOne);
            try (Connection owner = owner(database); Statement sql = owner.createStatement()) {
                assertEquals("PENDING", text(sql, "SELECT status FROM notify.outbox "
                        + "WHERE recipient_address IS NOT NULL"));
                assertEquals("0", text(sql, "SELECT attempt_count FROM notify.outbox "
                        + "WHERE recipient_address IS NOT NULL"));
                sql.execute("GRANT INSERT ON audit.detail TO sigec_notify_worker");
            }
            assertEquals(DispatchResult.RETRY, firstAttempt.dispatchOne());
            try (Connection owner = owner(database); Statement sql = owner.createStatement()) {
                assertEquals("SUBMITTED", text(sql, "SELECT status FROM dom.domiciliation"));
                assertEquals("1", text(sql, "SELECT attempt_count FROM notify.outbox "
                        + "WHERE recipient_address IS NOT NULL"));
                assertEquals("RETRY", text(sql, "SELECT status FROM notify.outbox "
                        + "WHERE recipient_address IS NOT NULL"));
            }
            SmtpOutboxDispatcher recovered = dispatcher(worker,
                    new MailpitSmtpGateway(mailpit.getHost(), mailpit.getMappedPort(1025)),
                    Clock.offset(Clock.systemUTC(), Duration.ofMinutes(10)));
            assertEquals(DispatchResult.ACCEPTED, recovered.dispatchOne());
            try (Connection owner = owner(database); Statement sql = owner.createStatement()) {
                assertEquals("ACCEPTED_SMTP", text(sql, "SELECT status FROM notify.outbox "
                        + "WHERE recipient_address IS NOT NULL"));
                assertEquals("2", text(sql, "SELECT attempt_count FROM notify.outbox "
                        + "WHERE recipient_address IS NOT NULL"));
                assertEquals("1", text(sql, "SELECT count(*) FROM notify.outbox WHERE accepted_at IS NOT NULL"));
            }
            HttpResponse<String> messages = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                    URI.create("http://" + mailpit.getHost() + ":" + mailpit.getMappedPort(8025)
                            + "/api/v1/messages")).GET().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, messages.statusCode());
            assertTrue(messages.body().contains("checker@example.test"));

            try (Connection owner = owner(database); Statement sql = owner.createStatement()) {
                sql.execute("REVOKE INSERT ON notify.outbox FROM sigec_runtime");
            }
            CommandKey second = key(bank, dossier, "mail-002");
            assertThrows(OutboxUnavailableException.class, () -> runner.execute(second, body, authorized,
                    transition(bank, dossier, "SUBMITTED", "APPROVED", 1, "event-B")));
            try (Connection owner = owner(database); Statement sql = owner.createStatement()) {
                assertEquals("SUBMITTED", text(sql, "SELECT status FROM dom.domiciliation"));
                assertEquals("1", text(sql, "SELECT lock_version FROM dom.domiciliation"));
                assertEquals("1", text(sql, "SELECT count(*) FROM audit.event "
                        + "WHERE object_type='DOSSIER'"));
                assertEquals("1", text(sql, "SELECT count(*) FROM notify.outbox "
                        + "WHERE recipient_address IS NOT NULL"));
                assertEquals("1", text(sql, "SELECT count(*) FROM workflow.idempotency_record"));
                sql.execute("GRANT INSERT ON notify.outbox TO sigec_runtime");
            }
            assertEquals(200, runner.execute(second, body, authorized,
                    transition(bank, dossier, "SUBMITTED", "APPROVED", 1, "event-B")).status());
            CountDownLatch sending = new CountDownLatch(1);
            CountDownLatch release = new CountDownLatch(1);
            SmtpOutboxDispatcher.SmtpGateway blocked = mail -> {
                sending.countDown();
                try {
                    if (!release.await(10, TimeUnit.SECONDS)) {
                        throw new IOException("Synthetic SMTP timeout");
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Synthetic SMTP interruption", interrupted);
                }
                throw new IOException("Synthetic SMTP outage");
            };
            Clock claimTime = Clock.offset(Clock.systemUTC(), Duration.ofMinutes(10));
            try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
                Future<DispatchResult> firstWorker = pool.submit(() -> dispatcher(worker, blocked, claimTime)
                        .dispatchOne());
                assertTrue(sending.await(10, TimeUnit.SECONDS));
                assertEquals(DispatchResult.NONE, dispatcher(worker, offline, claimTime).dispatchOne());
                release.countDown();
                assertEquals(DispatchResult.RETRY, firstWorker.get(10, TimeUnit.SECONDS));
            }
            assertEquals(DispatchResult.ALERT,
                    dispatcher(worker, offline, Clock.offset(Clock.systemUTC(), Duration.ofMinutes(20)))
                            .dispatchOne());
            assertEquals(DispatchResult.NONE,
                    dispatcher(worker, offline, Clock.offset(Clock.systemUTC(), Duration.ofMinutes(30)))
                            .dispatchOne());
            try (Connection owner = owner(database); Statement sql = owner.createStatement()) {
                assertEquals("APPROVED", text(sql, "SELECT status FROM dom.domiciliation"));
                assertEquals("2", text(sql, "SELECT count(*) FROM audit.event "
                        + "WHERE object_type='DOSSIER'"));
                assertEquals("8", text(sql, "SELECT count(*) FROM audit.event "
                        + "WHERE object_type='SMTP_OUTBOX' AND actor_identity='sigec-notify-worker'"));
                assertEquals("2", text(sql, "SELECT count(*) FROM notify.outbox "
                        + "WHERE recipient_address IS NOT NULL"));
                assertEquals("1", text(sql, "SELECT count(*) FROM notify.outbox WHERE status='ALERT' "
                        + "AND attempt_count=2 AND alerted_at IS NOT NULL"));
            }
            try (Connection connection = runtime.getConnection(); Statement sql = connection.createStatement()) {
                assertEquals("0", text(sql, "SELECT count(*) FROM notify.outbox"));
                assertFalse(Boolean.parseBoolean(text(sql,
                        "SELECT has_table_privilege(current_user,'notify.outbox','UPDATE')")));
                connection.setAutoCommit(false);
                sql.execute("SELECT set_config('sigec.institution_id','" + bank + "',true)");
                assertThrows(SQLException.class, () -> sql.execute("INSERT INTO notify.outbox "
                        + "(event_key,event_type,object_type,object_id,correlation_id,payload,status,"
                        + "available_at,attempt_count,institution_id) VALUES ('missing-recipient',"
                        + "'SYNTHETIC','DOSSIER','" + dossier + "','" + UUID.randomUUID()
                        + "','{}'::jsonb,'PENDING',now(),0,'" + bank + "')"));
                connection.rollback();
            }
        }
    }

    private static SmtpOutboxDispatcher dispatcher(PGSimpleDataSource worker,
            SmtpOutboxDispatcher.SmtpGateway gateway, Clock clock) {
        return new SmtpOutboxDispatcher(worker, gateway, clock, 2, Duration.ofSeconds(30),
                Duration.ofSeconds(1));
    }

    private static AuditedCommandAction transition(UUID bank, UUID dossier, String before,
            String after, int version, String eventKey) {
        return new AuditedCommandAction(connection -> {
            try (PreparedStatement update = connection.prepareStatement(
                    "UPDATE dom.domiciliation SET status=?,lock_version=lock_version+1 "
                            + "WHERE id=? AND status=? AND lock_version=?")) {
                update.setString(1, after);
                update.setObject(2, dossier);
                update.setString(3, before);
                update.setInt(4, version);
                IdempotentCommandRunner.requireVersionMatch(update.executeUpdate());
            }
            UUID correlation = UUID.randomUUID();
            new SmtpOutboxWriter().enqueue(connection, new MailEvent(bank, eventKey,
                    "DOSSIER_STATUS", "DOSSIER", dossier, correlation, "checker@example.test",
                    "no-reply@sigec.example.test", "Synthetic status notice", "Synthetic event " + eventKey));
            AuditEvent audit = new AuditEvent(new AuditActor(null, "synthetic-person-1", "HUMAN",
                    "{\"roles\":[\"BANK_MAKER\"]}", bank), "STATUS_CHANGE", "DOSSIER", dossier,
                    Integer.toString(version + 1), "API", "Synthetic transition", correlation, null,
                    List.of(new AuditChange("status", json(before), json(after), "STRING", null)));
            return new MutationOutcome(new CommandResult(200, "{\"status\":" + json(after) + "}"), audit);
        });
    }

    private static String json(String value) {
        return "\"" + value + "\"";
    }

    private static CommandKey key(UUID bank, UUID dossier, String requestKey) {
        return new CommandKey(bank, "synthetic-client", "POST",
                "/api/v1/dossiers/" + dossier + "/submit", requestKey);
    }

    private static PGSimpleDataSource dataSource(PostgreSQLContainer database, String user, String password) {
        PGSimpleDataSource source = new PGSimpleDataSource();
        source.setURL(database.getJdbcUrl());
        source.setUser(user);
        source.setPassword(password);
        return source;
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
