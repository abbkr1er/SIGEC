package com.sigec.regulatory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import javax.sql.DataSource;

import com.sigec.access.IdentityPermissions;
import com.sigec.access.IdentitySnapshot;
import com.sigec.notification.SmtpOutboxWriter;
import com.sigec.notification.SmtpOutboxWriter.MailEvent;
import org.springframework.security.access.AccessDeniedException;

/** Internal transition service. The supplied data source must use the regulatory service role. */
public final class RegulatoryChangeService {
    private final DataSource dataSource;
    private final IdentityPermissions identities;
    private final RuleValidation validation;
    private final RecipientPlan recipients;
    private final Clock clock;
    private final RegulatoryFingerprint fingerprint = new RegulatoryFingerprint();
    private final SmtpOutboxWriter outbox = new SmtpOutboxWriter();

    public RegulatoryChangeService(DataSource dataSource, IdentityPermissions identities,
            RuleValidation validation, RecipientPlan recipients, Clock clock) {
        this.dataSource = Objects.requireNonNull(dataSource);
        this.identities = Objects.requireNonNull(identities);
        this.validation = Objects.requireNonNull(validation);
        this.recipients = Objects.requireNonNull(recipients);
        this.clock = Objects.requireNonNull(clock);
    }

    public String submit(UUID requestId, String issuer, String subject, String reason, UUID correlationId)
            throws SQLException {
        requireReason(reason);
        Objects.requireNonNull(correlationId);
        IdentitySnapshot actor = identities.resolve(issuer, subject);
        requirePermission(actor, "SUBMIT");
        return transaction(connection -> {
            Draft draft = lock(connection, requestId);
            if (!"DRAFT".equals(draft.requestStatus) || !"DRAFT".equals(draft.versionStatus)
                    || !actor.personId().equals(draft.makerId)) {
                throw new IllegalStateException("Demande non soumettable");
            }
            requireScope(connection, draft.versionId, actor);
            validateMetadata(draft);
            validation.validate(draft.ruleCode, draft.dsl);
            requireLegalReference(connection, draft.versionId, LocalDate.now(clock));
            String digest = fingerprint.compute(connection, draft.versionId);
            requireSimulation(connection, requestId, digest);
            update(connection, "UPDATE reg.change_request SET status='SUBMITTED',submitted_digest=?,"
                    + "effective_on=?,reason=? WHERE id=? AND status='DRAFT'", digest,
                    draft.effectiveFrom, reason, requestId);
            update(connection, "UPDATE reg.rule_version SET status='SUBMITTED',digest=? "
                    + "WHERE id=? AND status='DRAFT'", digest, draft.versionId);
            evidence(connection, actor, issuer + "|" + subject, "REG_SUBMITTED", draft,
                    digest, reason, correlationId, List.of(
                            new Change("version.status", "DRAFT", "SUBMITTED"),
                            new Change("version.digest", draft.versionDigest, digest),
                            new Change("request.status", "DRAFT", "SUBMITTED"),
                            new Change("request.submitted_digest", draft.submittedDigest, digest),
                            new Change("request.reason", draft.requestReason, reason),
                            new Change("request.effective_on", String.valueOf(draft.requestEffectiveOn),
                                    String.valueOf(draft.effectiveFrom))));
            return digest;
        });
    }

