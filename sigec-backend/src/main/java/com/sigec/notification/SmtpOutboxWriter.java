package com.sigec.notification;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Objects;
import java.util.UUID;

/** Enqueues a synthetic SMTP message on the caller's business transaction. */
public final class SmtpOutboxWriter {

    public void enqueue(Connection connection, MailEvent event) {
        Objects.requireNonNull(connection);
        Objects.requireNonNull(event);
        String sql = "INSERT INTO notify.outbox (event_key,event_type,object_type,object_id,"
                + "correlation_id,payload,status,available_at,attempt_count,institution_id,"
                + "recipient_address,sender_address,message_subject,message_body,message_id) "
                + "VALUES (?,?,?,?,?,'{}'::jsonb,'PENDING',now(),0,?,?,?,?,?,?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, event.eventKey());
            statement.setString(2, event.eventType());
            statement.setString(3, event.objectType());
            statement.setObject(4, event.objectId());
            statement.setObject(5, event.correlationId());
            statement.setObject(6, event.institutionId());
            statement.setString(7, event.recipient());
            statement.setString(8, event.sender());
            statement.setString(9, event.subject());
            statement.setString(10, event.body());
            statement.setString(11, UUID.randomUUID() + "@sigec.example.test");
            statement.executeUpdate();
        } catch (SQLException failure) {
            throw new OutboxUnavailableException(failure);
        }
    }

    public record MailEvent(UUID institutionId, String eventKey, String eventType, String objectType,
            UUID objectId, UUID correlationId, String recipient, String sender, String subject,
            String body) {
        public MailEvent {
            Objects.requireNonNull(institutionId);
            Objects.requireNonNull(objectId);
            Objects.requireNonNull(correlationId);
            requireText(eventKey, 256);
            requireText(eventType, 128);
            requireText(objectType, 128);
            requireAddress(recipient);
            requireAddress(sender);
            requireText(subject, 200);
            requireText(body, 4096);
            if (subject.contains("\r") || subject.contains("\n")) {
                throw new IllegalArgumentException("Invalid mail subject");
            }
        }

        private static void requireAddress(String address) {
            if (address == null || address.length() > 254
                    || !address.matches("[A-Za-z0-9._+-]+@(?:[A-Za-z0-9-]+\\.)*example\\.test")) {
                throw new IllegalArgumentException("Only controlled example.test addresses are allowed");
            }
        }

        private static void requireText(String value, int max) {
            if (value == null || value.isBlank() || value.length() > max) {
                throw new IllegalArgumentException("Invalid mail event metadata");
            }
        }
    }
}
