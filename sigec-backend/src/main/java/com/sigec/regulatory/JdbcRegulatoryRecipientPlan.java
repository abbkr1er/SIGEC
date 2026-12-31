package com.sigec.regulatory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.sigec.regulatory.RegulatoryChangeService.Recipient;
import com.sigec.regulatory.RegulatoryChangeService.RecipientPlan;

/** Resolves controlled test recipients from active notification policies and IAM grants. */
public final class JdbcRegulatoryRecipientPlan implements RecipientPlan {
    private static final String QUERY = """
            SELECT DISTINCT i.id AS institution_id, addr.address
            FROM reg.rule_scope rs
            JOIN org.institution i ON i.status='ACTIVE'
              AND (rs.institution_id IS NULL OR rs.institution_id=i.id)
              AND (rs.country_id IS NULL OR rs.country_id=i.country_id)
              AND (rs.institution_kind IS NULL OR rs.institution_kind=i.kind)
            JOIN notify.policy p ON p.event_type=? AND p.channel='SMTP' AND p.status='ACTIVE'
            JOIN notify.policy_recipient pr ON pr.policy_id=p.id AND pr.role_id IS NOT NULL
              AND pr.recipient_type='TO'
            JOIN access.role role ON role.id=pr.role_id AND role.status='ACTIVE'
            JOIN access.grant_record g ON g.role_id=role.id AND g.status='ACTIVE'
              AND g.valid_from<=CURRENT_TIMESTAMP
              AND (g.valid_to IS NULL OR g.valid_to>CURRENT_TIMESTAMP)
            JOIN access.scope s ON s.id=g.scope_id
              AND ((s.kind='INSTITUTION' AND s.institution_id=i.id
                      AND (s.country_id IS NULL OR s.country_id=i.country_id))
                OR (s.kind='COUNTRY' AND s.country_id=i.country_id AND s.institution_id IS NULL))
            JOIN access.account a ON a.id=g.account_id AND a.kind='HUMAN' AND a.status='ACTIVE'
            JOIN access.person person ON person.id=a.person_id AND person.status='ACTIVE'
            JOIN notify.regulatory_address addr ON addr.account_id=a.id AND addr.status='ACTIVE'
            WHERE rs.version_id=?
              AND (p.scope_id IS NULL OR p.scope_id=s.id)
              AND (pr.scope_id IS NULL OR pr.scope_id=s.id)
            ORDER BY i.id, addr.address
            LIMIT 65
            """;

    @Override
    public List<Recipient> forEvent(Connection connection, UUID versionId, String eventType) throws SQLException {
        List<Recipient> recipients = new ArrayList<>();
        try (PreparedStatement query = connection.prepareStatement(QUERY)) {
            query.setString(1, eventType);
            query.setObject(2, versionId);
            try (ResultSet rows = query.executeQuery()) {
                while (rows.next()) {
                    recipients.add(new Recipient(rows.getObject("institution_id", UUID.class),
                            rows.getString("address")));
                }
            }
        }
        return List.copyOf(recipients);
    }
}
