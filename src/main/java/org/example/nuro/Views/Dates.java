package org.example.nuro.Views;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Dates with the month as a word, so nobody reads 3/4 the wrong way round. */
public final class Dates {

    public static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);

    private Dates() {
    }

    public static String time(OffsetDateTime at) {
        return at.atZoneSameInstant(ZoneId.systemDefault()).format(TIME);
    }
}
