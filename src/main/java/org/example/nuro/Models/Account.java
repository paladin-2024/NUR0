package org.example.nuro.Models;

import java.math.BigDecimal;

public record Account(long id, Type type, BigDecimal balance, boolean frozen) {

    public enum Type {
        PERSONAL("Personal"),
        BUSINESS("Business"),
        SAVINGS("Savings");

        private final String label;

        Type(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** The account number in groups, like 4000 1000 01. */
    public String number() {
        return String.valueOf(id).replaceAll("(.{4})(?=.)", "$1 ");
    }

    @Override
    public String toString() {
        return type + "  " + Money.format(balance);
    }
}
