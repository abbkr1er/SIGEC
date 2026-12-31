package com.sigec.audit;

import com.sigec.workflow.IdempotentCommandRunner.CommandAction;
import com.sigec.workflow.IdempotentCommandRunner.CommandResult;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Writes a successful mutation and its audit evidence on the command's connection. */
public final class AuditedCommandAction implements CommandAction {

    private final Mutation mutation;

    public AuditedCommandAction(Mutation mutation) {
        this.mutation = Objects.requireNonNull(mutation);
    }

    @Override
    public CommandResult run(Connection connection) throws SQLException {
        MutationOutcome outcome = Objects.requireNonNull(mutation.apply(connection));
        try {
            append(connection, outcome.audit());
        } catch (SQLException failure) {
            throw new AuditUnavailableException(failure);
        }
        return outcome.response();
    }

    private static void append(Connection connection, AuditEvent event) throws SQLException {
        String sql = "INSERT INTO audit.event (actor_id,actor_identity,actor_kind,role_snapshot,"
                + "institution_id,action,object_type,object_id,object_version,result,channel,reason,"
                + "correlation_id,ticket) VALUES (?,?,?,?::jsonb,?,?,?,?,?,'SUCCESS',?,?,?,?) RETURNING id";
        UUID eventId;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            AuditActor actor = event.actor();
            statement.setObject(1, actor.accountId());
            statement.setString(2, actor.identity());
            statement.setString(3, actor.kind());
            statement.setString(4, actor.roleSnapshotJson());
            statement.setObject(5, actor.institutionId());
            statement.setString(6, event.action());
            statement.setString(7, event.objectType());
            statement.setObject(8, event.objectId());
            statement.setString(9, event.objectVersion());
            statement.setString(10, event.channel());
            statement.setString(11, event.reason());
            statement.setObject(12, event.correlationId());
            statement.setString(13, event.ticket());
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new SQLException("Audit event was not stored");
                }
                eventId = rows.getObject(1, UUID.class);
            }
        }
        String detailSql = "INSERT INTO audit.detail (event_id,field_name,before_value,after_value,"
                + "value_type,version_ref) VALUES (?,?,?::jsonb,?::jsonb,?,?)";
        try (PreparedStatement statement = connection.prepareStatement(detailSql)) {
            for (AuditChange change : event.changes()) {
                statement.setObject(1, eventId);
                statement.setString(2, change.fieldName());
                statement.setString(3, change.beforeJson());
                statement.setString(4, change.afterJson());
                statement.setString(5, change.valueType());
                statement.setString(6, change.versionRef());
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    @FunctionalInterface
    public interface Mutation {
        MutationOutcome apply(Connection connection) throws SQLException;
    }

    public record MutationOutcome(CommandResult response, AuditEvent audit) {
        public MutationOutcome {
            Objects.requireNonNull(response);
            Objects.requireNonNull(audit);
        }
    }

    public record AuditActor(UUID accountId, String identity, String kind, String roleSnapshotJson,
            UUID institutionId) {
        public AuditActor {
            requireText(identity);
            requireText(kind);
            requireText(roleSnapshotJson);
            Objects.requireNonNull(institutionId);
        }
    }

    public record AuditEvent(AuditActor actor, String action, String objectType, UUID objectId,
            String objectVersion, String channel, String reason, UUID correlationId, String ticket,
            List<AuditChange> changes) {
        public AuditEvent {
            Objects.requireNonNull(actor);
            requireText(action);
            requireText(objectType);
            Objects.requireNonNull(objectId);
            requireText(channel);
            Objects.requireNonNull(correlationId);
            changes = List.copyOf(changes);
            if (changes.isEmpty()) {
                throw new IllegalArgumentException("A mutation needs audit details");
            }
        }
    }

    public record AuditChange(String fieldName, String beforeJson, String afterJson, String valueType,
            String versionRef) {
        public AuditChange {
            requireText(fieldName);
            requireText(valueType);
            if (beforeJson == null && afterJson == null && versionRef == null) {
                throw new IllegalArgumentException("Missing audit change values or version reference");
            }
        }
    }

    private static void requireText(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Missing audit metadata");
        }
    }
}
