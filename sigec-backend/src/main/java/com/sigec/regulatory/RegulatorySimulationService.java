package com.sigec.regulatory;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import javax.sql.DataSource;

import org.springframework.security.access.AccessDeniedException;

import com.sigec.access.IdentityPermissions;
import com.sigec.access.IdentitySnapshot;
import com.sigec.regulatory.DeclarativeRuleCalculator.Evaluation;
import com.sigec.regulatory.DeclarativeRuleCalculator.Fact;
import com.sigec.regulatory.DeclarativeRuleCalculator.Outcome;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Simulates a draft against an activated version using synthetic facts, without business mutations. */
public final class RegulatorySimulationService {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final DataSource dataSource;
    private final IdentityPermissions identities;
    private final DeclarativeRuleCalculator calculator;
    private final RegulatoryFingerprint fingerprint = new RegulatoryFingerprint();
    private final Clock clock;

    public RegulatorySimulationService(DataSource dataSource, IdentityPermissions identities,
            DeclarativeRuleCalculator calculator, Clock clock) {
        this.dataSource = Objects.requireNonNull(dataSource);
        this.identities = Objects.requireNonNull(identities);
        this.calculator = Objects.requireNonNull(calculator);
        this.clock = Objects.requireNonNull(clock);
    }

    public Comparison compare(UUID requestId, UUID baselineVersionId, String issuer, String subject,
            Map<String, Fact> facts, UUID correlationId) throws SQLException {
        Objects.requireNonNull(requestId);
        Objects.requireNonNull(baselineVersionId);
        Objects.requireNonNull(correlationId);
        Map<String, Fact> syntheticFacts = Map.copyOf(facts);
        IdentitySnapshot actor = identities.resolve(issuer, subject);
        if (actor == null || actor.personId() == null || actor.accountId() == null
                || !actor.hasPermission("SUBMIT", "reg.change_request")) {
            throw new AccessDeniedException("Simulation réglementaire refusée");
        }
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Version draft = draft(connection, requestId, actor.personId());
                Version baseline = baseline(connection, baselineVersionId, draft.ruleId);
                RegulatoryChangeService.requireScope(connection, draft.id, actor);
                RegulatoryChangeService.requireScope(connection, baseline.id, actor);
                String draftDigest = fingerprint.compute(connection, draft.id);
                if (!fingerprint.compute(connection, baseline.id).equals(baseline.digest)
                        || !approvedAndActivated(connection, baseline.id, baseline.digest, clock.instant())) {
                    throw new IllegalStateException("Version historique non approuvée ou altérée");
                }
                String status = "PASS";
                String reason = "COMPARABLE";
                String oldValue = null;
                String newValue = null;
                String delta = null;
                try {
                    Evaluation oldResult = calculator.evaluate(baseline.dsl, syntheticFacts);
                    Evaluation newResult = calculator.evaluate(draft.dsl, syntheticFacts);
                    if (oldResult.outcome() != Outcome.APPLIED || newResult.outcome() != Outcome.APPLIED
                            || !oldResult.type().equals(newResult.type())) {
                        status = "BLOCKED";
                        reason = "NON_COMPARABLE";
                    } else {
                        oldValue = oldResult.value().toPlainString();
                        newValue = newResult.value().toPlainString();
                        delta = new BigDecimal(newValue).subtract(new BigDecimal(oldValue)).toPlainString();
                    }
                } catch (RuleEvaluationException | InvalidRuleDefinitionException invalid) {
                    status = "BLOCKED";
                    reason = "EVALUATION_BLOCKED";
                }
                String contextJson = contextJson(syntheticFacts, baseline.id);
                String resultJson = json(new Report(status, reason, baseline.id, draft.id,
                        baseline.digest, draftDigest, oldValue, newValue, delta));
                UUID simulationId;
                try (PreparedStatement insert = connection.prepareStatement("""
                        INSERT INTO reg.simulation(request_id,context,result,tested_digest,status)
                        VALUES (?,?::jsonb,?::jsonb,?,?) RETURNING id
                        """)) {
                    insert.setObject(1, requestId);
                    insert.setString(2, contextJson);
                    insert.setString(3, resultJson);
                    insert.setString(4, draftDigest);
                    insert.setString(5, status);
                    try (ResultSet row = insert.executeQuery()) {
                        if (!row.next()) throw new SQLException("Simulation non enregistrée");
                        simulationId = row.getObject(1, UUID.class);
                    }
                }
                audit(connection, actor, issuer + "|" + subject, correlationId, simulationId,
                        draftDigest, baseline.id, status, oldValue, newValue, delta);
                connection.commit();
                return new Comparison(simulationId, status, reason, baseline.id, draft.id,
                        baseline.digest, draftDigest, oldValue, newValue, delta);
            } catch (SQLException | RuntimeException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    private static Version draft(Connection connection, UUID requestId, UUID makerId) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT v.id,v.rule_id,v.status,v.digest,v.dsl::text,q.status AS request_status,q.maker_id
                FROM reg.change_request q JOIN reg.rule_version v ON v.id=q.version_id
                WHERE q.id=? FOR UPDATE OF q,v
                """)) {
            query.setObject(1, requestId);
            try (ResultSet row = query.executeQuery()) {
                if (!row.next() || !"DRAFT".equals(row.getString("request_status"))
                        || !"DRAFT".equals(row.getString("status"))
                        || !makerId.equals(row.getObject("maker_id", UUID.class))) {
                    throw new AccessDeniedException("Brouillon de simulation refusé");
                }
                return new Version(row.getObject("id", UUID.class), row.getObject("rule_id", UUID.class),
                        row.getString("status"), row.getString("digest"), row.getString("dsl"));
            }
        }
    }

    private static Version baseline(Connection connection, UUID versionId, UUID ruleId) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT id,rule_id,status,digest,dsl::text FROM reg.rule_version WHERE id=?
                """)) {
            query.setObject(1, versionId);
            try (ResultSet row = query.executeQuery()) {
                if (!row.next() || !ruleId.equals(row.getObject("rule_id", UUID.class))
                        || !("ACTIVE".equals(row.getString("status"))
                            || "EXPIRED".equals(row.getString("status")))) {
                    throw new IllegalStateException("Version de référence non active ou sans lien");
                }
                return new Version(row.getObject("id", UUID.class), row.getObject("rule_id", UUID.class),
                        row.getString("status"), row.getString("digest"), row.getString("dsl"));
            }
        }
    }

    private static boolean approvedAndActivated(Connection connection, UUID versionId, String digest,
            Instant knownAt) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT 1 FROM reg.change_request q
                JOIN reg.decision d ON d.request_id=q.id
                JOIN reg.activation a ON a.request_id=q.id
                WHERE q.version_id=? AND q.submitted_digest=? AND d.digest=?
                  AND d.decision='APPROVED' AND a.status='ACTIVATED'
                  AND d.decided_at<=a.activated_at AND a.activated_at<=? LIMIT 1
                """)) {
            query.setObject(1, versionId);
            query.setString(2, digest);
            query.setString(3, digest);
            query.setObject(4, OffsetDateTime.ofInstant(knownAt, java.time.ZoneOffset.UTC));
            try (ResultSet row = query.executeQuery()) {
                return row.next();
            }
        }
    }

    private static String contextJson(Map<String, Fact> facts, UUID baselineId) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (var entry : facts.entrySet()) {
            values.put(entry.getKey(), Map.of("type", entry.getValue().type().kind().name(),
                    "currency", entry.getValue().type().currency() == null ? "" : entry.getValue().type().currency(),
                    "value", entry.getValue().raw()));
        }
        return json(Map.of("synthetic", true, "baselineVersionId", baselineId.toString(), "facts", values));
    }

    private static String json(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (JacksonException failure) {
            throw new IllegalStateException("Rapport de simulation illisible", failure);
        }
    }

    private static void audit(Connection connection, IdentitySnapshot actor, String identity,
            UUID correlationId, UUID simulationId, String digest, UUID baselineId, String status,
            String oldValue, String newValue, String delta) throws SQLException {
        UUID eventId;
        try (PreparedStatement insert = connection.prepareStatement("""
                INSERT INTO audit.event(actor_id,actor_identity,actor_kind,role_snapshot,institution_id,
                  action,object_type,object_id,object_version,result,channel,reason,correlation_id,ticket)
                VALUES (?,?,'HUMAN',?::jsonb,?,'REG_SIMULATED','REG_SIMULATION',?,?,'SUCCESS',
                  'INTERNAL',?,?, 'SIG-022') RETURNING id
                """)) {
            insert.setObject(1, actor.accountId());
            insert.setString(2, identity);
            insert.setString(3, "{\"scopeId\":\"" + actor.scopeId()
                    + "\",\"permission\":\"SUBMIT reg.change_request\"}");
            insert.setObject(4, actor.institutionId());
            insert.setObject(5, simulationId);
            insert.setString(6, digest);
            insert.setString(7, status);
            insert.setObject(8, correlationId);
            try (ResultSet row = insert.executeQuery()) {
                if (!row.next()) throw new SQLException("Audit de simulation absent");
                eventId = row.getObject(1, UUID.class);
            }
        }
        try (PreparedStatement insert = connection.prepareStatement("""
                INSERT INTO audit.detail(event_id,field_name,before_value,after_value,value_type,version_ref)
                VALUES (?,?,to_jsonb(?::text),to_jsonb(?::text),'TEXT',?)
                """)) {
            detail(insert, eventId, "status", null, status, digest);
            detail(insert, eventId, "baseline_version", null, baselineId.toString(), digest);
            detail(insert, eventId, "old_value", null, oldValue, digest);
            detail(insert, eventId, "new_value", null, newValue, digest);
            detail(insert, eventId, "delta", null, delta, digest);
        }
    }

    private static void detail(PreparedStatement statement, UUID id, String field,
            String before, String after, String digest) throws SQLException {
        statement.setObject(1, id);
        statement.setString(2, field);
        statement.setString(3, before);
        statement.setString(4, after);
        statement.setString(5, digest);
        if (statement.executeUpdate() != 1) throw new SQLException("Détail de simulation absent");
    }

    public record Comparison(UUID simulationId, String status, String reason, UUID baselineVersionId,
            UUID draftVersionId, String baselineDigest, String draftDigest, String oldValue,
            String newValue, String delta) { }

    private record Version(UUID id, UUID ruleId, String status, String digest, String dsl) { }

    private record Report(String status, String reason, UUID baselineVersionId, UUID draftVersionId,
            String baselineDigest, String draftDigest, String oldValue, String newValue, String delta) { }
}
