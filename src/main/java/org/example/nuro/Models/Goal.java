package org.example.nuro.Models;

import java.math.BigDecimal;

public record Goal(long id, String name, BigDecimal target, BigDecimal saved) {

    /** From 0 to 1; saving more than the target still counts as 1. */
    public double progress() {
        return Math.min(1, saved.doubleValue() / target.doubleValue());
    }
}
