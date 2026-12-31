package com.sigec.audit;

import java.sql.SQLException;

public final class AuditUnavailableException extends RuntimeException {
    public AuditUnavailableException(SQLException cause) {
        super("Mandatory audit could not be stored", cause);
    }
}
