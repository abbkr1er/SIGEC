package com.sigec.regulatory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.sigec.regulatory.RuleVersionResolver.Candidate;
import com.sigec.regulatory.RuleVersionResolver.ReferenceDateKind;
import com.sigec.regulatory.RuleVersionResolver.Scope;

/** Reads a catalog snapshot on the caller's transaction and connection. */
public final class JdbcRuleVersionCatalog {
    private static final String SQL = """
            SELECT v.id, v.rule_id, r.family, v.status, v.effective_from, v.effective_to,
                   v.priority, v.reference_date_kind, v.digest,
                   (SELECT min(d.decided_at)
                      FROM reg.change_request cr JOIN reg.decision d ON d.request_id = cr.id
                     WHERE cr.version_id = v.id AND d.decision = 'APPROVED'
                       AND d.digest = v.digest AND cr.submitted_digest = v.digest) AS approved_at,
                   (SELECT min(a.activated_at)
                      FROM reg.change_request cr
                      JOIN reg.decision d ON d.request_id = cr.id
                      JOIN reg.activation a ON a.request_id = cr.id
                     WHERE cr.version_id = v.id AND d.decision = 'APPROVED'
                       AND d.digest = v.digest AND cr.submitted_digest = v.digest
                       AND a.status = 'ACTIVATED' AND a.activated_at IS NOT NULL
                       AND d.decided_at <= a.activated_at) AS activated_at,
                   s.id AS scope_id, s.country_id, s.institution_id, s.institution_kind,
                   s.operation_kind, s.currency_id, s.category
              FROM reg.rule_version v
              JOIN reg.rule r ON r.id = v.rule_id
              LEFT JOIN reg.rule_scope s ON s.version_id = v.id
             WHERE r.family = ? AND v.status IN ('ACTIVE', 'EXPIRED')
             ORDER BY v.id, s.id
             LIMIT 1025
            """;

    public List<Candidate> load(Connection connection, String family) {
        if (connection == null || family == null || family.isBlank()) {
            throw new IllegalArgumentException("Connexion et famille requises");
        }
        Map<UUID, Row> versions = new LinkedHashMap<>();
        try (PreparedStatement query = connection.prepareStatement(SQL)) {
            query.setString(1, family);
            try (ResultSet result = query.executeQuery()) {
                int rowCount = 0;
                while (result.next()) {
                    if (++rowCount > 1024) {
                        throw new RuleResolutionException(RuleResolutionException.Reason.INVALID_CATALOG,
                                "Catalogue trop volumineux");
                    }
                    UUID id = result.getObject("id", UUID.class);
                    Row row = versions.get(id);
                    if (row == null) {
                        row = new Row(id, result.getObject("rule_id", UUID.class), result.getString("family"),
                                result.getString("status"), result.getObject("effective_from", LocalDate.class),
                                result.getObject("effective_to", LocalDate.class), result.getInt("priority"),
                                referenceDateKind(result.getString("reference_date_kind")),
                                instant(result, "approved_at"), instant(result, "activated_at"),
                                result.getString("digest"));
                        versions.put(id, row);
                    }
                    UUID scopeId = result.getObject("scope_id", UUID.class);
                    if (scopeId != null) {
                        row.scopes.add(new Scope(scopeId, result.getObject("country_id", UUID.class),
                                result.getObject("institution_id", UUID.class), result.getString("institution_kind"),
                                result.getString("operation_kind"), result.getObject("currency_id", UUID.class),
                                result.getString("category")));
                    }
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Catalogue réglementaire indisponible", ex);
        }
        return versions.values().stream().map(Row::candidate).toList();
    }

    private static Instant instant(ResultSet result, String column) throws SQLException {
        OffsetDateTime value = result.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static ReferenceDateKind referenceDateKind(String value) {
        if (value == null) {
            return null;
        }
        try {
            return ReferenceDateKind.valueOf(value);
        } catch (IllegalArgumentException ex) {
            throw new RuleResolutionException(RuleResolutionException.Reason.INVALID_CATALOG,
                    "Type de date métier inconnu");
        }
    }

    private static final class Row {
        final UUID id;
        final UUID ruleId;
        final String family;
        final String status;
        final LocalDate from;
        final LocalDate to;
        final int priority;
        final ReferenceDateKind dateKind;
        final Instant approvedAt;
        final Instant activatedAt;
        final String digest;
        final List<Scope> scopes = new ArrayList<>();

        Row(UUID id, UUID ruleId, String family, String status, LocalDate from, LocalDate to,
                int priority, ReferenceDateKind dateKind, Instant approvedAt, Instant activatedAt,
                String digest) {
            this.id = id;
            this.ruleId = ruleId;
            this.family = family;
            this.status = status;
            this.from = from;
            this.to = to;
            this.priority = priority;
            this.dateKind = dateKind;
            this.approvedAt = approvedAt;
            this.activatedAt = activatedAt;
            this.digest = digest;
        }

        Candidate candidate() {
            return new Candidate(id, ruleId, family, status, from, to, priority, dateKind,
                    approvedAt, activatedAt, digest, scopes);
        }
    }
}
