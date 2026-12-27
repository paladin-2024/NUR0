package org.example.nuro.Models;

/** What a payment was for, chosen by the person paying. */
public enum Category {
    OTHER("Something else"),
    HOME("Rent and home"),
    FOOD("Food and drink"),
    TRANSPORT("Transport"),
    BILLS("Bills"),
    SHOPPING("Shopping"),
    FAMILY("Family and friends"),
    FUN("Going out");

    private final String label;

    Category(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
