package com.sigec.regulatory;

import static com.sigec.regulatory.RuleResolutionException.Reason.ABSENT;
import static com.sigec.regulatory.RuleResolutionException.Reason.CONFLICT;
import static com.sigec.regulatory.RuleResolutionException.Reason.INVALID_CATALOG;
import static com.sigec.regulatory.RuleResolutionException.Reason.MISSING_REFERENCE_DATE;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Selects a required, approved rule version from a trusted catalog snapshot. */
public final class RuleVersionResolver {
    private static final int MAX_CANDIDATES = 256;

    public Resolution resolveRequired(Context context, List<Candidate> catalog) {
        Objects.requireNonNull(context);
        Objects.requireNonNull(catalog);
        if (catalog.size() > MAX_CANDIDATES) {
            throw failure(INVALID_CATALOG, "Catalogue trop volumineux");
        }
        Set<UUID> ids = new HashSet<>();
        List<Resolution> applicable = new ArrayList<>();
        for (Candidate candidate : catalog) {
            if (candidate == null || !ids.add(candidate.id()) || !candidate.family().equals(context.family())) {
                throw failure(INVALID_CATALOG, "Catalogue incohérent");
            }
            if (!Set.of("ACTIVE", "EXPIRED").contains(candidate.status())) {
                continue;
            }
            if (candidate.approvedAt() == null || candidate.activatedAt() == null
                    || candidate.approvedAt().isAfter(candidate.activatedAt())
                    || candidate.approvedAt().isAfter(context.knownAt())
                    || candidate.activatedAt().isAfter(context.knownAt())) {
                continue;
            }
            if (candidate.referenceDateKind() == null || candidate.effectiveFrom() == null
                    || candidate.effectiveTo() != null && !candidate.effectiveTo().isAfter(candidate.effectiveFrom())
                    || candidate.digest() == null || !candidate.digest().matches("[0-9a-fA-F]{64}")) {
                throw failure(INVALID_CATALOG, "Métadonnées de version invalides");
            }
            List<UUID> matchedScopeIds = candidate.scopes().stream()
                    .filter(scope -> scope.matches(context))
                    .map(Scope::id)
                    .toList();
            if (matchedScopeIds.isEmpty()) {
                continue;
            }
            LocalDate referenceDate = context.dates().get(candidate.referenceDateKind());
            if (referenceDate == null) {
                throw failure(MISSING_REFERENCE_DATE, "Date métier requise absente");
            }
            if (referenceDate.isBefore(candidate.effectiveFrom())
                    || candidate.effectiveTo() != null && !referenceDate.isBefore(candidate.effectiveTo())) {
                continue;
            }
            applicable.add(new Resolution(candidate.id(), candidate.ruleId(), candidate.digest(),
                    candidate.priority(), candidate.referenceDateKind(), referenceDate,
                    context.knownAt(), List.copyOf(matchedScopeIds)));
        }
        if (applicable.isEmpty()) {
            throw failure(ABSENT, "Aucune règle applicable");
        }
        int topPriority = applicable.stream().mapToInt(Resolution::priority).max().orElseThrow();
        List<Resolution> winners = applicable.stream().filter(value -> value.priority() == topPriority)
                .sorted(Comparator.comparing(Resolution::versionId)).toList();
        if (winners.size() != 1) {
            throw failure(CONFLICT, "Plusieurs versions de même priorité");
        }
        return winners.getFirst();
    }

    private static RuleResolutionException failure(RuleResolutionException.Reason reason, String message) {
        return new RuleResolutionException(reason, message);
    }

    public enum ReferenceDateKind { CONTRACT, RECEIPT, VALUE, DECISION }

    public record Context(String family, UUID countryId, UUID institutionId, String institutionKind,
            String operationKind, UUID currencyId, String category, Map<ReferenceDateKind, LocalDate> dates,
            Instant knownAt) {
        public Context {
            Objects.requireNonNull(family);
            Objects.requireNonNull(countryId);
            Objects.requireNonNull(institutionId);
            Objects.requireNonNull(operationKind);
            Objects.requireNonNull(currencyId);
            dates = Map.copyOf(dates);
            Objects.requireNonNull(knownAt);
            if (family.isBlank() || operationKind.isBlank()) {
                throw new IllegalArgumentException("Famille et opération requises");
            }
        }
    }

    public record Scope(UUID id, UUID countryId, UUID institutionId, String institutionKind,
            String operationKind, UUID currencyId, String category) {
        public Scope {
            Objects.requireNonNull(id);
        }

        boolean matches(Context context) {
            return (countryId == null || countryId.equals(context.countryId()))
                    && (institutionId == null || institutionId.equals(context.institutionId()))
                    && (institutionKind == null || institutionKind.equals(context.institutionKind()))
                    && (operationKind == null || operationKind.equals(context.operationKind()))
                    && (currencyId == null || currencyId.equals(context.currencyId()))
                    && (category == null || category.equals(context.category()));
        }
    }

    public record Candidate(UUID id, UUID ruleId, String family, String status,
            LocalDate effectiveFrom, LocalDate effectiveTo, int priority,
            ReferenceDateKind referenceDateKind, Instant approvedAt, Instant activatedAt,
            String digest, List<Scope> scopes) {
        public Candidate {
            Objects.requireNonNull(id);
            Objects.requireNonNull(ruleId);
            Objects.requireNonNull(family);
            Objects.requireNonNull(status);
            scopes = List.copyOf(scopes);
        }
    }

    public record Resolution(UUID versionId, UUID ruleId, String digest, int priority,
            ReferenceDateKind referenceDateKind, LocalDate referenceDate, Instant knownAt,
            List<UUID> matchedScopeIds) { }
}
