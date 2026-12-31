package com.sigec.access;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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

class RegulatorySeparationOfDutiesTest {
    private static final String ISSUER = "http://127.0.0.1:8080/realms/sigec-poc";

    @Test
    void samePersonThroughSecondAccountAndTechnicalAdminCannotApprove() throws SQLException {
        try (PostgreSQLContainer database = new PostgreSQLContainer("postgres:18.7")
                .withDatabaseName("sigec_sod")
                .withUsername("sigec_migrator")
                .withPassword(UUID.randomUUID().toString())) {
            database.start();
            Flyway previous = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("006").load();
            assertEquals(6, previous.migrate().migrationsExecuted);
            Flyway current = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("007").load();
            assertEquals(1, current.migrate().migrationsExecuted);
            current.validate();

            PGSimpleDataSource source = new PGSimpleDataSource();
            source.setURL(database.getJdbcUrl());
            source.setUser(database.getUsername());
            source.setPassword(database.getPassword());
            JdbcIdentityPermissions authorizer = new JdbcIdentityPermissions(source);

            try (Connection connection = source.getConnection(); Statement sql = connection.createStatement()) {
                String country = value(sql, "INSERT INTO ref.country(code,name,active) "
                        + "VALUES ('ZZ','Synthetic country',true) RETURNING id");
                String institution = value(sql, "INSERT INTO org.institution(code,name,kind,status,country_id) "
                        + "VALUES ('SYNTHETIC_BANK','Synthetic bank','BANK','ACTIVE','" + country + "') RETURNING id");
                String scope = value(sql, "INSERT INTO access.scope(kind,institution_id) "
                        + "VALUES ('INSTITUTION','" + institution + "') RETURNING id");
                String maker = person(sql, "Synthetic maker");
                String checker = person(sql, "Synthetic checker");
                String admin = person(sql, "Synthetic admin");
                String makerAccount = account(sql, maker, "maker");
                String alternateAccount = account(sql, maker, "maker-alternate");
                String checkerAccount = account(sql, checker, "checker");
                String adminAccount = account(sql, admin, "admin");
                String checkerRole = value(sql, "INSERT INTO access.role(code,label,status) "
                        + "VALUES ('REGULATORY_CHECKER','Regulatory checker','ACTIVE') RETURNING id");
                String adminRole = value(sql, "INSERT INTO access.role(code,label,status) "
                        + "VALUES ('ADMIN','Technical administrator','ACTIVE') RETURNING id");
                String approve = value(sql, "INSERT INTO access.permission(code,action,resource) "
                        + "VALUES ('REG_APPROVE','APPROVE','reg.change_request') RETURNING id");
                String openAdmin = value(sql, "INSERT INTO access.permission(code,action,resource) "
                        + "VALUES ('ADMIN_UI','OPEN','ui.section.access') RETURNING id");
                rolePermission(sql, checkerRole, approve);
                rolePermission(sql, adminRole, openAdmin);
                grant(sql, makerAccount, checkerRole, scope);
                grant(sql, alternateAccount, checkerRole, scope);
                grant(sql, checkerAccount, checkerRole, scope);
                grant(sql, adminAccount, adminRole, scope);

                String rule = value(sql, "INSERT INTO reg.rule(code,family,description,result_type) "
                        + "VALUES ('SYNTHETIC_RULE','TEST','Synthetic rule','DECIMAL') RETURNING id");
                String version = value(sql, "INSERT INTO reg.rule_version(rule_id,version,status,effective_from,"
                        + "priority,digest,dsl,dsl_version) VALUES ('" + rule + "',1,'DRAFT',CURRENT_DATE,1,"
                        + "repeat('a',64),'{}'::jsonb,'test') RETURNING id");
                String request = value(sql, "INSERT INTO reg.change_request(version_id,action,status,reason,"
                        + "submitted_digest,effective_on,maker_id) VALUES ('" + version + "','UPDATE',"
                        + "'SUBMITTED','Synthetic change',repeat('a',64),CURRENT_DATE,'" + maker
                        + "') RETURNING id");
                UUID requestId = UUID.fromString(request);
                IdentitySnapshot first = authorizer.resolve(ISSUER, "maker");
                IdentitySnapshot alternate = authorizer.resolve(ISSUER, "maker-alternate");
                IdentitySnapshot third = authorizer.resolve(ISSUER, "checker");
                IdentitySnapshot technicalAdmin = authorizer.resolve(ISSUER, "admin");
                assertEquals(first.personId(), alternate.personId());
                assertNotEquals(first.accountId(), alternate.accountId());
                assertThrows(AccessDeniedException.class,
                        () -> authorizer.requireRegulatoryApprover(alternate, requestId));
                assertThrows(AccessDeniedException.class,
                        () -> authorizer.requireRegulatoryApprover(technicalAdmin, requestId));
                assertThrows(AccessDeniedException.class,
                        () -> authorizer.requireRegulatoryApprover(third, UUID.randomUUID()));
                assertDoesNotThrow(() -> authorizer.requireRegulatoryApprover(third, requestId));

                assertEquals("P0001", assertThrows(SQLException.class,
                        () -> sql.execute("UPDATE reg.change_request SET maker_id='" + checker
                                + "' WHERE id='" + request + "'")).getSQLState());
                assertEquals("P0001", assertThrows(SQLException.class,
                        () -> sql.execute(decision(request, maker))).getSQLState());
                sql.execute(decision(request, checker));

                sql.execute("SET ROLE sigec_identity_reader");
                assertEquals(maker, value(sql, "SELECT maker_id FROM reg.change_request WHERE id='" + request + "'"));
                assertEquals("42501", assertThrows(SQLException.class,
                        () -> sql.execute(decision(request, admin))).getSQLState());
                sql.execute("RESET ROLE");
            }
        }
    }

    private static String decision(String request, String checker) {
        return "INSERT INTO reg.decision(request_id,checker_id,decision,reason,digest,decided_at) "
                + "VALUES ('" + request + "','" + checker
                + "','APPROVED','Synthetic reason',repeat('a',64),CURRENT_TIMESTAMP)";
    }

    private static String value(Statement sql, String query) throws SQLException {
        try (ResultSet rows = sql.executeQuery(query)) {
            rows.next();
            return rows.getString(1);
        }
    }

    private static String person(Statement sql, String name) throws SQLException {
        return value(sql, "INSERT INTO access.person(display_name,status) VALUES ('" + name
                + "','ACTIVE') RETURNING id");
    }

    private static String account(Statement sql, String person, String subject) throws SQLException {
        return value(sql, "INSERT INTO access.account(person_id,issuer,subject,kind,status) VALUES ('"
                + person + "','" + ISSUER + "','" + subject + "','HUMAN','ACTIVE') RETURNING id");
    }

    private static void rolePermission(Statement sql, String role, String permission) throws SQLException {
        sql.execute("INSERT INTO access.role_permission(role_id,permission_id,valid_from) VALUES ('"
                + role + "','" + permission + "',CURRENT_TIMESTAMP - INTERVAL '1 day')");
    }

    private static void grant(Statement sql, String account, String role, String scope) throws SQLException {
        sql.execute("INSERT INTO access.grant_record(account_id,role_id,scope_id,valid_from,status,reason) "
                + "VALUES ('" + account + "','" + role + "','" + scope
                + "',CURRENT_TIMESTAMP - INTERVAL '1 day','ACTIVE','Synthetic fixture')");
    }
}