    public void approve(UUID requestId, String issuer, String subject, String reason, UUID correlationId)
            throws SQLException {
        requireReason(reason);
        Objects.requireNonNull(correlationId);
        IdentitySnapshot actor = identities.resolve(issuer, subject);
        requirePermission(actor, "APPROVE");
        identities.requireRegulatoryApprover(actor, requestId);
        transaction(connection -> {
            Draft draft = lock(connection, requestId);
            if (!"SUBMITTED".equals(draft.requestStatus) || !"SUBMITTED".equals(draft.versionStatus)
                    || actor.personId().equals(draft.makerId)) {
                throw new AccessDeniedException("Approbation réglementaire refusée");
            }
            requireScope(connection, draft.versionId, actor);
            validateMetadata(draft);
            validation.validate(draft.ruleCode, draft.dsl);
            String digest = fingerprint.compute(connection, draft.versionId);
            if (!digest.equals(draft.submittedDigest) || !digest.equals(draft.versionDigest)) {
                throw new IllegalStateException("Contenu modifié après soumission");
            }
            requireSimulation(connection, requestId, digest);
            familyLock(connection, draft.family);
            requireNoConflict(connection, draft);
            Instant now = clock.instant();
            update(connection, "INSERT INTO reg.decision(request_id,checker_id,decision,reason,digest,decided_at) "
                    + "VALUES (?,?, 'APPROVED',?,?,?)", requestId, actor.personId(), reason, digest,
                    OffsetDateTime.ofInstant(now, ZoneOffset.UTC));
            update(connection, "UPDATE reg.change_request SET status='APPROVED' WHERE id=? AND status='SUBMITTED'",
                    requestId);
            update(connection, "UPDATE reg.rule_version SET status='APPROVED_SCHEDULED' "
                    + "WHERE id=? AND status='SUBMITTED'", draft.versionId);
            Instant scheduledAt = draft.effectiveFrom.atStartOfDay(ZoneId.of(draft.effectiveZone)).toInstant();
            update(connection, "INSERT INTO reg.activation(request_id,scheduled_at,status) "
                    + "VALUES (?,?,'PENDING')", requestId, OffsetDateTime.ofInstant(scheduledAt, ZoneOffset.UTC));
            evidence(connection, actor, issuer + "|" + subject, "REG_APPROVED", draft,
                    digest, reason, correlationId, List.of(
                            new Change("decision.status", null, "APPROVED"),
                            new Change("decision.checker_id", null, actor.personId().toString()),
                            new Change("decision.digest", null, digest),
                            new Change("decision.reason", null, reason),
                            new Change("decision.decided_at", null, now.toString()),
                            new Change("request.status", "SUBMITTED", "APPROVED"),
                            new Change("version.status", "SUBMITTED", "APPROVED_SCHEDULED"),
                            new Change("activation.status", null, "PENDING"),
                            new Change("activation.scheduled_at", null, scheduledAt.toString())));
            return null;
        });
    }

    public void reject(UUID requestId, String issuer, String subject, String reason, UUID correlationId)
            throws SQLException {
        requireReason(reason);
        Objects.requireNonNull(correlationId);
        IdentitySnapshot actor = identities.resolve(issuer, subject);
        requirePermission(actor, "APPROVE");
        identities.requireRegulatoryApprover(actor, requestId);
        transaction(connection -> {
            Draft draft = lock(connection, requestId);
            if (!"SUBMITTED".equals(draft.requestStatus) || !"SUBMITTED".equals(draft.versionStatus)
                    || actor.personId().equals(draft.makerId)) {
                throw new AccessDeniedException("Rejet réglementaire refusé");
            }
            requireScope(connection, draft.versionId, actor);
            String digest = fingerprint.compute(connection, draft.versionId);
            if (!digest.equals(draft.submittedDigest) || !digest.equals(draft.versionDigest)) {
                throw new IllegalStateException("Contenu modifié après soumission");
            }
            Instant now = clock.instant();
            update(connection, "INSERT INTO reg.decision(request_id,checker_id,decision,reason,digest,decided_at) "
                    + "VALUES (?,?,'REJECTED',?,?,?)", requestId, actor.personId(), reason, digest,
                    OffsetDateTime.ofInstant(now, ZoneOffset.UTC));
            update(connection, "UPDATE reg.change_request SET status='REJECTED' "
                    + "WHERE id=? AND status='SUBMITTED'", requestId);
            update(connection, "UPDATE reg.rule_version SET status='REJECTED' "
                    + "WHERE id=? AND status='SUBMITTED'", draft.versionId);
            evidence(connection, actor, issuer + "|" + subject, "REG_REJECTED", draft,
                    digest, reason, correlationId, List.of(
                            new Change("decision.status", null, "REJECTED"),
                            new Change("decision.checker_id", null, actor.personId().toString()),
                            new Change("decision.digest", null, digest),
                            new Change("decision.reason", null, reason),
                            new Change("decision.decided_at", null, now.toString()),
                            new Change("request.status", "SUBMITTED", "REJECTED"),
                            new Change("version.status", "SUBMITTED", "REJECTED")));
            return null;
        });
    }

