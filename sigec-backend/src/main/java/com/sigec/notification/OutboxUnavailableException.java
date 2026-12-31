package com.sigec.notification;

import java.sql.SQLException;

public final class OutboxUnavailableException extends RuntimeException {
    public OutboxUnavailableException(SQLException cause) {
        super("Mandatory outbox could not be stored", cause);
    }
}
