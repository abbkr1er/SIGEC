package com.sigec.regulatory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/** Reads the canonical content fingerprint maintained by V010. */
public final class RegulatoryFingerprint {
    public String compute(Connection connection, UUID versionId) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("SELECT reg.version_fingerprint(?)")) {
            query.setObject(1, versionId);
            try (ResultSet rows = query.executeQuery()) {
                if (!rows.next() || rows.getString(1) == null) {
                    throw new IllegalArgumentException("Version réglementaire absente");
                }
                return rows.getString(1);
            }
        }
    }
}
