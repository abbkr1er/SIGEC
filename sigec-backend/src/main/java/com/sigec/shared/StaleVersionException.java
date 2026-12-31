package com.sigec.shared;

public class StaleVersionException extends RuntimeException {
    public StaleVersionException() {
        super("Aggregate version no longer matches");
    }
}
