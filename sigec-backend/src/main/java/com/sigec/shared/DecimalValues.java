package com.sigec.shared;

import java.math.BigDecimal;
import java.util.regex.Pattern;

public final class DecimalValues {

    private static final Pattern AMOUNT = Pattern.compile("[0-9]{1,16}(\\.[0-9]{1,8})?");
    private static final Pattern DIFFERENCE = Pattern.compile("-?[0-9]{1,16}(\\.[0-9]{1,8})?");
    private static final Pattern RATE = Pattern.compile("[0-9]{1,18}(\\.[0-9]{1,12})?");

    private DecimalValues() {
    }

    public static BigDecimal amount(String input) {
        return parse(input, AMOUNT, false);
    }

    public static BigDecimal amountJson(Object input) {
        if (!(input instanceof String text)) {
            throw new InvalidDecimalException();
        }
        return amount(text);
    }

    public static BigDecimal difference(String input) {
        return parse(input, DIFFERENCE, false);
    }

    public static BigDecimal differenceJson(Object input) {
        if (!(input instanceof String text)) {
            throw new InvalidDecimalException();
        }
        return difference(text);
    }

    public static BigDecimal rate(String input) {
        return parse(input, RATE, true);
    }

    public static BigDecimal rateJson(Object input) {
        if (!(input instanceof String text)) {
            throw new InvalidDecimalException();
        }
        return rate(text);
    }

    public static String jsonString(BigDecimal value) {
        return value.toPlainString();
    }

    private static BigDecimal parse(String input, Pattern pattern, boolean positive) {
        if (input == null || !pattern.matcher(input).matches()) {
            throw new InvalidDecimalException();
        }
        BigDecimal result = new BigDecimal(input);
        if (positive && result.signum() <= 0) {
            throw new InvalidDecimalException();
        }
        return result;
    }
}
