package org.example.nuro.Models;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StandingOrdersTest {

    private static final LocalDate JAN_31 = LocalDate.of(2027, 1, 31);

    private TestDatabase test;
    private StandingOrders orders;
    private Customers people;

    @BeforeEach
    void start() throws Exception {
        test = new TestDatabase();
        orders = new StandingOrders(test.database);
        people = new Customers(test.database);
    }

    @AfterEach
    void stop() throws Exception {
        test.close();
    }

    @Test
    void missedMonthsAreCaughtUpAndMonthEndsAreKept() {
        create("20.00", StandingOrder.Every.MONTH);

        orders.runDue(JAN_31.minusDays(1));
        assertBalance("100.00");
        orders.runDue(JAN_31);
        orders.runDue(JAN_31);
        assertBalance("80.00");
        assertEquals(LocalDate.of(2027, 2, 28), only().nextOn());

        orders.runDue(LocalDate.of(2027, 3, 30));
        assertBalance("60.00");
        assertEquals(LocalDate.of(2027, 3, 31), only().nextOn());
        orders.runDue(LocalDate.of(2027, 5, 1));
        assertBalance("20.00");
    }

    @Test
    void aRefusedPaymentIsReportedAndTheOrderCarriesOn() {
        create("60.00", StandingOrder.Every.WEEK);

        orders.runDue(JAN_31.plusWeeks(1));
        assertBalance("40.00");
        assertTrue(only().lastProblem().startsWith("Not enough money"));
        assertEquals(JAN_31.plusWeeks(2), only().nextOn());

        people.bank.deposit(people.admin, people.account(people.ann), new BigDecimal("50.00"));
        orders.runDue(JAN_31.plusWeeks(2));
        assertBalance("30.00");
        assertNull(only().lastProblem());
    }

    @Test
    void aPayeeWhoCannotHoldMoreDoesNotStopTheOtherOrders() {
        create("10.00", StandingOrder.Every.MONTH);
        people.bank.deposit(people.admin, people.account(people.ben), new BigDecimal("999999999999.99"));
        assertThrows(BankException.class, () -> people.bank.send(people.ann, people.account(people.ann), "@ben",
                new BigDecimal("10.00"), "", Category.OTHER));

        orders.runDue(JAN_31);

        assertBalance("100.00");
        assertEquals(Database.TOO_MUCH, only().lastProblem());
        assertEquals(LocalDate.of(2027, 2, 28), only().nextOn());
    }

    @Test
    void twoAppsAtOncePayOnce() throws Exception {
        create("10.00", StandingOrder.Every.MONTH);
        Callable<Void> run = () -> {
            orders.runDue(JAN_31);
            return null;
        };
        try (ExecutorService threads = Executors.newFixedThreadPool(6)) {
            for (var result : threads.invokeAll(List.of(run, run, run, run, run, run))) {
                result.get();
            }
        }
        assertBalance("90.00");
    }

    @Test
    void onlyTheOwnerCanSetUpOrCancel() {
        create("10.00", StandingOrder.Every.MONTH);
        assertThrows(BankException.class, () -> orders.create(people.ben, people.account(people.ann), "@admin",
                BigDecimal.TEN, "", StandingOrder.Every.WEEK, JAN_31, JAN_31));
        assertThrows(BankException.class, () -> orders.create(people.ann, people.account(people.ann), "@ben",
                BigDecimal.TEN, "", StandingOrder.Every.WEEK, JAN_31.minusDays(1), JAN_31));

        orders.cancel(people.ben, only());
        assertEquals(1, orders.list(people.ann).size());
        orders.cancel(people.ann, only());
        orders.runDue(JAN_31);
        assertBalance("100.00");
    }

    private void create(String amount, StandingOrder.Every every) {
        orders.create(people.ann, people.account(people.ann), "@ben", new BigDecimal(amount), "", every, JAN_31, JAN_31);
    }

    private StandingOrder only() {
        return orders.list(people.ann).get(0);
    }

    private void assertBalance(String expected) {
        assertEquals(new BigDecimal(expected), people.account(people.ann).balance());
    }
}
