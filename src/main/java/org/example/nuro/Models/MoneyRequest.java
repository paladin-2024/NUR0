package org.example.nuro.Models;

import java.math.BigDecimal;

/** A request as one of its two people sees it: {@code mine} when they are the one asking. */
public record MoneyRequest(long id, boolean mine, String otherName, String otherAddress, BigDecimal amount, String note,
                           Status status) {

    public enum Status {
        WAITING("Waiting"),
        PAID("Paid"),
        DECLINED("Declined"),
        WITHDRAWN("Withdrawn");

        private final String label;

        Status(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public boolean needsAnswer() {
        return !mine && status == Status.WAITING;
    }
}
