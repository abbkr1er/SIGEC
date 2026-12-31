package com.sigec.access;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.security.access.AccessDeniedException;

public final class JdbcIdentityPermissions implements IdentityPermissions {
    private static final String ACTIVE_GRANTS = """
            SELECT p.id AS person_id, a.id AS account_id, s.id AS scope_id, s.kind AS scope_kind,
              s.institution_id, c.id AS country_id, c.code AS country_code,
              CASE WHEN s.kind = 'COUNTRY' THEN c.name ELSE i.name END AS institution_name,
              CASE WHEN s.kind = 'COUNTRY' THEN 'national' ELSE lower(i.kind) END AS profile,
              perm.action, perm.resource
            FROM access.account a
            JOIN access.person p ON p.id = a.person_id
            JOIN access.grant_record g ON g.account_id = a.id
            JOIN access.role r ON r.id = g.role_id
            JOIN access.scope s ON s.id = g.scope_id
            JOIN access.role_permission rp ON rp.role_id = r.id
            JOIN access.permission perm ON perm.id = rp.permission_id
            LEFT JOIN org.institution i ON i.id = s.institution_id
            LEFT JOIN ref.country c ON c.id = COALESCE(s.country_id, i.country_id)
            WHERE a.issuer = ? AND a.subject = ? AND a.kind = 'HUMAN'
              AND a.status = 'ACTIVE' AND p.status = 'ACTIVE'
              AND g.status = 'ACTIVE' AND r.status = 'ACTIVE'
              AND g.valid_from <= CURRENT_TIMESTAMP
              AND (g.valid_to IS NULL OR g.valid_to > CURRENT_TIMESTAMP)
              AND rp.valid_from <= CURRENT_TIMESTAMP
              AND (rp.valid_to IS NULL OR rp.valid_to > CURRENT_TIMESTAMP)
              AND c.active = true
              AND ((s.kind = 'INSTITUTION' AND s.institution_id IS NOT NULL
                      AND i.status = 'ACTIVE'
                      AND (s.country_id IS NULL OR s.country_id = i.country_id)
                      AND i.kind IN ('BANK','NATIONAL','REGIONAL','ADMINISTRATION'))
                OR (s.kind = 'COUNTRY' AND s.country_id IS NOT NULL
                      AND s.institution_id IS NULL))
            """;

    private final DataSource dataSource;

    public JdbcIdentityPermissions(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public IdentitySnapshot resolve(String issuer, String subject) {
        if (issuer == null || subject == null || issuer.isBlank() || subject.isBlank()) {
            throw new AccessDeniedException("Identity unavailable");
        }
        try (Connection connection = dataSource.getConnection();
                PreparedStatement query = connection.prepareStatement(ACTIVE_GRANTS)) {
            query.setString(1, issuer);
            query.setString(2, subject);
            try (ResultSet rows = query.executeQuery()) {
                IdentitySnapshot first = null;
                Set<IdentitySnapshot.Permission> permissions = new HashSet<>();
                while (rows.next()) {
                    IdentitySnapshot current = new IdentitySnapshot(
                            rows.getObject("person_id", UUID.class),
                            rows.getObject("account_id", UUID.class),
                            rows.getObject("scope_id", UUID.class),
                            rows.getString("scope_kind"),
                            rows.getObject("institution_id", UUID.class),
                            rows.getObject("country_id", UUID.class),
                            rows.getString("institution_name"),
                            rows.getString("country_code").trim(),
                            rows.getString("profile"), Set.of());
                    if (first != null && !first.scopeId().equals(current.scopeId())) {
                        throw new AccessDeniedException("Multiple active scopes require explicit selection");
                    }
                    first = current;
                    permissions.add(new IdentitySnapshot.Permission(
                            rows.getString("action"), rows.getString("resource")));
                }
                if (first == null) throw new AccessDeniedException("No active grant");
                return new IdentitySnapshot(first.personId(), first.accountId(), first.scopeId(),
                        first.scopeKind(), first.institutionId(), first.countryId(),
                        first.institution(), first.country(), first.profile(), Set.copyOf(permissions));
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Identity store unavailable", exception);
        }
    }

    @Override
    public boolean permitsInstitution(IdentitySnapshot identity, String action, String resource,
            UUID institutionId) {
        if (identity == null || institutionId == null || !identity.hasPermission(action, resource)) {
            return false;
        }
        if ("INSTITUTION".equals(identity.scopeKind())) {
            return institutionId.equals(identity.institutionId());
        }
        if (!"COUNTRY".equals(identity.scopeKind())) return false;
        try (Connection connection = dataSource.getConnection();
                PreparedStatement query = connection.prepareStatement(
                        "SELECT country_id FROM org.institution WHERE id = ? AND status = 'ACTIVE'")) {
            query.setObject(1, institutionId);
            try (ResultSet row = query.executeQuery()) {
                return row.next() && identity.countryId().equals(row.getObject(1, UUID.class));
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Institution scope unavailable", exception);
        }
    }

    @Override
    public void requireRegulatoryApprover(IdentitySnapshot identity, UUID requestId) {
        if (identity == null || identity.personId() == null || requestId == null
                || !identity.hasPermission("APPROVE", "reg.change_request")) {
            throw new AccessDeniedException("Regulatory approval denied");
        }
        try (Connection connection = dataSource.getConnection();
                PreparedStatement query = connection.prepareStatement(
                        "SELECT maker_id FROM reg.change_request WHERE id = ? AND status = 'SUBMITTED'")) {
            query.setObject(1, requestId);
            try (ResultSet row = query.executeQuery()) {
                if (!row.next() || identity.personId().equals(row.getObject(1, UUID.class))) {
                    throw new AccessDeniedException("Regulatory approval denied");
                }
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Regulatory request unavailable", exception);
        }
    }
}
