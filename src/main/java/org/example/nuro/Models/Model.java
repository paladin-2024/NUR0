package org.example.nuro.Models;

/** The bank and the person signed in to it, shared by every screen. */
public final class Model {

    private static final Model INSTANCE = new Model();

    private final Database database = Database.fromEnvironment();
    private final Bank bank = new Bank(database);
    private User user;

    private Model() {
    }

    public static Model get() {
        return INSTANCE;
    }

    public Bank bank() {
        return bank;
    }

    /** Creates the tables and first users when they are missing. Blocks like every bank call. */
    public void prepare() {
        FirstRun.prepare(database, bank);
    }

    public User user() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }
}
