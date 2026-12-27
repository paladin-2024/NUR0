package org.example.nuro.Models;

/** A refusal whose message is written for the person using the app. */
public class BankException extends RuntimeException {

    public BankException(String message) {
        super(message);
    }
}
