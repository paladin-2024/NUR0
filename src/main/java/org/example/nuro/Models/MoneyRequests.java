package org.example.nuro.Models;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import static org.example.nuro.Models.Database.prepare;
import static org.example.nuro.Models.Database.update;

/** Asking another customer for money, and answering when somebody asks you. */
public final class MoneyRequests {

    private final Database database;

    MoneyRequests(Database database) {
        this.database = database;
    }

    /** The newest 100 requests this customer sent or received, the ones still waiting first. */
    public List<MoneyRequest> list(User user) {
        return database.transaction(connection -> {
            List<MoneyRequest> requests = new ArrayList<>();
            try (PreparedStatement query = prepare(connection, """
                    SELECT r.*, u.first_name || ' ' || u.last_name AS other_name, u.payee_address
                    FROM money_requests r
                    JOIN users u ON u.id = CASE WHEN r.requester_id = ? THEN r.payer_id ELSE r.requester_id END
                    WHERE ? IN (r.requester_id, r.payer_id)
                    ORDER BY r.status = 'WAITING' DESC, r.created_at DESC, r.id DESC
                    LIMIT 100""", user.id(), user.id());
                 ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    requests.add(new MoneyRequest(row.getLong("id"), row.getLong("requester_id") == user.id(),
                            row.getString("other_name"), row.getString("payee_address"), row.getBigDecimal("amount"),
                            row.getString("note"), MoneyRequest.Status.valueOf(row.getString("status"))));
                }
            }
            return requests;
        });
    }

    public void ask(User requester, String payeeAddress, BigDecimal amount, String note) {
        String payer = Bank.normalise(payeeAddress);
        if (payer.equals(requester.payeeAddress())) {
            throw new BankException("That is your own address. Enter the person who should pay you");
        }
        database.transaction(connection -> {
            int added = update(connection, """
                    INSERT INTO money_requests (requester_id, payer_id, amount, note)
                    SELECT ?, id, ?, ? FROM users WHERE payee_address = ? AND role = 'CUSTOMER'""",
                    requester.id(), amount, note.strip(), payer);
            if (added == 0) {
                throw Bank.unknownPayee(payer);
            }
            return added;
        });
    }

    public void pay(User payer, MoneyRequest request, Account from) {
        database.transaction(connection -> {
            // Locked first, so pressing Pay twice cannot pay twice.
            try (PreparedStatement query = prepare(connection, """
                    SELECT requester_id, amount, note FROM money_requests
                    WHERE id = ? AND payer_id = ? AND status = 'WAITING' FOR UPDATE""", request.id(), payer.id());
                 ResultSet row = query.executeQuery()) {
                if (!row.next()) {
                    throw answered();
                }
                Bank.move(connection, payer, from.id(), Bank.firstAccount(connection, row.getLong("requester_id")),
                        row.getBigDecimal("amount"), row.getString("note"), Category.OTHER);
            }
            return update(connection, "UPDATE money_requests SET status = 'PAID' WHERE id = ?", request.id());
        });
    }

    public void decline(User payer, MoneyRequest request) {
        close("UPDATE money_requests SET status = 'DECLINED' WHERE id = ? AND payer_id = ? AND status = 'WAITING'",
                payer, request);
    }

    public void withdraw(User requester, MoneyRequest request) {
        close("UPDATE money_requests SET status = 'WITHDRAWN' WHERE id = ? AND requester_id = ? AND status = 'WAITING'",
                requester, request);
    }

    private void close(String sql, User user, MoneyRequest request) {
        database.transaction(connection -> {
            if (update(connection, sql, request.id(), user.id()) == 0) {
                throw answered();
            }
            return null;
        });
    }

    private static BankException answered() {
        return new BankException("That request has already been answered or withdrawn");
    }
}
