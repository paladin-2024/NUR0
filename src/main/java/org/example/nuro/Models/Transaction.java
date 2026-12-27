package org.example.nuro.Models;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** One line of a customer's statement, seen from their side. */
public record Transaction(OffsetDateTime at, String party, String note, Category category, Direction direction,
                          BigDecimal amount) {

    public enum Direction { IN, OUT, BETWEEN_OWN }
}