    /** Called only by a trusted scheduler. Returns false for an already completed activation. */
    boolean activateDue(UUID requestId, UUID correlationId) throws SQLException {
        Objects.requireNonNull(correlationId);
        return transaction(connection -> {
            Draft draft = lock(connection, requestId);
            Activation activation = lockActivation(connection, requestId);
            if ("ACTIVATED".equals(activation.status) && "ACTIVE".equals(draft.versionStatus)) {
                return false;
            }
            if (!"APPROVED".equals(draft.requestStatus)
                    || !"APPROVED_SCHEDULED".equals(draft.versionStatus)
                    || !"PENDING".equals(activation.status)) {
                throw new IllegalStateException("Activation réglementaire incohérente");
            }
            Instant now = clock.instant();
            if (now.isBefore(activation.scheduledAt)) {
                throw new IllegalStateException("Date d'effet non atteinte");
            }
            String digest = fingerprint.compute(connection, draft.versionId);
            if (!digest.equals(draft.versionDigest) || !digest.equals(draft.submittedDigest)) {
                throw new IllegalStateException("Empreinte réglementaire modifiée");
            }
            familyLock(connection, draft.family);
            requireNoConflict(connection, draft);
            update(connection, "UPDATE reg.activation SET status='ACTIVATED',activated_at=? "
                    + "WHERE request_id=? AND status='PENDING'", OffsetDateTime.ofInstant(now, ZoneOffset.UTC),
                    requestId);
            update(connection, "UPDATE reg.rule_version SET status='ACTIVE' "
                    + "WHERE id=? AND status='APPROVED_SCHEDULED'", draft.versionId);
            evidence(connection, null, "sigec-regulatory-scheduler", "REG_ACTIVATED", draft,
                    digest, "Échéance approuvée", correlationId, List.of(
                            new Change("activation.status", "PENDING", "ACTIVATED"),
                            new Change("activation.activated_at", null, now.toString()),
                            new Change("version.status", "APPROVED_SCHEDULED", "ACTIVE")));
            return true;
        });
    }

