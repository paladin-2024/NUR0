package org.example.nuro.Models;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GoalsTest {

    private TestDatabase test;
    private Goals goals;
    private Customers people;

    @BeforeEach
    void start() throws Exception {
        test = new TestDatabase();
        goals = new Goals(test.database);
        people = new Customers(test.database);
    }

    @AfterEach
    void stop() throws Exception {
        test.close();
    }

    @Test
    void moneyMovesInAndOutOfAGoalAndIsNotCountedAsSpending() {
        User ann = people.ann;
        goals.create(ann, " Laptop ", new BigDecimal("200.00"));
        Goal goal = goals.list(ann).get(0);
        assertEquals("Laptop", goal.name());

        goals.putAside(ann, goal, people.account(ann), new BigDecimal("50.00"));
        assertEquals(new BigDecimal("50.00"), people.account(ann).balance());
        assertEquals(0.25, goals.list(ann).get(0).progress());
        assertEquals("Personal to Laptop", people.bank.transactions(ann).get(0).party());
        assertEquals(0, people.bank.monthTotals(ann).out().signum());

        goals.takeBack(ann, goal, people.account(ann), new BigDecimal("20.00"));
        goals.close(ann, goal, people.account(ann));
        assertEquals(new BigDecimal("100.00"), people.account(ann).balance());
        assertTrue(goals.list(ann).isEmpty());
    }

    @Test
    void refusalsChangeNothing() {
        User ann = people.ann;
        User ben = people.ben;
        goals.create(ann, "Laptop", new BigDecimal("200.00"));
        Goal goal = goals.list(ann).get(0);
        BigDecimal ten = new BigDecimal("10.00");
        goals.putAside(ann, goal, people.account(ann), ten);

        for (Runnable refused : List.<Runnable>of(
                () -> goals.putAside(ann, goal, people.account(ann), new BigDecimal("90.01")),
                () -> goals.takeBack(ann, goal, people.account(ann), new BigDecimal("10.01")),
                () -> goals.takeBack(ann, goal, people.account(ben), ten),
                () -> goals.putAside(ben, goal, people.account(ben), ten),
                () -> goals.takeBack(ben, goal, people.account(ben), ten),
                () -> goals.close(ben, goal, people.account(ben)),
                () -> goals.create(ann, " ", ten))) {
            assertThrows(BankException.class, refused::run);
        }
        assertEquals(new BigDecimal("90.00"), people.account(ann).balance());
        assertEquals(ten, goals.list(ann).get(0).saved());
    }
}
