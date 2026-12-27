package org.example.nuro.Models;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class Money {

    private Money() {
    }

    public static String format(BigDecimal amount) {
        return new DecimalFormat("$#,##0.00", DecimalFormatSymbols.getInstance(Locale.US)).format(amount);
    }

    /** Refuses commas: "12,50" means 12.50 to some people and 1250 to others. */
    public static BigDecimal parse(String text) {
        String value = text.strip();
        if (!value.matches("\\d{1,12}(\\.\\d{1,2})?") || new BigDecimal(value).signum() == 0) {
            throw new BankException("Enter an amount above zero, like 250 or 250.00");
        }
        return new BigDecimal(value).setScale(2);
    }
}
