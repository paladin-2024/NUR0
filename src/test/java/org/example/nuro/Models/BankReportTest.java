package org.example.nuro.Models;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BankReportTest {

    @Test
    void addsUpTheBankAndOnlyForAdministrators() throws Exception {
        try (TestDatabase test = new TestDatabase()) {
            Customers people = new Customers(test.database);
            BankReport report = new BankReport(test.database);
            Goals goals = new Goals(test.database);
            goals.create(people.ann, "Laptop", BigDecimal.TEN);
            goals.putAside(people.ann, goals.list(people.ann).get(0), people.account(people.ann), new BigDecimal("4.00"));
            people.bank.send(people.ann, people.account(people.ann), "@ben", new BigDecimal("30.00"), "", Category.OTHER);
            people.bank.payOut(people.admin, people.account(people.ben), new BigDecimal("5.00"));
            people.bank.setFrozen(people.admin, people.account(people.ben), true);

            BankReport.Summary summary = report.summary(people.admin);
            assertEquals(new BigDecimal("95.00"), summary.held());
            assertEquals(new BigDecimal("4.00"), summary.inGoals());
            assertEquals(2, summary.clients());

            List<BankReport.Week> weeks = report.weeks(people.admin);
            assertEquals(8, weeks.size());
            assertEquals(new BigDecimal("135.00"), weeks.get(7).amount());
            assertEquals("@ben", report.frozen(people.admin).get(0).address());
            assertEquals("Cash", report.activity(people.admin).get(0).to());

            assertThrows(BankException.class, () -> report.summary(people.ann));
            assertThrows(BankException.class, () -> report.weeks(people.ann));
            assertThrows(BankException.class, () -> report.frozen(people.ann));
            assertThrows(BankException.class, () -> report.activity(people.ann));
        }
    }
}
