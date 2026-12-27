package org.example.nuro.Models;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.example.nuro.Models.Database.prepare;
import static org.example.nuro.Models.Database.update;

/** Payments that repeat every week or month. */
public final class StandingOrders {

    private final Database database;

    StandingOrders(Database database) {
        this.database = database;
    }

    public List<StandingOrder> list(User owner) {
        return database.transaction(connection -> {
            List<StandingOrder> orders = new ArrayList<>();
            try (PreparedStatement query = prepare(connection, """
                    SELECT s.*, a.type, u.first_name || ' ' || u.last_name AS payee_name
                    FROM standing_orders s
                    JOIN accounts a ON a.id = s.from_account
                    JOIN users u ON u.id = s.payee_id
                    WHERE a.owner_id = ? AND NOT s.cancelled
                    ORDER BY s.next_on, s.id""", owner.id());
                 ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    orders.add(new StandingOrder(row.getLong("id"), row.getString("payee_name"),
                            Account.Type.valueOf(row.getString("type")), row.getBigDecimal("amount"),
                            row.getString("note"), StandingOrder.Every.valueOf(row.getString("every")),
                            row.getObject("next_on", LocalDate.class), row.getString("last_problem")));
                }
            }
            return orders;
        });
    }

    public void create(User owner, Account from, String payeeAddress, BigDecimal amount, String note,
                       StandingOrder.Every every, LocalDate firstOn, LocalDate today) {
        String payee = Bank.normalise(payeeAddress);
        if (payee.equals(owner.payeeAddress())) {
            throw new BankException("That is your own address. Enter the person to pay");
        }
        if (firstOn == null || firstOn.isBefore(today)) {
            throw new BankException("Choose today or a later day for the first payment");
        }
        database.transaction(connection -> {
            Bank.requireOwner(connection, owner, from.id());
            int added = update(connection, """
                    INSERT INTO standing_orders (from_account, payee_id, amount, note, every, first_on, next_on)
                    SELECT ?, id, ?, ?, ?, ?, ? FROM users WHERE payee_address = ? AND role = 'CUSTOMER'""",
                    from.id(), amount, note.strip(), every.name(), firstOn, firstOn, payee);
            if (added == 0) {
                throw Bank.unknownPayee(payee);
            }
            return added;
        });
    }

    public void cancel(User owner, StandingOrder order) {
        database.transaction(connection -> update(connection, """
                UPDATE standing_orders SET cancelled = true
                WHERE id = ? AND from_account IN (SELECT id FROM accounts WHERE owner_id = ?)""",
                order.id(), owner.id()));
    }

    /** Pays everything that is due, once for each date that was missed while nobody was signed in. */
    // shortcut: runs when somebody signs in, move it to a scheduled job once payments must leave on time
    public void runDue(LocalDate today) {
        while (runNext(today)) { }
    }

    private boolean runNext(LocalDate today) {
        return database.transaction(connection -> {
            // The payment and the next date are saved together, and other copies of the app skip a locked order.
            try (PreparedStatement query = prepare(connection, """
                    SELECT s.*, u.id AS owner_id, u.payee_address, u.first_name, u.last_name, u.role
                    FROM standing_orders s
                    JOIN accounts a ON a.id = s.from_account
                    JOIN users u ON u.id = a.owner_id
                    WHERE NOT s.cancelled AND s.next_on <= ?
                    ORDER BY s.next_on, s.id
                    LIMIT 1 FOR UPDATE OF s SKIP LOCKED""", today);
                 ResultSet row = query.executeQuery()) {
                if (!row.next()) {
                    return false;
                }
                User owner = new User(row.getLong("owner_id"), row.getString("payee_address"),
                        row.getString("first_name"), row.getString("last_name"), Role.valueOf(row.getString("role")));
                String problem = null;
                Savepoint beforePayment = connection.setSavepoint();
                try {
                    Bank.move(connection, owner, row.getLong("from_account"),
                            Bank.firstAccount(connection, row.getLong("payee_id")), row.getBigDecimal("amount"),
                            row.getString("note"), Category.OTHER);
                } catch (BankException refused) { // Thrown before anything is written, so the order can still move on.
                    problem = refused.getMessage();
                } catch (SQLException e) {
                    if (!Database.isTooMuch(e)) {
                        throw e;
                    }
                    connection.rollback(beforePayment);
                    problem = Database.TOO_MUCH;
                }
                int runs = row.getInt("runs") + 1;
                LocalDate next = StandingOrder.Every.valueOf(row.getString("every"))
                        .after(row.getObject("first_on", LocalDate.class), runs);
                update(connection, "UPDATE standing_orders SET runs = ?, next_on = ?, last_problem = ? WHERE id = ?",
                        runs, next, problem, row.getLong("id"));
                return true;
            }
        });
    }
}
