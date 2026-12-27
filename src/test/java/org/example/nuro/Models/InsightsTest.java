package org.example.nuro.Models;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InsightsTest {

    @Test
    void addsUpSpendingButNotMovesOrOldPayments() throws Exception {
        try (TestDatabase test = new TestDatabase()) {
            Customers people = new Customers(test.database);
            Insights insights = new Insights(test.database);
            User ann = people.ann;
            people.bank.send(ann, people.account(ann), "@ben", new BigDecimal("10.00"), "", Category.HOME);
            test.database.transaction(connection -> Database.update(connection, """
                    UPDATE transactions SET created_at = now() - interval '7 months'
                    WHERE id = (SELECT max(id) FROM transactions)"""));
            people.bank.send(ann, people.account(ann), "@ben", new BigDecimal("12.00"), "", Category.FOOD);
            people.bank.send(ann, people.account(ann), "@ben", new BigDecimal("8.00"), "", Category.FOOD);
            people.bank.send(ann, people.account(ann), "@ben", new BigDecimal("5.00"), "", Category.FUN);
            people.bank.openAccount(people.admin, ann, Account.Type.SAVINGS);
            people.bank.moveBetweenOwn(ann, people.account(ann), people.bank.accounts(ann).get(1), new BigDecimal("7.00"));
            Goals goals = new Goals(test.database);
            goals.create(ann, "Laptop", BigDecimal.TEN);
            goals.putAside(ann, goals.list(ann).get(0), people.account(ann), BigDecimal.ONE);

            List<Insights.Month> months = insights.months(ann);
            assertEquals(6, months.size());
            assertEquals(0, months.get(0).out().signum());
            assertEquals(new BigDecimal("25.00"), months.get(5).out());
            assertEquals(new BigDecimal("100.00"), months.get(5).in());
            assertEquals(List.of(new Insights.Spending(Category.FOOD, new BigDecimal("20.00")),
                    new Insights.Spending(Category.FUN, new BigDecimal("5.00"))), insights.spending(ann));
            assertEquals("@ben", insights.topPayees(ann).get(0).address());
            assertTrue(insights.topPayees(people.ben).isEmpty());
        }
    }

    @Test
    void theStatementIsSafeToOpenInASpreadsheet() {
        String csv = Statement.csv(List.of(new Transaction(OffsetDateTime.now(), "Ann \"A\" Test", "=HYPERLINK(1)",
                Category.FOOD, Transaction.Direction.OUT, new BigDecimal("5.00"))));

        assertTrue(csv.contains("\"Ann \"\"A\"\" Test\",\"'=HYPERLINK(1)\",\"Food and drink\",Out,-5.00\r\n"), csv);
    }
}
