package org.example.nuro.Models;

import java.math.BigDecimal;
import java.time.LocalDate;

/** {@code lastProblem} says why the latest payment failed, and is null when it went through. */
public record StandingOrder(long id, String payeeName, Account.Type from, BigDecimal amount, String note, Every every,
                            LocalDate nextOn, String lastProblem) {

    public enum Every {
        WEEK("Every week"),
        MONTH("Every month");

        private final String label;

        Every(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }

        LocalDate after(LocalDate first, int runs) {
            return this == WEEK ? first.plusWeeks(runs) : first.plusMonths(runs);
        }
    }
}
