package com.sigec.shared;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class DecimalValuesTest {

    @Test
    void acceptsExactCapacityWithoutRounding() {
        assertEquals(new BigDecimal("9999999999999999.99999999"),
                DecimalValues.amount("9999999999999999.99999999"));
        assertEquals("0.000000000001", DecimalValues.jsonString(DecimalValues.rate("0.000000000001")));
        assertEquals("-0.00000001", DecimalValues.jsonString(DecimalValues.difference("-0.00000001")));
    }

    @Test
    void rejectsCapacityScaleSignAndNonStringJson() {
        for (String invalid : new String[] {"10000000000000000", "0.123456789", "-1", "1e2", " 1", "+1"}) {
            assertThrows(InvalidDecimalException.class, () -> DecimalValues.amount(invalid));
        }
        assertThrows(InvalidDecimalException.class, () -> DecimalValues.rate("0.0000000000001"));
        assertThrows(InvalidDecimalException.class, () -> DecimalValues.rate("0"));
        assertThrows(InvalidDecimalException.class, () -> DecimalValues.amountJson(1.2));
        assertThrows(InvalidDecimalException.class, () -> DecimalValues.differenceJson(-1.2));
        assertThrows(InvalidDecimalException.class, () -> DecimalValues.rateJson(1.2));
    }
}