    private Draft lock(Connection connection, UUID requestId) throws SQLException {
        Objects.requireNonNull(requestId);
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT q.version_id,q.status AS request_status,q.maker_id,q.submitted_digest,
                       q.reason AS request_reason,q.effective_on AS request_effective_on,
                       v.status AS version_status,v.digest,v.effective_from,v.effective_to,
                       v.priority,v.effective_zone,v.reference_date_kind,v.dsl::text,
                       r.code,r.family
                FROM reg.change_request q JOIN reg.rule_version v ON v.id=q.version_id
                JOIN reg.rule r ON r.id=v.rule_id WHERE q.id=? FOR UPDATE OF q,v
                """)) {
            query.setObject(1, requestId);
            try (ResultSet row = query.executeQuery()) {
                if (!row.next()) throw new IllegalArgumentException("Demande réglementaire absente");
                return new Draft(requestId, row.getObject("version_id", UUID.class),
                        row.getObject("maker_id", UUID.class), row.getString("request_status"),
                        row.getString("version_status"), row.getString("submitted_digest"),
                        row.getString("request_reason"), row.getObject("request_effective_on", LocalDate.class),
                        row.getString("digest"), row.getObject("effective_from", LocalDate.class),
                        row.getObject("effective_to", LocalDate.class), row.getInt("priority"),
                        row.getString("effective_zone"), row.getString("reference_date_kind"),
                        row.getString("dsl"), row.getString("code"), row.getString("family"));
            }
        }
    }

    private static Activation lockActivation(Connection connection, UUID requestId) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT status,scheduled_at FROM reg.activation WHERE request_id=? FOR UPDATE")) {
            query.setObject(1, requestId);
            try (ResultSet row = query.executeQuery()) {
                if (!row.next()) throw new IllegalStateException("Programmation absente");
                return new Activation(row.getString(1), row.getObject(2, OffsetDateTime.class).toInstant());
            }
        }
    }

    private static void requirePermission(IdentitySnapshot actor, String action) {
        if (actor == null || actor.personId() == null || actor.accountId() == null
                || !actor.hasPermission(action, "reg.change_request")) {
            throw new AccessDeniedException("Permission réglementaire absente");
        }
    }

    private static void requireScope(Connection connection, UUID versionId, IdentitySnapshot actor)
            throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT s.country_id,s.institution_id,i.country_id AS institution_country
                FROM reg.rule_scope s LEFT JOIN org.institution i ON i.id=s.institution_id
                WHERE s.version_id=?
                """)) {
            query.setObject(1, versionId);
            boolean found = false;
            try (ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    found = true;
                    UUID country = row.getObject("country_id", UUID.class);
                    UUID institution = row.getObject("institution_id", UUID.class);
                    UUID institutionCountry = row.getObject("institution_country", UUID.class);
                    boolean allowed = "INSTITUTION".equals(actor.scopeKind())
                            ? institution != null && institution.equals(actor.institutionId())
                                && (country == null || country.equals(actor.countryId()))
                            : "COUNTRY".equals(actor.scopeKind())
                                && actor.countryId() != null
                                && (country != null || institution != null)
                                && (country == null || country.equals(actor.countryId()))
                                && (institution == null || actor.countryId().equals(institutionCountry));
                    if (!allowed) throw new AccessDeniedException("Portée réglementaire refusée");
                }
            }
            if (!found) throw new AccessDeniedException("Portée réglementaire absente");
        }
    }

    private static void validateMetadata(Draft draft) {
        if (draft.referenceDateKind == null || draft.effectiveZone == null) {
            throw new IllegalStateException("Date métier ou fuseau manquant");
        }
        try {
            RuleVersionResolver.ReferenceDateKind.valueOf(draft.referenceDateKind);
            ZoneId.of(draft.effectiveZone);
        } catch (IllegalArgumentException | DateTimeException invalid) {
            throw new IllegalStateException("Date métier ou fuseau invalide", invalid);
        }
    }

    private static void requireLegalReference(Connection connection, UUID versionId, LocalDate knownOn)
            throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT 1 FROM reg.legal_reference lr JOIN reg.legal_text lt ON lt.id=lr.text_id
                WHERE lr.version_id=? AND lt.published_on <= ? LIMIT 1
                """)) {
            query.setObject(1, versionId);
            query.setObject(2, knownOn);
            try (ResultSet row = query.executeQuery()) {
                if (!row.next()) throw new IllegalStateException("Référence juridique publiée absente");
            }
        }
    }

    private static void requireSimulation(Connection connection, UUID requestId, String digest)
            throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT 1 FROM reg.simulation WHERE request_id=? AND tested_digest=? AND status='PASS' LIMIT 1
                """)) {
            query.setObject(1, requestId);
            query.setString(2, digest);
            try (ResultSet row = query.executeQuery()) {
                if (!row.next()) throw new IllegalStateException("Simulation valide absente");
            }
        }
    }

    private static void familyLock(Connection connection, String family) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT pg_advisory_xact_lock(hashtextextended(?, 0))")) {
            statement.setString(1, family);
            statement.execute();
        }
    }

    private static void requireNoConflict(Connection connection, Draft draft) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT 1 FROM reg.rule_version other JOIN reg.rule rr ON rr.id=other.rule_id
                JOIN reg.rule_scope ours ON ours.version_id=?
                JOIN reg.rule_scope theirs ON theirs.version_id=other.id
                WHERE rr.family=? AND other.id<>? AND other.priority=?
                  AND other.status IN ('ACTIVE','APPROVED_SCHEDULED')
                  AND other.effective_from < COALESCE(?::date, 'infinity'::date)
                  AND ?::date < COALESCE(other.effective_to, 'infinity'::date)
                  AND (ours.country_id IS NULL OR theirs.country_id IS NULL OR ours.country_id=theirs.country_id)
                  AND (ours.institution_id IS NULL OR theirs.institution_id IS NULL
                       OR ours.institution_id=theirs.institution_id)
                  AND (ours.institution_kind IS NULL OR theirs.institution_kind IS NULL
                       OR ours.institution_kind=theirs.institution_kind)
                  AND (ours.operation_kind IS NULL OR theirs.operation_kind IS NULL
                       OR ours.operation_kind=theirs.operation_kind)
                  AND (ours.currency_id IS NULL OR theirs.currency_id IS NULL OR ours.currency_id=theirs.currency_id)
                  AND (ours.category IS NULL OR theirs.category IS NULL OR ours.category=theirs.category)
                LIMIT 1
                """)) {
            query.setObject(1, draft.versionId);
            query.setString(2, draft.family);
            query.setObject(3, draft.versionId);
            query.setInt(4, draft.priority);
            query.setObject(5, draft.effectiveTo);
            query.setObject(6, draft.effectiveFrom);
            try (ResultSet row = query.executeQuery()) {
                if (row.next()) throw new IllegalStateException("Conflit de versions applicables");
            }
        }
    }

    private void evidence(Connection connection, IdentitySnapshot actor, String identity,
            String eventType, Draft draft, String digest, String reason, UUID correlationId,
            List<Change> changes) throws SQLException {
        List<Recipient> planned = List.copyOf(recipients.forEvent(connection, draft.versionId, eventType));
        if (planned.isEmpty() || planned.size() > 64) {
            throw new IllegalStateException("Destinataires réglementaires absents ou excessifs");
        }
        Set<String> unique = new HashSet<>();
        for (Recipient recipient : planned) {
            if (recipient == null || !unique.add(recipient.institutionId + ":" + recipient.address)) {
                throw new IllegalStateException("Destinataires réglementaires dupliqués");
            }
        }
        appendAudit(connection, actor, identity, eventType, draft, digest, reason,
                correlationId, changes);
        for (Recipient recipient : planned) {
            String eventKey = "reg:" + draft.requestId + ":" + eventType + ":"
                    + recipient.institutionId + ":" + addressHash(recipient.address);
            outbox.enqueue(connection, new MailEvent(recipient.institutionId, eventKey, eventType,
                    "REG_RULE_VERSION", draft.versionId, correlationId, recipient.address,
                    "regulatory@example.test", "SIGEC POC - " + eventType,
                    "Version " + draft.versionId + " : " + eventType + ". Données fictives."));
        }
    }

    private static String addressHash(String address) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(address.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static void appendAudit(Connection connection, IdentitySnapshot actor, String identity,
            String action, Draft draft, String digest, String reason, UUID correlationId,
            List<Change> changes) throws SQLException {
        UUID auditId;
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO audit.event(actor_id,actor_identity,actor_kind,role_snapshot,
                  institution_id,action,object_type,object_id,object_version,result,channel,reason,
                  correlation_id,ticket)
                VALUES (?,?,? ,?::jsonb,?,?,?,?,?,'SUCCESS',?,?,?,'SIG-021') RETURNING id
                """)) {
            statement.setObject(1, actor == null ? null : actor.accountId());
            statement.setString(2, identity);
            statement.setString(3, actor == null ? "SERVICE" : "HUMAN");
            statement.setString(4, actor == null ? "{}" : "{\"scopeId\":\""
                    + actor.scopeId() + "\",\"permission\":\""
                    + ("REG_SUBMITTED".equals(action) ? "SUBMIT" : "APPROVE") + " reg.change_request\"}");
            statement.setObject(5, actor == null ? null : actor.institutionId());
            statement.setString(6, action);
            statement.setString(7, "REG_RULE_VERSION");
            statement.setObject(8, draft.versionId);
            statement.setString(9, digest);
            statement.setString(10, actor == null ? "SCHEDULER" : "INTERNAL");
            statement.setString(11, reason);
            statement.setObject(12, correlationId);
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) throw new SQLException("Audit réglementaire absent");
                auditId = row.getObject(1, UUID.class);
            }
        }
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO audit.detail(event_id,field_name,before_value,after_value,value_type,version_ref)
                VALUES (?, ?, to_jsonb(?::text), to_jsonb(?::text), 'TEXT', ?)
                """)) {
            for (Change change : changes) {
                detail(statement, auditId, change.field, change.before, change.after, digest);
            }
        }
    }

    private static void detail(PreparedStatement statement, UUID auditId, String field,
            String before, String after, String digest) throws SQLException {
        statement.setObject(1, auditId);
        statement.setString(2, field);
        statement.setString(3, before);
        statement.setString(4, after);
        statement.setString(5, digest);
        if (statement.executeUpdate() != 1) throw new SQLException("Détail d'audit absent");
    }

    private static int update(Connection connection, String sql, Object... arguments) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < arguments.length; i++) {
                statement.setObject(i + 1, arguments[i]);
            }
            int changed = statement.executeUpdate();
            if (changed != 1) throw new SQLException("Transition concurrente ou absente");
            return changed;
        }
    }

    private static void requireReason(String reason) {
        if (reason == null || reason.isBlank() || reason.length() > 1000) {
            throw new IllegalArgumentException("Motif réglementaire requis");
        }
    }

    private <T> T transaction(Work<T> work) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                T result = work.apply(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    @FunctionalInterface
    public interface RuleValidation {
        void validate(String ruleCode, String dsl);
    }

    @FunctionalInterface
    public interface RecipientPlan {
        List<Recipient> forEvent(Connection connection, UUID versionId, String eventType) throws SQLException;
    }

    public record Recipient(UUID institutionId, String address) {
        public Recipient {
            Objects.requireNonNull(institutionId);
            Objects.requireNonNull(address);
        }
    }

    @FunctionalInterface
    private interface Work<T> {
        T apply(Connection connection) throws SQLException;
    }

    private record Activation(String status, Instant scheduledAt) { }

    private record Draft(UUID requestId, UUID versionId, UUID makerId, String requestStatus,
            String versionStatus, String submittedDigest, String requestReason,
            LocalDate requestEffectiveOn, String versionDigest,
            LocalDate effectiveFrom, LocalDate effectiveTo, int priority, String effectiveZone,
            String referenceDateKind, String dsl, String ruleCode, String family) { }

    private record Change(String field, String before, String after) { }
}
