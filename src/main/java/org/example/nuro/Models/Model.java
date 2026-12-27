package org.example.nuro.Models;

import java.time.LocalDate;
import javafx.beans.property.LongProperty;
import javafx.beans.property.SimpleLongProperty;

/** The bank and the person signed in to it, shared by every screen. */
public final class Model {

    private static final Model INSTANCE = new Model();

    private Database database;
    private Bank bank;
    private Goals goals;
    private MoneyRequests requests;
    private StandingOrders standingOrders;
    private Insights insights;
    private BankReport report;
    private final LongProperty requestsWaiting = new SimpleLongProperty();
    private User user;

    private Model() {
        connect(Database.fromEnvironment());
    }

    void connect(Database database) {
        this.database = database;
        bank = new Bank(database);
        goals = new Goals(database);
        requests = new MoneyRequests(database);
        standingOrders = new StandingOrders(database);
        insights = new Insights(database);
        report = new BankReport(database);
    }

    public static Model get() {
        return INSTANCE;
    }

    public Bank bank() {
        return bank;
    }

    public Goals goals() {
        return goals;
    }

    public MoneyRequests requests() {
        return requests;
    }

    public Insights insights() {
        return insights;
    }

    public BankReport report() {
        return report;
    }

    /** How many requests the signed-in customer still has to answer. Set it from the UI thread. */
    public LongProperty requestsWaiting() {
        return requestsWaiting;
    }

    public StandingOrders standingOrders() {
        return standingOrders;
    }

    /** Creates what is missing and pays the standing orders that are due. Blocks like every bank call. */
    public void prepare() {
        FirstRun.prepare(database, bank);
        standingOrders.runDue(LocalDate.now());
    }

    public User user() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
        requestsWaiting.set(0);
    }
}
