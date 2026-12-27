package org.example.nuro.Models;

/** The bank and the person signed in to it, shared by every screen. */
public final class Model {

    private static final Model INSTANCE = new Model();

    private Database database;
    private Bank bank;
    private User user;

    private Model() {
        connect(Database.fromEnvironment());
    }

    void connect(Database database) {
        this.database = database;
        bank = new Bank(database);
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
