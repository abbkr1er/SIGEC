package com.sigec.shared;

public class InvalidDecimalException extends IllegalArgumentException {
    public InvalidDecimalException() {
        super("Decimal value outside API contract");
    }
}
