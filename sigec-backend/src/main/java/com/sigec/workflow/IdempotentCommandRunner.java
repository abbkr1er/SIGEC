package com.sigec.workflow;

import com.sigec.shared.IdempotencyConflictException;
import com.sigec.shared.StaleVersionException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;
import javax.sql.DataSource;

/** Executes one authorized command and its idempotency result in one PostgreSQL transaction. */
public final class IdempotentCommandRunner {

    private final DataSource dataSource;

    public IdempotentCommandRunner(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource);
    }

    public CommandResult execute(CommandKey key, byte[] canonicalBody, AuthorizationCheck authorization,
            CommandAction action) throws SQLException {
        Objects.requireNonNull(key);
        Objects.requireNonNull(authorization);
        Objects.requireNonNull(action);
        String requestDigest = fingerprint(key, Objects.requireNonNull(canonicalBody));

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                setInstitution(connection, key.institutionId());
                authorization.verify(connection);
                CommandResult result;
                if (reserve(connection, key, requestDigest)) {
                    CommandResult executed = Objects.requireNonNull(action.run(connection));
                    result = complete(connection, key, executed);
                } else {
                    result = replay(connection, key, requestDigest);
                }
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    public static void requireVersionMatch(int updatedRows) {
        if (updatedRows != 1) {
            throw new StaleVersionException();
        }
    }

    private static String fingerprint(CommandKey key, byte[] canonicalBody) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] method = key.method().getBytes(StandardCharsets.UTF_8);
            byte[] target = key.targetPath().getBytes(StandardCharsets.UTF_8);
            for (byte[] part : new byte[][] {method, target, canonicalBody}) {
                digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(part.length).array());
                digest.update(part);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 unavailable", impossible);
        }
    }

    private static void setInstitution(Connection connection, UUID institutionId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT set_config('sigec.institution_id', ?, true)")) {
            statement.setString(1, institutionId.toString());
            statement.execute();
        }
    }

    private static boolean reserve(Connection connection, CommandKey key, String digest) throws SQLException {
        String sql = "INSERT INTO workflow.idempotency_record "
                + "(institution_id,client_key,http_method,target_path,idempotency_key,request_digest) "
                + "VALUES (?,?,?,?,?,?) ON CONFLICT (client_key,institution_id,http_method,target_path,idempotency_key) "
                + "DO NOTHING RETURNING id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, key.institutionId());
            statement.setString(2, key.clientKey());
            statement.setString(3, key.method());
            statement.setString(4, key.targetPath());
            statement.setString(5, key.idempotencyKey());
            statement.setString(6, digest);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    private static CommandResult complete(Connection connection, CommandKey key, CommandResult result)
            throws SQLException {
        String sql = "UPDATE workflow.idempotency_record SET response_status=?, response_body=?::jsonb, "
                + "response_location=?, response_etag=?, "
                + "completed=true, completed_at=now() WHERE client_key=? AND institution_id=? "
                + "AND http_method=? AND target_path=? AND idempotency_key=? RETURNING response_body::text";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, result.status());
            statement.setString(2, result.bodyJson());
            statement.setString(3, result.location());
            statement.setString(4, result.etag());
            bindKey(statement, key, 5);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new SQLException("Missing idempotency reservation");
                }
                return new CommandResult(result.status(), rows.getString(1), result.location(), result.etag());
            }
        }
    }

    private static CommandResult replay(Connection connection, CommandKey key, String digest)
            throws SQLException {
        String sql = "SELECT request_digest,response_status,response_body::text,completed,"
                + "response_location,response_etag "
                + "FROM workflow.idempotency_record WHERE client_key=? AND institution_id=? "
                + "AND http_method=? AND target_path=? AND idempotency_key=? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bindKey(statement, key, 1);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new SQLException("Idempotency conflict row not visible");
                }
                if (!rows.getString(1).equals(digest)) {
                    throw new IdempotencyConflictException();
                }
                if (!rows.getBoolean(4)) {
                    throw new SQLException("Incomplete idempotency reservation");
                }
                return new CommandResult(rows.getInt(2), rows.getString(3), rows.getString(5),
                        rows.getString(6));
            }
        }
    }

    private static void bindKey(PreparedStatement statement, CommandKey key, int start) throws SQLException {
        statement.setString(start, key.clientKey());
        statement.setObject(start + 1, key.institutionId());
        statement.setString(start + 2, key.method());
        statement.setString(start + 3, key.targetPath());
        statement.setString(start + 4, key.idempotencyKey());
    }

    public record CommandKey(UUID institutionId, String clientKey, String method, String targetPath,
            String idempotencyKey) {
        public CommandKey {
            Objects.requireNonNull(institutionId);
            Objects.requireNonNull(clientKey);
            Objects.requireNonNull(method);
            Objects.requireNonNull(targetPath);
            Objects.requireNonNull(idempotencyKey);
            if (clientKey.isBlank() || clientKey.length() > 128 || !method.equals("POST")
                    || targetPath.isBlank() || targetPath.length() > 512
                    || !idempotencyKey.matches("[A-Za-z0-9._:-]{1,128}")) {
                throw new IllegalArgumentException("Invalid command identity");
            }
        }
    }

    public record CommandResult(int status, String bodyJson, String location, String etag) {
        public CommandResult(int status, String bodyJson) {
            this(status, bodyJson, null, null);
        }

        public CommandResult {
            if (status < 200 || status > 299 || bodyJson == null
                    || hasLineBreak(location) || hasLineBreak(etag)) {
                throw new IllegalArgumentException("Invalid command result");
            }
        }

        private static boolean hasLineBreak(String value) {
            return value != null && (value.contains("\r") || value.contains("\n"));
        }
    }

    @FunctionalInterface
    public interface AuthorizationCheck {
        void verify(Connection connection) throws SQLException;
    }

    @FunctionalInterface
    public interface CommandAction {
        CommandResult run(Connection connection) throws SQLException;
    }
}
