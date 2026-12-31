package com.sigec.notification;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import javax.sql.DataSource;

/** Claims one committed mail with a lease, then sends it outside the SQL transaction. */
public final class SmtpOutboxDispatcher {

    private final DataSource dataSource;
    private final SmtpGateway smtp;
    private final Clock clock;
    private final int maxAttempts;
    private final Duration lease;
    private final Duration retryDelay;

    public SmtpOutboxDispatcher(DataSource dataSource, SmtpGateway smtp, Clock clock,
            int maxAttempts, Duration lease, Duration retryDelay) {
        this.dataSource = Objects.requireNonNull(dataSource);
        this.smtp = Objects.requireNonNull(smtp);
        this.clock = Objects.requireNonNull(clock);
        if (maxAttempts < 1 || maxAttempts > 10 || lease == null || lease.isNegative() || lease.isZero()
                || retryDelay == null || retryDelay.isNegative() || retryDelay.isZero()) {
            throw new IllegalArgumentException("Invalid SMTP retry configuration");
        }
        this.maxAttempts = maxAttempts;
        this.lease = lease;
        this.retryDelay = retryDelay;
    }

    public DispatchResult dispatchOne() throws SQLException {
        Claim claim = claim();
        if (claim == null) {
            return DispatchResult.NONE;
        }
        if (claim.exhausted()) {
            return DispatchResult.ALERT;
        }
        boolean accepted;
        try {
            smtp.send(claim.mail());
            accepted = true;
        } catch (IOException failure) {
            accepted = false;
        }
        return settle(claim, accepted);
    }

