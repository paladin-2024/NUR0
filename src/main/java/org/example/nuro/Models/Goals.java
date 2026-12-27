package org.example.nuro.Models;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.example.nuro.Models.Database.prepare;
import static org.example.nuro.Models.Database.update;

/** Money a customer puts aside for something, kept out of the account it came from. */
public final class Goals {

    private final Database database;

    Goals(Database database) {
        this.database = database;
    }

    public List<Goal> list(User owner) {
        return database.transaction(connection -> {
            List<Goal> goals = new ArrayList<>();
            try (PreparedStatement query = prepare(connection,
                    "SELECT * FROM goals WHERE owner_id = ? AND NOT closed ORDER BY id", owner.id());
                 ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    goals.add(new Goal(row.getLong("id"), row.getString("name"), row.getBigDecimal("target"),
                            row.getBigDecimal("saved")));
                }
            }
            return goals;
        });
    }

    public void create(User owner, String name, BigDecimal target) {
        if (name.isBlank()) {
            throw new BankException("Name what you are saving for");
        }
        database.transaction(connection -> update(connection,
                "INSERT INTO goals (owner_id, name, target) VALUES (?, ?, ?)", owner.id(), name.strip(), target));
    }

    public void putAside(User owner, Goal goal, Account from, BigDecimal amount) {
        database.transaction(connection -> {
            lockSaved(connection, owner, goal);
            Bank.requireOwner(connection, owner, from.id());
            Bank.take(connection, from.id(), amount);
            update(connection, "UPDATE goals SET saved = saved + ? WHERE id = ?", amount, goal.id());
            return update(connection, "INSERT INTO transactions (from_account, amount, goal_id) VALUES (?, ?, ?)",
                    from.id(), amount, goal.id());
        });
    }

    public void takeBack(User owner, Goal goal, Account to, BigDecimal amount) {
        database.transaction(connection -> {
            BigDecimal saved = lockSaved(connection, owner, goal);
            if (saved.compareTo(amount) < 0) {
                throw new BankException(goal.name() + " holds " + Money.format(saved) + ", so you can take back up to that");
            }
            return giveBack(connection, owner, goal, to, amount);
        });
    }

    /** Ends the goal and returns whatever is in it. */
    public void close(User owner, Goal goal, Account to) {
        database.transaction(connection -> {
            BigDecimal saved = lockSaved(connection, owner, goal);
            if (saved.signum() > 0) {
                giveBack(connection, owner, goal, to, saved);
            }
            return update(connection, "UPDATE goals SET closed = true WHERE id = ?", goal.id());
        });
    }

    private static int giveBack(Connection connection, User owner, Goal goal, Account to, BigDecimal amount)
            throws SQLException {
        Bank.requireOwner(connection, owner, to.id());
        update(connection, "UPDATE goals SET saved = saved - ? WHERE id = ?", amount, goal.id());
        update(connection, "UPDATE accounts SET balance = balance + ? WHERE id = ?", amount, to.id());
        return update(connection, "INSERT INTO transactions (to_account, amount, goal_id) VALUES (?, ?, ?)",
                to.id(), amount, goal.id());
    }

    private static BigDecimal lockSaved(Connection connection, User owner, Goal goal) throws SQLException {
        try (PreparedStatement query = prepare(connection,
                "SELECT saved FROM goals WHERE id = ? AND owner_id = ? AND NOT closed FOR UPDATE", goal.id(), owner.id());
             ResultSet row = query.executeQuery()) {
            if (!row.next()) {
                throw new BankException("That goal is closed or not yours");
            }
            return row.getBigDecimal(1);
        }
    }
}
