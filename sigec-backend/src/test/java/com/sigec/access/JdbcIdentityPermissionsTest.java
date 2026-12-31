package com.sigec.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.security.access.AccessDeniedException;
import org.testcontainers.postgresql.PostgreSQLContainer;

class JdbcIdentityPermissionsTest {
    private static final String ISSUER = "http://127.0.0.1:8080/realms/sigec-poc";

    @Test
    void personGrantsAndInstitutionScopeAreReadFromActiveDatabaseRows() throws SQLException {
        try (PostgreSQLContainer database = new PostgreSQLContainer("postgres:18.7")
                .withDatabaseName("sigec_identity")
                .withUsername("sigec_migrator")
                .withPassword(UUID.randomUUID().toString())) {
            database.start();
            Flyway previous = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("005").load();
            assertEquals(5, previous.migrate().migrationsExecuted);
            Flyway current = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("006").load();
            assertEquals(1, current.migrate().migrationsExecuted);
            current.validate();

            PGSimpleDataSource source = new PGSimpleDataSource();
            source.setURL(database.getJdbcUrl());
            source.setUser(database.getUsername());
            source.setPassword(database.getPassword());
            JdbcIdentityPermissions authorizer = new JdbcIdentityPermissions(source);

            try (Connection connection = source.getConnection(); Statement sql = connection.createStatement()) {
                String countryA = value(sql, "INSERT INTO ref.country(code,name,active) "
                        + "VALUES ('ZZ','Synthetic country A',true) RETURNING id");
                String countryB = value(sql, "INSERT INTO ref.country(code,name,active) "
                        + "VALUES ('ZY','Synthetic country B',true) RETURNING id");
                String bankA = institution(sql, "BANK_A", countryA);
                String bankB = institution(sql, "BANK_B", countryA);
                String bankC = institution(sql, "BANK_C", countryB);
                String person = value(sql, "INSERT INTO access.person(display_name,status) "
                        + "VALUES ('Synthetic person','ACTIVE') RETURNING id");
                String otherPerson = value(sql, "INSERT INTO access.person(display_name,status) "
                        + "VALUES ('Synthetic national','ACTIVE') RETURNING id");
                String accountA = account(sql, person, "sub-a");
                String accountA2 = account(sql, person, "sub-a-2");
                String national = account(sql, otherPerson, "sub-national");
                String bankRole = value(sql, "INSERT INTO access.role(code,label,status) "
                        + "VALUES ('BANK_MAKER','Bank maker','ACTIVE') RETURNING id");
                String nationalRole = value(sql, "INSERT INTO access.role(code,label,status) "
                        + "VALUES ('NATIONAL_REVIEWER','National reviewer','ACTIVE') RETURNING id");
                String openDossiers = permission(sql, "UI_DOSSIERS", "OPEN", "ui.section.dossiers");
                String openOverview = permission(sql, "UI_OVERVIEW", "OPEN", "ui.section.overview");
                String readDossiers = permission(sql, "READ_DOSSIERS", "READ", "dom.domiciliation");
                String exportDossiers = permission(sql, "EXPORT_DOSSIERS", "EXPORT", "dom.domiciliation");
                String updateDossiers = permission(sql, "UPDATE_DOSSIERS", "UPDATE", "dom.domiciliation");
                rolePermission(sql, bankRole, openDossiers);
                rolePermission(sql, bankRole, readDossiers);
                rolePermission(sql, bankRole, exportDossiers);
                rolePermission(sql, bankRole, updateDossiers);
                rolePermission(sql, nationalRole, openOverview);
                rolePermission(sql, nationalRole, readDossiers);
                String bankScope = value(sql, "INSERT INTO access.scope(kind,institution_id) "
                        + "VALUES ('INSTITUTION','" + bankA + "') RETURNING id");
                String countryScope = value(sql, "INSERT INTO access.scope(kind,country_id) "
                        + "VALUES ('COUNTRY','" + countryA + "') RETURNING id");
                grant(sql, accountA, bankRole, bankScope);
                grant(sql, accountA2, bankRole, bankScope);
                grant(sql, national, nationalRole, countryScope);

                IdentitySnapshot first = authorizer.resolve(ISSUER, "sub-a");
                IdentitySnapshot second = authorizer.resolve(ISSUER, "sub-a-2");
                assertEquals(first.personId(), second.personId());
                assertFalse(first.accountId().equals(second.accountId()));
                assertEquals("bank", first.profile());
                assertEquals("ZZ", first.country());
                assertTrue(first.hasPermission("OPEN", "ui.section.dossiers"));
                assertFalse(first.hasPermission("OPEN", "ui.section.audit"));
                assertTrue(authorizer.permitsInstitution(first, "READ", "dom.domiciliation", UUID.fromString(bankA)));
                assertFalse(authorizer.permitsInstitution(first, "READ", "dom.domiciliation", UUID.fromString(bankB)));
                assertFalse(authorizer.permitsInstitution(first, "READ", "dom.domiciliation", UUID.fromString(bankC)));
                assertTrue(authorizer.permitsInstitution(first, "EXPORT", "dom.domiciliation", UUID.fromString(bankA)));
                assertFalse(authorizer.permitsInstitution(first, "EXPORT", "dom.domiciliation", UUID.fromString(bankB)));
                assertTrue(authorizer.permitsInstitution(first, "UPDATE", "dom.domiciliation", UUID.fromString(bankA)));
                assertFalse(authorizer.permitsInstitution(first, "UPDATE", "dom.domiciliation", UUID.fromString(bankB)));
                assertFalse(authorizer.permitsInstitution(first, "DELETE", "dom.domiciliation", UUID.fromString(bankA)));

                IdentitySnapshot nation = authorizer.resolve(ISSUER, "sub-national");
                assertEquals("national", nation.profile());
                assertTrue(authorizer.permitsInstitution(nation, "READ", "dom.domiciliation", UUID.fromString(bankA)));
                assertTrue(authorizer.permitsInstitution(nation, "READ", "dom.domiciliation", UUID.fromString(bankB)));
                assertFalse(authorizer.permitsInstitution(nation, "READ", "dom.domiciliation", UUID.fromString(bankC)));

                assertThrows(AccessDeniedException.class, () -> authorizer.resolve(ISSUER, "sub-missing"));
                assertThrows(AccessDeniedException.class, () -> authorizer.resolve(ISSUER, "sub-a' OR 1=1 --"));
                String bankBScope = value(sql, "INSERT INTO access.scope(kind,institution_id) "
                        + "VALUES ('INSTITUTION','" + bankB + "') RETURNING id");
                String extraGrant = value(sql, "INSERT INTO access.grant_record(account_id,role_id,scope_id,"
                        + "valid_from,status,reason) VALUES ('" + accountA + "','" + bankRole + "','" + bankBScope
                        + "',CURRENT_TIMESTAMP - INTERVAL '1 day','ACTIVE','Synthetic fixture') RETURNING id");
                assertThrows(AccessDeniedException.class, () -> authorizer.resolve(ISSUER, "sub-a"));
                sql.execute("UPDATE access.grant_record SET status='REVOKED' WHERE id='" + extraGrant + "'");
                assertTrue(authorizer.resolve(ISSUER, "sub-a").hasPermission("OPEN", "ui.section.dossiers"));
                sql.execute("UPDATE access.account SET status='DISABLED' WHERE id='" + accountA + "'");
                assertThrows(AccessDeniedException.class, () -> authorizer.resolve(ISSUER, "sub-a"));
                assertTrue(authorizer.resolve(ISSUER, "sub-a-2").personId().equals(first.personId()));
                sql.execute("UPDATE access.person SET status='DISABLED' WHERE id='" + person + "'");
                assertThrows(AccessDeniedException.class, () -> authorizer.resolve(ISSUER, "sub-a-2"));
                sql.execute("UPDATE access.grant_record SET status='REVOKED' WHERE account_id='" + national + "'");
                assertThrows(AccessDeniedException.class, () -> authorizer.resolve(ISSUER, "sub-national"));
                sql.execute("UPDATE access.grant_record SET status='ACTIVE' WHERE account_id='" + national + "'");
                sql.execute("UPDATE access.role SET status='DISABLED' WHERE id='" + nationalRole + "'");
                assertThrows(AccessDeniedException.class, () -> authorizer.resolve(ISSUER, "sub-national"));
                sql.execute("UPDATE access.role SET status='ACTIVE' WHERE id='" + nationalRole + "'");
                sql.execute("UPDATE access.role_permission SET valid_to=CURRENT_TIMESTAMP - INTERVAL '1 second' "
                        + "WHERE role_id='" + nationalRole + "'");
                assertThrows(AccessDeniedException.class, () -> authorizer.resolve(ISSUER, "sub-national"));

                sql.execute("SET ROLE sigec_identity_reader");
                assertEquals("3", value(sql, "SELECT count(*) FROM access.account"));
                assertEquals("42501", assertThrows(SQLException.class,
                        () -> sql.execute("UPDATE access.account SET status='ACTIVE'")).getSQLState());
                sql.execute("RESET ROLE");
                sql.execute("SET ROLE sigec_runtime");
                assertEquals("42501", assertThrows(SQLException.class,
                        () -> sql.execute("SELECT count(*) FROM access.account")).getSQLState());
            }
        }
    }

