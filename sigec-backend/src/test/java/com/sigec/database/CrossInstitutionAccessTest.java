package com.sigec.database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.postgresql.PGConnection;
import org.testcontainers.postgresql.PostgreSQLContainer;

class CrossInstitutionAccessTest {
    @Test
    void runtimeListsDetailsExportsDocumentsAndActionsStayInVerifiedBank() throws Exception {
        try (PostgreSQLContainer database = new PostgreSQLContainer("postgres:18.7")
                .withDatabaseName("sigec_cross_access")
                .withUsername("sigec_migrator")
                .withPassword(UUID.randomUUID().toString())) {
            database.start();
            Flyway flyway = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("007").load();
            assertEquals(7, flyway.migrate().migrationsExecuted);
            flyway.validate();

            try (Connection connection = DriverManager.getConnection(database.getJdbcUrl(),
                    database.getUsername(), database.getPassword());
                    Statement sql = connection.createStatement()) {
                String country = value(sql, "INSERT INTO ref.country(code,name,active) "
                        + "VALUES ('ZZ','Synthetic country',true) RETURNING id");
                String currency = value(sql, "INSERT INTO ref.currency(code,name,minor_units,active) "
                        + "VALUES ('ZZZ','Synthetic currency',2,true) RETURNING id");
                String bankA = institution(sql, "A", country);
                String bankB = institution(sql, "B", country);
                String partyA = party(sql, bankA, country, "PARTY_A");
                String partyB = party(sql, bankB, country, "PARTY_B");
                String dossierA = dossier(sql, bankA, partyA, currency, "DOSSIER_A");
                String dossierB = dossier(sql, bankB, partyB, currency, "DOSSIER_B");
                String documentA = document(sql, bankA);
                String documentB = document(sql, bankB);
                String versionA = documentVersion(sql, documentA, "object-a");
                String versionB = documentVersion(sql, documentB, "object-b");

                sql.execute("SET ROLE sigec_runtime");
                // A reused connection without verified transaction context must reveal nothing.
                assertEquals("0", value(sql, "SELECT count(*) FROM dom.domiciliation"));
                assertEquals("0", value(sql, "SELECT count(*) FROM doc.document_version"));
                connection.setAutoCommit(false);
                sql.execute("SET LOCAL sigec.institution_id = '" + bankA + "'");

                // List and page counts filter before pagination.
                assertEquals("1", value(sql, "SELECT count(*) FROM dom.domiciliation"));
                assertEquals("DOSSIER_A", value(sql, "SELECT reference FROM dom.domiciliation "
                        + "ORDER BY reference LIMIT 1 OFFSET 0"));
                assertEquals("0", value(sql, "SELECT count(*) FROM dom.domiciliation WHERE id='"
                        + dossierB + "'"));
                assertEquals("DOSSIER_A", value(sql, "SELECT reference FROM dom.domiciliation WHERE id='"
                        + dossierA + "'"));

                // The same scoped query can feed a CSV export without another bank's rows.
                ByteArrayOutputStream csv = new ByteArrayOutputStream();
                connection.unwrap(PGConnection.class).getCopyAPI().copyOut(
                        "COPY (SELECT reference FROM dom.domiciliation ORDER BY reference) "
                                + "TO STDOUT WITH CSV HEADER", csv);
                assertEquals(List.of("reference", "DOSSIER_A"),
                        csv.toString(StandardCharsets.UTF_8).lines().toList());

                // Document metadata and its storage locator follow the parent institution.
                assertEquals("1", value(sql, "SELECT count(*) FROM doc.document"));
                assertEquals("0", value(sql, "SELECT count(*) FROM doc.document_version WHERE id='"
                        + versionB + "'"));
                assertEquals("object-a", value(sql, "SELECT storage_key FROM doc.document_version WHERE id='"
                        + versionA + "'"));
                assertEquals("0", value(sql, "SELECT count(*) FROM doc.document WHERE id='"
                        + documentB + "'"));

                // An action by foreign ID changes no row; forged foreign inserts are rejected.
                assertEquals(0, sql.executeUpdate("UPDATE dom.domiciliation SET status='SUBMITTED' "
                        + "WHERE id='" + dossierB + "'"));
                assertEquals("DRAFT", value(sql, "SELECT status FROM dom.domiciliation WHERE id='"
                        + dossierA + "'"));
                assertEquals("42501", assertThrows(SQLException.class,
                        () -> sql.execute("INSERT INTO doc.document(kind,institution_id,classification,status) "
                                + "VALUES ('TEST','" + bankB + "','PUBLIC','DRAFT')")).getSQLState());
                connection.rollback();

                // SET LOCAL must not leak Bank A's scope into the next transaction.
                assertEquals("0", value(sql, "SELECT count(*) FROM dom.domiciliation"));
                sql.execute("SET LOCAL sigec.institution_id = '" + bankB + "'");
                assertEquals("DOSSIER_B", value(sql, "SELECT reference FROM dom.domiciliation"));
                assertEquals("0", value(sql, "SELECT count(*) FROM dom.domiciliation WHERE id='"
                        + dossierA + "'"));
                connection.commit();
                assertEquals("0", value(sql, "SELECT count(*) FROM doc.document"));
                assertEquals("42501", assertThrows(SQLException.class,
                        () -> sql.execute("SELECT count(*) FROM report.export")).getSQLState());
            }
        }
    }

    private static String institution(Statement sql, String code, String country) throws SQLException {
        return value(sql, "INSERT INTO org.institution(code,name,kind,status,country_id) VALUES ('BANK_"
                + code + "','Synthetic bank " + code + "','BANK','ACTIVE','" + country + "') RETURNING id");
    }

    private static String party(Statement sql, String bank, String country, String reference)
            throws SQLException {
        return value(sql, "INSERT INTO dom.party(institution_id,reference,kind,name,country_id) "
                + "VALUES ('" + bank + "','" + reference + "','CLIENT','Synthetic client','"
                + country + "') RETURNING id");
    }

    private static String dossier(Statement sql, String bank, String party, String currency,
            String reference) throws SQLException {
        return value(sql, "INSERT INTO dom.domiciliation(institution_id,reference,direction,currency_id,"
                + "amount,status,client_id,lock_version) VALUES ('" + bank + "','" + reference
                + "','EXPORT','" + currency + "',1.00,'DRAFT','" + party + "',0) RETURNING id");
    }

    private static String document(Statement sql, String bank) throws SQLException {
        return value(sql, "INSERT INTO doc.document(kind,institution_id,classification,status) "
                + "VALUES ('TEST','" + bank + "','PUBLIC','DRAFT') RETURNING id");
    }

    private static String documentVersion(Statement sql, String document, String key)
            throws SQLException {
        return value(sql, "INSERT INTO doc.document_version(document_id,version,digest,size_bytes,mime,"
                + "storage_key,scan_status) VALUES ('" + document + "',1,repeat('a',64),1,"
                + "'text/plain','" + key + "','CLEAN') RETURNING id");
    }

    private static String value(Statement sql, String query) throws SQLException {
        try (ResultSet rows = sql.executeQuery(query)) {
            rows.next();
            return rows.getString(1);
        }
    }
}
