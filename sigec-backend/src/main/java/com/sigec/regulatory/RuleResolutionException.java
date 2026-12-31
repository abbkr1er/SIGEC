package com.sigec.regulatory;

public final class RuleResolutionException extends RuntimeException {
    public enum Reason { ABSENT, CONFLICT, MISSING_REFERENCE_DATE, INVALID_CATALOG }

    private final Reason reason;

    public RuleResolutionException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