    private static String value(Statement sql, String query) throws SQLException {
        try (ResultSet result = sql.executeQuery(query)) {
            result.next();
            return result.getString(1);
        }
    }

    private static String institution(Statement sql, String code, String country) throws SQLException {
        return value(sql, "INSERT INTO org.institution(code,name,kind,status,country_id) "
                + "VALUES ('" + code + "','Synthetic " + code + "','BANK','ACTIVE','" + country + "') RETURNING id");
    }

    private static String account(Statement sql, String person, String subject) throws SQLException {
        return value(sql, "INSERT INTO access.account(person_id,issuer,subject,kind,status) "
                + "VALUES ('" + person + "','" + ISSUER + "','" + subject + "','HUMAN','ACTIVE') RETURNING id");
    }

    private static String permission(Statement sql, String code, String action, String resource) throws SQLException {
        return value(sql, "INSERT INTO access.permission(code,action,resource) "
                + "VALUES ('" + code + "','" + action + "','" + resource + "') RETURNING id");
    }

    private static void rolePermission(Statement sql, String role, String permission) throws SQLException {
        sql.execute("INSERT INTO access.role_permission(role_id,permission_id,valid_from) "
                + "VALUES ('" + role + "','" + permission + "',CURRENT_TIMESTAMP - INTERVAL '1 day')");
    }

    private static void grant(Statement sql, String account, String role, String scope) throws SQLException {
        sql.execute("INSERT INTO access.grant_record(account_id,role_id,scope_id,valid_from,status,reason) "
                + "VALUES ('" + account + "','" + role + "','" + scope + "',"
                + "CURRENT_TIMESTAMP - INTERVAL '1 day','ACTIVE','Synthetic fixture')");
    }
}
