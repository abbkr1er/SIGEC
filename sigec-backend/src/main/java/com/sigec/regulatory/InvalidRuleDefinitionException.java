package com.sigec.regulatory;

public final class InvalidRuleDefinitionException extends RuntimeException {

    public InvalidRuleDefinitionException(String message) {
        super(message);
    }

    public InvalidRuleDefinitionException(String message, Throwable cause) {
        super(message, cause);
    }
}
