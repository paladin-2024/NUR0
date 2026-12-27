package org.example.nuro.Models;

import java.math.BigDecimal;
import java.util.List;

public record Client(User user, List<Account> accounts) {

    public BigDecimal total() {
        return accounts.stream().map(Account::balance).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public String toString() {
        return user.fullName() + "  " + user.payeeAddress();
    }
}
