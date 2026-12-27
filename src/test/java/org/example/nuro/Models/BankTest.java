package org.example.nuro.Models;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs on the PostgreSQL from compose.yaml, inside a schema of its own that is dropped afterwards. */
class BankTest {

    private static TestDatabase test;
    private static Bank bank;
    private static User admin;

    private User ann;
    private User ben;

    @BeforeAll
    static void createSchema() throws Exception {
        test = new TestDatabase();
        test.database.createTables(); // Every launch runs this, so a second time must be harmless.
        bank = new Bank(test.database);
        assertTrue(bank.hasNoUsers());
        bank.createUser("Ada", "Min", "@admin", "password", Role.ADMINISTRATOR, List.of());
        admin = bank.signIn("admin", "password", Role.ADMINISTRATOR).orElseThrow();
    }

    @AfterAll
    static void dropSchema() throws Exception {
        test.close();
    }

    @BeforeEach
    void createCustomers() {
        ann = customer(Account.Type.PERSONAL, Account.Type.SAVINGS);
        ben = customer(Account.Type.PERSONAL);
        bank.deposit(admin, account(ann, 0), new BigDecimal("100.00"));
    }

    @Test
    void sendingMovesMoneyAndShowsOnBothStatements() {
        bank.send(ann, account(ann, 0), ben.payeeAddress().substring(1).toUpperCase(), new BigDecimal("30.25"), " Lunch ", Category.OTHER);

        assertBalance("69.75", ann, 0);
        assertBalance("30.25", ben, 0);
        Transaction sent = bank.transactions(ann).get(0);
        assertEquals(Transaction.Direction.OUT, sent.direction());
        assertEquals("Lunch", sent.note());
        assertEquals(ann.fullName(), bank.transactions(ben).get(0).party());
        assertEquals(new BigDecimal("30.25"), bank.monthTotals(ann).out());
        assertEquals(new BigDecimal("100.00"), bank.monthTotals(ann).in());
    }

    @Test
    void refusedPaymentsChangeNothing() {
        Account from = account(ann, 0);
        BigDecimal ten = new BigDecimal("10.00");

        assertThrows(BankException.class, () -> bank.send(ann, from, ben.payeeAddress(), new BigDecimal("100.01"), "", Category.OTHER));
        assertThrows(BankException.class, () -> bank.send(ann, from, "@nobody.here", ten, "", Category.OTHER));
        assertThrows(BankException.class, () -> bank.send(ann, from, ann.payeeAddress(), ten, "", Category.OTHER));
        assertThrows(BankException.class, () -> bank.send(ben, from, admin.payeeAddress(), ten, "", Category.OTHER));
        assertThrows(BankException.class, () -> bank.moveBetweenOwn(ann, from, account(ben, 0), ten));
        assertThrows(BankException.class, () -> bank.moveBetweenOwn(ann, from, from, ten));

        assertBalance("100.00", ann, 0);
        assertBalance("0.00", ben, 0);
        assertEquals(1, bank.transactions(ann).size());
    }

    @Test
    void nobodyCanSpendFromSomeoneElsesAccount() {
        Account annsAccount = account(ann, 0);
        User carl = customer(Account.Type.PERSONAL);

        assertThrows(BankException.class,
                () -> bank.send(ben, annsAccount, carl.payeeAddress(), new BigDecimal("10.00"), "", Category.OTHER));

        assertBalance("100.00", ann, 0);
    }

    @Test
    void paymentsAtTheSameTimeCannotOverdraw() throws Exception {
        Account from = account(ann, 0);
        Callable<Boolean> pay = () -> {
            try {
                bank.send(ann, from, ben.payeeAddress(), new BigDecimal("30.00"), "", Category.OTHER);
                return true;
            } catch (BankException refused) {
                return false;
            }
        };
        try (ExecutorService threads = Executors.newFixedThreadPool(8)) {
            int paid = 0;
            for (var result : threads.invokeAll(List.of(pay, pay, pay, pay, pay, pay, pay, pay))) {
                paid += result.get() ? 1 : 0;
            }
            assertEquals(3, paid);
        }
        assertBalance("10.00", ann, 0);
        assertBalance("90.00", ben, 0);
    }

    @Test
    void movingBetweenOwnAccountsIsNeitherIncomeNorSpending() {
        bank.moveBetweenOwn(ann, account(ann, 0), account(ann, 1), new BigDecimal("40.00"));

        assertBalance("60.00", ann, 0);
        assertBalance("40.00", ann, 1);
        assertEquals("Personal to Savings", bank.transactions(ann).get(0).party());
        assertEquals(0, bank.monthTotals(ann).out().signum());
    }

