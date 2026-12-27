package org.example.nuro.Models;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Transactions as a CSV file for a spreadsheet. */
public final class Statement {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private Statement() {
    }

    public static String csv(List<Transaction> transactions) {
        // Excel only reads the file as UTF-8 when it starts with this mark.
        return "\uFEFF" + Stream.concat(Stream.of("Date,Name,Note,Category,Type,Amount"),
                transactions.stream().map(Statement::line)).collect(Collectors.joining("\r\n", "", "\r\n"));
    }

    private static String line(Transaction transaction) {
        String type = switch (transaction.direction()) {
            case IN -> "In";
            case OUT -> "Out";
            case BETWEEN_OWN -> "Between own";
        };
        String amount = (transaction.direction() == Transaction.Direction.OUT ? "-" : "") + transaction.amount();
        return String.join(",", transaction.at().atZoneSameInstant(ZoneId.systemDefault()).format(DATE),
                text(transaction.party()), text(transaction.note()), text(transaction.category().toString()), type, amount);
    }

    /** Other people write names and notes, so one that starts like a formula must not run in a spreadsheet. */
    private static String text(String value) {
        String safe = value.matches("(?s)[=+\\-@\t\r].*") ? "'" + value : value;
        return '"' + safe.replace("\"", "\"\"") + '"';
    }
}
