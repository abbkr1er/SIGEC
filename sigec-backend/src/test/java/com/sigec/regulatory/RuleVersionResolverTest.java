package com.sigec.regulatory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.sigec.regulatory.RuleResolutionException.Reason;
import com.sigec.regulatory.RuleVersionResolver.Candidate;
import com.sigec.regulatory.RuleVersionResolver.Context;
import com.sigec.regulatory.RuleVersionResolver.ReferenceDateKind;
import com.sigec.regulatory.RuleVersionResolver.Scope;

class RuleVersionResolverTest {
    private static final UUID COUNTRY = UUID.randomUUID();
    private static final UUID BANK = UUID.randomUUID();
    private static final UUID EUR = UUID.randomUUID();
    private static final String DIGEST = "a".repeat(64);
    private static final Instant KNOWN = Instant.parse("2027-01-15T12:00:00Z");

    @Test
    void choosesExplicitPriorityAndKeepsProvenance() {
        Candidate global = candidate(1, 3, ReferenceDateKind.CONTRACT, globalScope());
        Candidate bank = candidate(2, 7, ReferenceDateKind.CONTRACT,
                new Scope(UUID.randomUUID(), COUNTRY, BANK, null, "TRANSFER", EUR, null));
        var selected = new RuleVersionResolver().resolveRequired(context(KNOWN), List.of(global, bank));
        assertThat(selected.versionId()).isEqualTo(bank.id());
        assertThat(selected.referenceDate()).isEqualTo(LocalDate.parse("2027-01-10"));
        assertThat(selected.knownAt()).isEqualTo(KNOWN);
        assertThat(selected.digest()).isEqualTo(DIGEST);
        assertThat(selected.matchedScopeIds()).containsExactly(bank.scopes().getFirst().id());
    }

    @Test
    void doesNotInferPriorityFromGeographicSpecificity() {
        Candidate global = candidate(1, 9, ReferenceDateKind.CONTRACT, globalScope());
        Candidate bank = candidate(2, 3, ReferenceDateKind.CONTRACT,
                new Scope(UUID.randomUUID(), COUNTRY, BANK, null, null, null, null));
        assertThat(new RuleVersionResolver().resolveRequired(context(KNOWN), List.of(global, bank)).versionId())
                .isEqualTo(global.id());
    }

    @Test
    void blocksTieEvenAcrossDifferentRulesOrOverlappingVersions() {
        Candidate first = candidate(1, 5, ReferenceDateKind.CONTRACT, globalScope());
        Candidate second = candidate(2, 5, ReferenceDateKind.CONTRACT, globalScope());
        fails(Reason.CONFLICT, context(KNOWN), List.of(first, second));
        fails(Reason.INVALID_CATALOG, context(KNOWN), List.of(first, first));
    }

    @Test
    void usesApprovedDateBasisAndExclusiveEnd() {
        Candidate contract = candidate(1, 2, ReferenceDateKind.CONTRACT, globalScope());
        Candidate receipt = candidate(2, 4, ReferenceDateKind.RECEIPT, globalScope());
        Context context = new Context("LIMIT", COUNTRY, BANK, "BANK", "TRANSFER", EUR, null,
                Map.of(ReferenceDateKind.CONTRACT, LocalDate.parse("2027-02-01"),
                        ReferenceDateKind.RECEIPT, LocalDate.parse("2027-01-10")), KNOWN);
        assertThat(new RuleVersionResolver().resolveRequired(context, List.of(contract, receipt)).versionId())
                .isEqualTo(receipt.id());
        fails(Reason.ABSENT, context, List.of(contract));
        Context onStart = new Context("LIMIT", COUNTRY, BANK, "BANK", "TRANSFER", EUR, null,
                Map.of(ReferenceDateKind.CONTRACT, LocalDate.parse("2027-01-01")), KNOWN);
        assertThat(new RuleVersionResolver().resolveRequired(onStart, List.of(contract)).versionId())
                .isEqualTo(contract.id());
    }

    @Test
    void blocksMissingFutureOrUnpublishedRule() {
        Candidate base = candidate(1, 5, ReferenceDateKind.CONTRACT, globalScope());
        Context missingDate = new Context("LIMIT", COUNTRY, BANK, "BANK", "TRANSFER", EUR, null,
                Map.of(), KNOWN);
        fails(Reason.MISSING_REFERENCE_DATE, missingDate, List.of(base));
        Candidate future = new Candidate(base.id(), base.ruleId(), base.family(), base.status(),
                LocalDate.parse("2027-02-01"), null, base.priority(), base.referenceDateKind(),
                base.approvedAt(), base.activatedAt(), base.digest(), base.scopes());
        fails(Reason.ABSENT, context(KNOWN), List.of(future));
        fails(Reason.ABSENT, context(Instant.parse("2026-12-29T00:00:00Z")), List.of(base));
        Candidate noApproval = new Candidate(base.id(), base.ruleId(), base.family(), base.status(),
                base.effectiveFrom(), base.effectiveTo(), base.priority(), base.referenceDateKind(),
                null, base.activatedAt(), base.digest(), base.scopes());
        fails(Reason.ABSENT, context(KNOWN), List.of(noApproval));
    }

    @Test
    void requiresExplicitMatchingScopeAndValidMetadata() {
        Candidate foreign = candidate(1, 5, ReferenceDateKind.CONTRACT,
                new Scope(UUID.randomUUID(), COUNTRY, UUID.randomUUID(), null, null, null, null));
        fails(Reason.ABSENT, context(KNOWN), List.of(foreign));
        Candidate noScope = candidate(2, 5, ReferenceDateKind.CONTRACT, globalScope());
        noScope = new Candidate(noScope.id(), noScope.ruleId(), noScope.family(), noScope.status(),
                noScope.effectiveFrom(), noScope.effectiveTo(), noScope.priority(), noScope.referenceDateKind(),
                noScope.approvedAt(), noScope.activatedAt(), noScope.digest(), List.of());
        fails(Reason.ABSENT, context(KNOWN), List.of(noScope));
        Candidate legacy = new Candidate(noScope.id(), noScope.ruleId(), noScope.family(), noScope.status(),
                noScope.effectiveFrom(), noScope.effectiveTo(), noScope.priority(), null,
                noScope.approvedAt(), noScope.activatedAt(), noScope.digest(), List.of(globalScope()));
        fails(Reason.INVALID_CATALOG, context(KNOWN), List.of(legacy));
    }

    private static Candidate candidate(int version, int priority, ReferenceDateKind kind, Scope scope) {
        return new Candidate(new UUID(0, version), UUID.randomUUID(), "LIMIT", "ACTIVE",
                LocalDate.parse("2027-01-01"), LocalDate.parse("2027-02-01"), priority, kind,
                Instant.parse("2026-12-28T00:00:00Z"), Instant.parse("2026-12-30T00:00:00Z"),
                DIGEST, List.of(scope));
    }

    private static Scope globalScope() {
        return new Scope(UUID.randomUUID(), null, null, null, null, null, null);
    }

    private static Context context(Instant known) {
        return new Context("LIMIT", COUNTRY, BANK, "BANK", "TRANSFER", EUR, null,
                Map.of(ReferenceDateKind.CONTRACT, LocalDate.parse("2027-01-10")), known);
    }

    private static void fails(Reason expected, Context context, List<Candidate> candidates) {
        assertThatThrownBy(() -> new RuleVersionResolver().resolveRequired(context, candidates))
                .isInstanceOfSatisfying(RuleResolutionException.class,
                        failure -> assertThat(failure.reason()).isEqualTo(expected));
    }
}