    @Test
    void onlyAdministratorsManageCustomers() {
        assertThrows(BankException.class, () -> bank.clients(ann));
        assertThrows(BankException.class, () -> bank.deposit(ann, account(ann, 0), BigDecimal.TEN));
        assertThrows(BankException.class, () -> bank.payOut(ann, account(ann, 0), BigDecimal.TEN));
        assertThrows(BankException.class, () -> bank.setFrozen(ann, account(ann, 0), false));
        assertThrows(BankException.class, () -> bank.openAccount(ann, ann, Account.Type.BUSINESS));
        assertThrows(BankException.class, () -> bank.resetPassword(ann, ben, "new password"));
        assertThrows(BankException.class, () -> bank.createCustomer(ann, "A", "B", "@someone", "password",
                List.of(Account.Type.PERSONAL)));
        assertTrue(bank.clients(admin).stream().anyMatch(client -> client.user().equals(ann)));
    }

    @Test
    void signInNeedsTheRightPasswordAndRole() {
        assertTrue(bank.signIn(ann.payeeAddress(), "password", Role.CUSTOMER).isPresent());
        assertFalse(bank.signIn(ann.payeeAddress(), "passwore", Role.CUSTOMER).isPresent());
        assertFalse(bank.signIn(ann.payeeAddress(), "password", Role.ADMINISTRATOR).isPresent());
    }

    @Test
    void wrongPasswordsLockSignInUntilTheBankResetsIt() {
        for (int i = 0; i < Bank.ALLOWED_FAILURES; i++) {
            assertFalse(bank.signIn(ann.payeeAddress(), "wrong", Role.CUSTOMER).isPresent());
        }
        assertThrows(BankException.class, () -> bank.signIn(ann.payeeAddress(), "password", Role.CUSTOMER));

        bank.resetPassword(admin, ann, "new password");
        assertTrue(bank.signIn(ann.payeeAddress(), "new password", Role.CUSTOMER).isPresent());
    }

    @Test
    void moneyCannotLeaveAFrozenAccount() {
        bank.setFrozen(admin, account(ann, 0), true);
        BigDecimal ten = new BigDecimal("10.00");

        assertThrows(BankException.class, () -> bank.send(ann, account(ann, 0), ben.payeeAddress(), ten, "", Category.OTHER));
        assertThrows(BankException.class, () -> bank.moveBetweenOwn(ann, account(ann, 0), account(ann, 1), ten));
        assertThrows(BankException.class, () -> bank.payOut(admin, account(ann, 0), ten));
        bank.deposit(admin, account(ann, 0), ten);
        assertBalance("110.00", ann, 0);

        bank.setFrozen(admin, account(ann, 0), false);
        bank.payOut(admin, account(ann, 0), ten);
        assertBalance("100.00", ann, 0);
        assertEquals("Cash paid out", bank.transactions(ann).get(0).party());
    }

    @Test
    void theBankOpensEachKindOfAccountOnce() {
        bank.openAccount(admin, ben, Account.Type.SAVINGS);
        bank.openAccount(admin, ben, Account.Type.SAVINGS);
        assertEquals(2, bank.accounts(ben).size());
    }

    @Test
    void changingThePasswordNeedsTheCurrentOne() {
        assertThrows(BankException.class, () -> bank.changePassword(ann, "wrong", "new password"));
        bank.changePassword(ann, "password", "new password");
        assertTrue(bank.signIn(ann.payeeAddress(), "new password", Role.CUSTOMER).isPresent());
        assertFalse(bank.signIn(ann.payeeAddress(), "password", Role.CUSTOMER).isPresent());
    }

    @Test
    void payeeAddressesAreUnique() {
        assertThrows(BankException.class, () -> bank.createCustomer(admin, "A", "B", ann.payeeAddress(), "password",
                List.of(Account.Type.PERSONAL)));
        assertThrows(BankException.class, () -> bank.createCustomer(admin, "A", "B", "@no spaces", "password",
                List.of(Account.Type.PERSONAL)));
    }

    @Test
    void amountsAreReadStrictly() {
        assertEquals(new BigDecimal("250.50"), Money.parse(" 250.5 "));
        assertEquals("$1,250.00", Money.format(new BigDecimal("1250")));
        for (String bad : List.of("", "0", "0.00", "-5", "12,50", "1.005", "1e5", "ten")) {
            assertThrows(BankException.class, () -> Money.parse(bad), bad);
        }
    }

    private static User customer(Account.Type... types) {
        String address = "@c" + UUID.randomUUID().toString().substring(0, 8);
        bank.createCustomer(admin, "Test", address.substring(1), address, "password", List.of(types));
        return bank.signIn(address, "password", Role.CUSTOMER).orElseThrow();
    }

    private static Account account(User owner, int index) {
        return bank.accounts(owner).get(index);
    }

    private static void assertBalance(String expected, User owner, int index) {
        assertEquals(new BigDecimal(expected), account(owner, index).balance());
    }
}
