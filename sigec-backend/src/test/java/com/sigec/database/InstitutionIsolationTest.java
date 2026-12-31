package com.sigec.database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

class InstitutionIsolationTest {

    @Test
    void rejectsCrossBankLinksAndResetsTransactionContext() throws SQLException {
        try (PostgreSQLContainer database = new PostgreSQLContainer("postgres:18.7")
                .withDatabaseName("sigec_isolation")
                .withUsername("sigec_migrator")
                .withPassword(UUID.randomUUID().toString())) {
            database.start();
            Flyway flyway = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("003").load();
            assertEquals(3, flyway.migrate().migrationsExecuted);
            flyway.validate();

            try (Connection connection = DriverManager.getConnection(database.getJdbcUrl(),
                    database.getUsername(), database.getPassword());
                    Statement sql = connection.createStatement()) {
                String country = value(sql, "INSERT INTO ref.country(code,name,active) "
                        + "VALUES ('ZZ','Synthetic',true) RETURNING id");
                String currency = value(sql, "INSERT INTO ref.currency(code,name,minor_units,active) "
                        + "VALUES ('ZZZ','Synthetic',2,true) RETURNING id");
                String bankA = value(sql, "INSERT INTO org.institution(code,name,kind,status) "
                        + "VALUES ('BANK_A','Synthetic A','BANK','ACTIVE') RETURNING id");
                String bankB = value(sql, "INSERT INTO org.institution(code,name,kind,status) "
                        + "VALUES ('BANK_B','Synthetic B','BANK','ACTIVE') RETURNING id");
                String partyA = party(sql, bankA, country, "A");
                String partyB = party(sql, bankB, country, "B");
                String dossierA = dossier(sql, bankA, partyA, currency, "A");
                String dossierB = dossier(sql, bankB, partyB, currency, "B");
                value(sql, "INSERT INTO dom.domiciliation_version(domiciliation_id,version,amount) "
                        + "VALUES ('" + dossierA + "',1,1.00) RETURNING id");
                value(sql, "INSERT INTO dom.domiciliation_version(domiciliation_id,version,amount) "
                        + "VALUES ('" + dossierB + "',1,2.00) RETURNING id");
                String auditA = audit(sql, bankA);
                audit(sql, bankB);
                sql.execute("INSERT INTO audit.detail(event_id,field_name,value_type) "
                        + "VALUES ('" + auditA + "','status','TEXT')");

                assertEquals("0", value(sql, "SELECT count(*) FROM pg_class c JOIN pg_namespace n "
                        + "ON n.oid=c.relnamespace WHERE c.relkind='r' AND n.nspname IN "
                        + "('org','access','reg','dom','transfer','rep','retro','fx','workflow',"
                        + "'compliance','doc','notify','integration','report') "
                        + "AND has_table_privilege('sigec_runtime',c.oid,'SELECT') "
                        + "AND NOT c.relrowsecurity"));
                assertEquals("false", value(sql, "SELECT rolbypassrls::text FROM pg_roles "
                        + "WHERE rolname='sigec_runtime'"));

                assertEquals("23503", assertThrows(SQLException.class,
                        () -> dossier(sql, bankA, partyB, currency, "CROSS")).getSQLState());
                assertEquals("23503", assertThrows(SQLException.class,
                        () -> sql.execute("INSERT INTO transfer.transfer_request(institution_id,reference,"
                                + "sender_id,beneficiary_id,destination_id,currency_id,amount,reason,status,lock_version) "
                                + "VALUES ('" + bankA + "','CROSS','" + partyA + "','" + partyB + "','"
                                + country + "','" + currency + "',1.00,'synthetic','DRAFT',0)"))
                        .getSQLState());

                sql.execute("SET ROLE sigec_runtime");
                assertEquals("0", value(sql, "SELECT count(*) FROM dom.party"));
                assertEquals("42501", assertThrows(SQLException.class,
                        () -> sql.execute("SELECT count(*) FROM access.account")).getSQLState());
                assertEquals("42501", assertThrows(SQLException.class,
                        () -> sql.execute("SELECT count(*) FROM notify.outbox")).getSQLState());

                connection.setAutoCommit(false);
                sql.execute("SET LOCAL sigec.institution_id = '" + bankA + "'");
                assertEquals("1", value(sql, "SELECT count(*) FROM dom.party"));
                assertEquals("1", value(sql, "SELECT count(*) FROM dom.domiciliation_version"));
                assertEquals("0", value(sql, "SELECT count(*) FROM dom.party WHERE id='" + partyB + "'"));
                String runtimeAudit = audit(sql, bankA);
                sql.execute("INSERT INTO audit.detail(event_id,field_name,value_type) "
                        + "VALUES ('" + runtimeAudit + "','status','TEXT')");
                connection.commit();
                assertEquals("0", value(sql, "SELECT count(*) FROM dom.party"));

                sql.execute("SET LOCAL sigec.institution_id = '" + bankB + "'");
                assertEquals("1", value(sql, "SELECT count(*) FROM dom.party"));
                connection.commit();
                assertEquals("0", value(sql, "SELECT count(*) FROM dom.party"));

                sql.execute("SET LOCAL sigec.institution_id = '" + bankA + "'");
                assertEquals("42501", assertThrows(SQLException.class,
                        () -> sql.execute("INSERT INTO dom.party(institution_id,reference,kind,name,country_id) "
                                + "VALUES ('" + bankB + "','FORGED','CLIENT','Synthetic','" + country + "')"))
                        .getSQLState());
                connection.rollback();
                sql.execute("RESET ROLE");
                connection.setAutoCommit(true);
                assertEquals("2", value(sql, "SELECT count(*) FROM dom.party"));

                sql.execute("SET ROLE sigec_audit_reader");
                assertEquals("0", value(sql, "SELECT count(*) FROM audit.event"));
                connection.setAutoCommit(false);
                sql.execute("SET LOCAL sigec.institution_id = '" + bankA + "'");
                assertEquals("2", value(sql, "SELECT count(*) FROM audit.event"));
                assertEquals("2", value(sql, "SELECT count(*) FROM audit.detail"));
                connection.commit();
                assertEquals("0", value(sql, "SELECT count(*) FROM audit.event"));
                sql.execute("RESET ROLE");
                connection.setAutoCommit(true);
            }
        }
    }

    private static String party(Statement sql, String bank, String country, String reference) throws SQLException {
        return value(sql, "INSERT INTO dom.party(institution_id,reference,kind,name,country_id) "
                + "VALUES ('" + bank + "','" + reference + "','CLIENT','Synthetic','" + country + "') RETURNING id");
    }

    private static String dossier(Statement sql, String bank, String party, String currency,
            String reference) throws SQLException {
        return value(sql, "INSERT INTO dom.domiciliation(institution_id,reference,direction,currency_id,"
                + "amount,status,client_id,lock_version) VALUES ('" + bank + "','" + reference
                + "','EXPORT','" + currency + "',1.00,'DRAFT','" + party + "',0) RETURNING id");
    }

    private static String audit(Statement sql, String bank) throws SQLException {
        return value(sql, "INSERT INTO audit.event(actor_identity,actor_kind,role_snapshot,institution_id,"
                + "action,object_type,object_id,result,channel,correlation_id) "
                + "VALUES ('synthetic','TEST','{}'::jsonb,'" + bank + "','TEST','TEST',"
                + "gen_random_uuid(),'SUCCESS','TEST',gen_random_uuid()) RETURNING id");
    }

    private static String value(Statement sql, String query) throws SQLException {
        try (ResultSet rows = sql.executeQuery(query)) {
            rows.next();
            return rows.getString(1);
        }
    }
}