    private Claim claim() throws SQLException {
        Instant now = clock.instant();
        String select = "SELECT id,sender_address,recipient_address,message_subject,message_body,"
                + "message_id,attempt_count,institution_id,correlation_id,status "
                + "FROM notify.outbox WHERE recipient_address IS NOT NULL "
                + "AND ((status IN ('PENDING','RETRY') AND available_at<=?) "
                + "OR (status='LEASED' AND lease_until<=?)) "
                + "ORDER BY available_at,id FOR UPDATE SKIP LOCKED LIMIT 1";
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(select)) {
                statement.setTimestamp(1, Timestamp.from(now));
                statement.setTimestamp(2, Timestamp.from(now));
                try (ResultSet rows = statement.executeQuery()) {
                    if (!rows.next()) {
                        connection.commit();
                        return null;
                    }
                    UUID id = rows.getObject(1, UUID.class);
                    int previousAttempts = rows.getInt(7);
                    UUID institution = rows.getObject(8, UUID.class);
                    UUID correlation = rows.getObject(9, UUID.class);
                    String previousStatus = rows.getString(10);
                    if (previousAttempts >= maxAttempts) {
                        try (PreparedStatement alert = connection.prepareStatement(
                                "UPDATE notify.outbox SET status='ALERT',alerted_at=?,lease_until=NULL,"
                                        + "lease_token=NULL,last_error_code='LEASE_EXPIRED' WHERE id=?")) {
                            alert.setTimestamp(1, Timestamp.from(now));
                            alert.setObject(2, id);
                            alert.executeUpdate();
                        }
                        recordWorkerEvent(connection, id, institution, correlation, "SMTP_ALERT",
                                previousStatus, "ALERT", previousAttempts);
                        connection.commit();
                        return new Claim(null, null, previousAttempts, true, institution, correlation);
                    }
                    OutboundMail mail = new OutboundMail(id, rows.getString(2), rows.getString(3),
                            rows.getString(4), rows.getString(5), rows.getString(6));
                    UUID token = UUID.randomUUID();
                    try (PreparedStatement update = connection.prepareStatement(
                            "UPDATE notify.outbox SET status='LEASED',lease_until=?,lease_token=?,"
                                    + "attempt_count=attempt_count+1 WHERE id=?")) {
                        update.setTimestamp(1, Timestamp.from(now.plus(lease)));
                        update.setObject(2, token);
                        update.setObject(3, id);
                        update.executeUpdate();
                    }
                    recordWorkerEvent(connection, id, institution, correlation, "SMTP_CLAIM",
                            previousStatus, "LEASED", previousAttempts + 1);
                    connection.commit();
                    return new Claim(mail, token, previousAttempts + 1, false, institution, correlation);
                }
            }
        }
    }

    private DispatchResult settle(Claim claim, boolean accepted) throws SQLException {
        Instant now = clock.instant();
        boolean alert = !accepted && claim.attemptNo() >= maxAttempts;
        String status = accepted ? "ACCEPTED_SMTP" : alert ? "ALERT" : "RETRY";
        Instant availableAt = accepted || alert ? now : now.plus(retryDelay.multipliedBy(
                1L << (claim.attemptNo() - 1)));
        String sql = "UPDATE notify.outbox SET status=?,available_at=?,lease_until=NULL,lease_token=NULL,"
                + "accepted_at=?,last_error_code=?,alerted_at=? "
                + "WHERE id=? AND lease_token=? AND status='LEASED'";
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, status);
                statement.setTimestamp(2, Timestamp.from(availableAt));
                statement.setTimestamp(3, accepted ? Timestamp.from(now) : null);
                statement.setString(4, accepted ? null : "SMTP_IO");
                statement.setTimestamp(5, alert ? Timestamp.from(now) : null);
                statement.setObject(6, claim.mail().id());
                statement.setObject(7, claim.leaseToken());
                if (statement.executeUpdate() != 1) {
                    connection.commit();
                    return DispatchResult.STALE_LEASE;
                }
            }
            recordWorkerEvent(connection, claim.mail().id(), claim.institutionId(),
                    claim.correlationId(), accepted ? "SMTP_ACCEPTED" : alert ? "SMTP_ALERT" : "SMTP_RETRY",
                    "LEASED", status, claim.attemptNo());
            connection.commit();
            return accepted ? DispatchResult.ACCEPTED : alert ? DispatchResult.ALERT : DispatchResult.RETRY;
        }
    }

    private static void recordWorkerEvent(Connection connection, UUID id, UUID institution,
            UUID correlation, String action, String before, String after, int attempt) throws SQLException {
        String eventSql = "INSERT INTO audit.event (actor_identity,actor_kind,role_snapshot,"
                + "institution_id,action,object_type,object_id,object_version,result,channel,"
                + "correlation_id) VALUES ('sigec-notify-worker','SERVICE','{}'::jsonb,?,?,'SMTP_OUTBOX',"
                + "?,?,'SUCCESS','WORKER',?) RETURNING id";
        UUID eventId;
        try (PreparedStatement statement = connection.prepareStatement(eventSql)) {
            statement.setObject(1, institution);
            statement.setString(2, action);
            statement.setObject(3, id);
            statement.setString(4, Integer.toString(attempt));
            statement.setObject(5, correlation);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new SQLException("SMTP worker audit was not stored");
                }
                eventId = rows.getObject(1, UUID.class);
            }
        }
        try (PreparedStatement detail = connection.prepareStatement(
                "INSERT INTO audit.detail(event_id,field_name,before_value,after_value,value_type) "
                        + "VALUES (?,'status',?::jsonb,?::jsonb,'STRING')")) {
            detail.setObject(1, eventId);
            detail.setString(2, "\"" + before + "\"");
            detail.setString(3, "\"" + after + "\"");
            detail.executeUpdate();
        }
    }

    public enum DispatchResult { NONE, ACCEPTED, RETRY, ALERT, STALE_LEASE }

    public record OutboundMail(UUID id, String sender, String recipient, String subject,
            String body, String messageId) {
    }

    @FunctionalInterface
    public interface SmtpGateway {
        void send(OutboundMail mail) throws IOException;
    }

    private record Claim(OutboundMail mail, UUID leaseToken, int attemptNo, boolean exhausted,
            UUID institutionId, UUID correlationId) {
    }
}
