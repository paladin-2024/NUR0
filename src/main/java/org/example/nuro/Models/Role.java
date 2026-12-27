package org.example.nuro.Models;

public enum Role {
    CUSTOMER("Customer"),
    ADMINISTRATOR("Administrator");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
