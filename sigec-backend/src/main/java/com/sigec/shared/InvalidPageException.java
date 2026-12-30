package com.sigec.shared;

public class InvalidPageException extends IllegalArgumentException {
    public InvalidPageException() {
        super("Page query outside API contract");
    }
}
