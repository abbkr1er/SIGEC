package com.sigec.shared;

public class IdempotencyConflictException extends RuntimeException {
    public IdempotencyConflictException() {
        super("Idempotency key reused with different request");
    }
}
