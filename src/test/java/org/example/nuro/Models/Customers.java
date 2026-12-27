package org.example.nuro.Models;

import java.math.BigDecimal;
import java.util.List;

/** An administrator, Ann with 100.00 and Ben with nothing: enough people for most tests. */
final class Customers {

    final Bank bank;
    final User admin;
    final User ann;
    final User ben;

    Customers(Database database) {
        bank = new Bank(database);
        bank.createUser("Ada", "Min", "@admin", "password", Role.ADMINISTRATOR, List.of());
        admin = bank.signIn("@admin", "password", Role.ADMINISTRATOR).orElseThrow();
        ann = add("Ann");
        ben = add("Ben");
        bank.deposit(admin, account(ann), new BigDecimal("100.00"));
    }

    private User add(String name) {
        bank.createCustomer(admin, name, "Test", "@" + name, "password", List.of(Account.Type.PERSONAL));
        return bank.signIn(name, "password", Role.CUSTOMER).orElseThrow();
    }

    Account account(User owner) {
        return bank.accounts(owner).get(0);
    }
}
