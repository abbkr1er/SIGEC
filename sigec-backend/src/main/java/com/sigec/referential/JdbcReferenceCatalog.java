package com.sigec.referential;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;

public final class JdbcReferenceCatalog {
    private final DataSource dataSource;

    public JdbcReferenceCatalog(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public Optional<DatedRate> rateOn(String baseCode, String quoteCode, LocalDate referenceDate) {
        if (baseCode == null || quoteCode == null || referenceDate == null
                || baseCode.equals(quoteCode)) {
            return Optional.empty();
        }
        try (Connection connection = dataSource.getConnection();
                PreparedStatement query = connection.prepareStatement("""
                        SELECT r.id, r.rate, r.source
                        FROM ref.exchange_rate r
                        JOIN ref.currency base ON base.id = r.base_id
                        JOIN ref.currency quote ON quote.id = r.quote_id
                        WHERE base.code = ? AND quote.code = ? AND r.reference_date = ?
                          AND base.active AND quote.active AND r.status = 'ACTIVE'
                        """)) {
            query.setString(1, baseCode);
            query.setString(2, quoteCode);
            query.setObject(3, referenceDate);
            try (ResultSet rows = query.executeQuery()) {
                if (!rows.next()) return Optional.empty();
                DatedRate rate = new DatedRate(rows.getObject("id", UUID.class), baseCode,
                        quoteCode, referenceDate, rows.getBigDecimal("rate"), rows.getString("source"));
                if (rows.next()) throw new IllegalStateException("Ambiguous active exchange rate");
                return Optional.of(rate);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Exchange rate store unavailable", exception);
        }
    }

    public boolean isWorkingDay(UUID calendarId, LocalDate day) {
        if (calendarId == null || day == null) throw new IllegalArgumentException("Calendar and day required");
        try (Connection connection = dataSource.getConnection();
                PreparedStatement query = connection.prepareStatement("""
                        SELECT d.kind FROM ref.calendar c
                        JOIN ref.calendar_day d ON d.calendar_id = c.id
                        WHERE c.id = ? AND d.day = ? AND c.effective_from <= ?
                          AND (c.effective_to IS NULL OR ? < c.effective_to)
                        """)) {
            query.setObject(1, calendarId);
            query.setObject(2, day);
            query.setObject(3, day);
            query.setObject(4, day);
            try (ResultSet rows = query.executeQuery()) {
                if (!rows.next()) throw new IllegalStateException("Calendar day not defined");
                return switch (rows.getString(1)) {
                    case "WORKING" -> true;
                    case "NON_WORKING" -> false;
                    default -> throw new IllegalStateException("Unknown calendar day kind");
                };
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Calendar store unavailable", exception);
        }
    }

    public record DatedRate(UUID id, String baseCode, String quoteCode, LocalDate referenceDate,
            BigDecimal rate, String source) { }
}
