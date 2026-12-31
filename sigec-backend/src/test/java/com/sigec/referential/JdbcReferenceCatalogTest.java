package com.sigec.referential;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sigec.shared.DecimalValues;
import com.sigec.shared.InvalidDecimalException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

class JdbcReferenceCatalogTest {
    @Test
    void demoCountriesExactDatedRatesAndVersionedCalendarAreDeterministic() throws Exception {
        try (PostgreSQLContainer database = new PostgreSQLContainer("postgres:18.7")
                .withDatabaseName("sigec_test_reference")
                .withUsername("sigec_migrator")
                .withPassword(UUID.randomUUID().toString())) {
            database.start();
            Flyway previous = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("007").load();
            assertEquals(7, previous.migrate().migrationsExecuted);
            Flyway current = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()).target("008").load();
            assertEquals(1, current.migrate().migrationsExecuted);
            current.validate();

            PGSimpleDataSource source = new PGSimpleDataSource();
            source.setURL(database.getJdbcUrl());
            source.setUser(database.getUsername());
            source.setPassword(database.getPassword());
            JdbcReferenceCatalog catalog = new JdbcReferenceCatalog(source);

            try (Connection connection = source.getConnection(); Statement sql = connection.createStatement()) {
                Path fixture = fixturePath();
                String seed = Files.readString(fixture);
                sql.execute(seed);
                sql.execute(seed);
                assertEquals("6", value(sql, "SELECT count(*) FROM ref.country WHERE active"));
                assertEquals("CF,CG,CM,GA,GQ,TD", value(sql,
                        "SELECT string_agg(trim(code), ',' ORDER BY code) FROM ref.country"));
                assertEquals("3", value(sql, "SELECT count(*) FROM ref.currency WHERE active"));
                assertEquals("12", value(sql, "SELECT count(*) FROM org.institution WHERE kind='BANK'"));

                LocalDate firstDate = LocalDate.of(2026, 12, 26);
                LocalDate secondDate = LocalDate.of(2027, 1, 1);
                insertRate(connection, firstDate, "655.957", "ACTIVE");
                insertRate(connection, firstDate, "999.000", "INACTIVE");
                insertRate(connection, secondDate, "656.123456789012", "ACTIVE");
                assertEquals(0, catalog.rateOn("EUR", "XAF", firstDate).orElseThrow().rate()
                        .compareTo(DecimalValues.rate("655.957")));
                assertEquals("EUR", catalog.rateOn("EUR", "XAF", firstDate).orElseThrow().baseCode());
                assertEquals(0, catalog.rateOn("EUR", "XAF", secondDate).orElseThrow().rate()
                        .compareTo(DecimalValues.rate("656.123456789012")));
                assertFalse(catalog.rateOn("XAF", "EUR", firstDate).isPresent());
                assertFalse(catalog.rateOn("EUR", "XAF", firstDate.plusDays(1)).isPresent());
                assertThrows(InvalidDecimalException.class, () -> DecimalValues.rate("1.0000000000001"));
                assertEquals("23505", assertThrows(SQLException.class,
                        () -> insertRate(connection, firstDate, "655.958", "ACTIVE")).getSQLState());

                UUID v1 = UUID.fromString(value(sql, "INSERT INTO ref.calendar(name,timezone,version,"
                        + "effective_from,effective_to) VALUES ('SYNTHETIC','Africa/Douala',1,"
                        + "'2027-01-01','2027-02-01') RETURNING id"));
                UUID v2 = UUID.fromString(value(sql, "INSERT INTO ref.calendar(name,timezone,version,"
                        + "effective_from,effective_to) VALUES ('SYNTHETIC','Africa/Douala',2,"
                        + "'2027-01-01','2027-02-01') RETURNING id"));
                String day = "2027-01-04";
                sql.execute("INSERT INTO ref.calendar_day(calendar_id,day,kind) VALUES ('"
                        + v1 + "','" + day + "','WORKING')");
                sql.execute("INSERT INTO ref.calendar_day(calendar_id,day,kind,label) VALUES ('"
                        + v2 + "','" + day + "','NON_WORKING','Synthetic closure')");
                assertTrue(catalog.isWorkingDay(v1, LocalDate.parse(day)));
                assertFalse(catalog.isWorkingDay(v2, LocalDate.parse(day)));
                assertThrows(IllegalStateException.class,
                        () -> catalog.isWorkingDay(v1, LocalDate.parse(day).plusDays(1)));
                assertThrows(IllegalStateException.class,
                        () -> catalog.isWorkingDay(v1, LocalDate.of(2027, 2, 1)));
                assertEquals("23505", assertThrows(SQLException.class,
                        () -> sql.execute("INSERT INTO ref.calendar(name,timezone,version,effective_from) "
                                + "VALUES ('SYNTHETIC','Africa/Douala',1,'2028-01-01')"))
                        .getSQLState());
            }
        }
    }

    private static Path fixturePath() {
        Path current = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        Path relative = Path.of("docs", "kit", "13_Donnees", "seed_reference.sql");
        Path fixture = current.resolve(relative);
        if (Files.isRegularFile(fixture)) return fixture;
        fixture = current.getParent().resolve(relative);
        if (Files.isRegularFile(fixture)) return fixture;
        throw new IllegalStateException("Demonstration reference seed not found");
    }

    private static void insertRate(Connection connection, LocalDate date, String rate, String status)
            throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                INSERT INTO ref.exchange_rate(base_id,quote_id,reference_date,rate,source,status)
                SELECT base.id,quote.id,?,?,?,? FROM ref.currency base, ref.currency quote
                WHERE base.code='EUR' AND quote.code='XAF'
                """)) {
            query.setObject(1, date);
            query.setBigDecimal(2, DecimalValues.rate(rate));
            query.setString(3, "Synthetic test quote");
            query.setString(4, status);
            assertEquals(1, query.executeUpdate());
        }
    }

    private static String value(Statement sql, String query) throws SQLException {
        try (ResultSet rows = sql.executeQuery(query)) {
            rows.next();
            return rows.getString(1);
        }
    }
}
