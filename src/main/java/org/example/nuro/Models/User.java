package org.example.nuro.Models;

public record User(long id, String payeeAddress, String firstName, String lastName, Role role) {

    public String fullName() {
        return firstName + " " + lastName;
    }
}
