package org.example.nuro.Models;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoneyRequestsTest {

    private TestDatabase test;
    private MoneyRequests requests;
    private Customers people;

    @BeforeEach
    void start() throws Exception {
        test = new TestDatabase();
        requests = new MoneyRequests(test.database);
        people = new Customers(test.database);
    }

    @AfterEach
    void stop() throws Exception {
        test.close();
    }

    @Test
    void aRequestIsPaidOnce() {
        requests.ask(people.ben, "ann", new BigDecimal("40.00"), "Lunch");
        MoneyRequest request = requests.list(people.ann).get(0);
        assertTrue(request.needsAnswer());
        assertFalse(requests.list(people.ben).get(0).needsAnswer());

        requests.pay(people.ann, request, people.account(people.ann));

        assertEquals(new BigDecimal("60.00"), people.account(people.ann).balance());
        assertEquals(new BigDecimal("40.00"), people.account(people.ben).balance());
        assertEquals(MoneyRequest.Status.PAID, requests.list(people.ben).get(0).status());
        assertThrows(BankException.class, () -> requests.pay(people.ann, request, people.account(people.ann)));
        assertEquals(new BigDecimal("60.00"), people.account(people.ann).balance());
    }

    @Test
    void aRequestStaysOpenWhenThePaymentIsRefused() {
        requests.ask(people.ben, "@ann", new BigDecimal("100.01"), "");
        MoneyRequest request = requests.list(people.ann).get(0);

        assertThrows(BankException.class, () -> requests.pay(people.ann, request, people.account(people.ann)));

        assertEquals(MoneyRequest.Status.WAITING, requests.list(people.ann).get(0).status());
    }

    @Test
    void onlyTheRightPersonCanAnswerOrWithdraw() {
        BigDecimal ten = new BigDecimal("10.00");
        requests.ask(people.ben, "@ann", ten, "");
        MoneyRequest request = requests.list(people.ann).get(0);

        for (Runnable refused : List.<Runnable>of(
                () -> requests.pay(people.ben, request, people.account(people.ann)),
                () -> requests.pay(people.ann, request, people.account(people.ben)),
                () -> requests.decline(people.ben, request),
                () -> requests.withdraw(people.ann, request),
                () -> requests.ask(people.ben, "@ben", ten, ""),
                () -> requests.ask(people.ben, "@admin", ten, ""))) {
            assertThrows(BankException.class, refused::run);
        }

        requests.withdraw(people.ben, request);
        assertThrows(BankException.class, () -> requests.decline(people.ann, request));
    }
}
