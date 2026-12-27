package org.example.nuro.Models;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.example.nuro.Models.Database.prepare;

/** The whole bank at a glance, for administrators. */
public final class BankReport {

    public record Summary(BigDecimal held, BigDecimal inGoals, int clients, int lockedOut) {
    }

    public record Week(LocalDate monday, BigDecimal amount) {
    }

    public record FrozenAccount(String owner, String address, Account account) {
    }

    public record Activity(OffsetDateTime at, String from, String to, String note, BigDecimal amount) {
    }

    private final Database database;

    BankReport(Database database) {
        this.database = database;
    }

    public Summary summary(User administrator) {
        Bank.requireAdministrator(administrator);
        return database.transaction(connection -> {
            try (PreparedStatement query = prepare(connection, """
                    SELECT (SELECT coalesce(sum(balance), 0) FROM accounts) AS in_accounts,
                           (SELECT coalesce(sum(saved), 0) FROM goals) AS in_goals,
                           (SELECT count(*) FROM users WHERE role = 'CUSTOMER') AS clients,
                           (SELECT count(*) FROM users WHERE locked_until > now()) AS locked_out""");
                 ResultSet row = query.executeQuery()) {
                row.next();
                BigDecimal inGoals = row.getBigDecimal("in_goals");
                return new Summary(row.getBigDecimal("in_accounts").add(inGoals), inGoals, row.getInt("clients"),
                        row.getInt("locked_out"));
            }
        });
    }

    /** Payments between people and cash at the desk, for this week and the seven before it. */
    public List<Week> weeks(User administrator) {
        Bank.requireAdministrator(administrator);
        return database.transaction(connection -> {
            List<Week> weeks = new ArrayList<>();
            try (PreparedStatement query = prepare(connection, """
                    SELECT w::date AS monday, coalesce(sum(t.amount), 0) AS total
                    FROM generate_series(date_trunc('week', now()) - interval '7 weeks',
                                         date_trunc('week', now()), interval '1 week') w
                    LEFT JOIN (
                        SELECT t.created_at, t.amount
                        FROM transactions t
                        LEFT JOIN accounts f ON f.id = t.from_account
                        LEFT JOIN accounts d ON d.id = t.to_account
                        WHERE f.owner_id IS DISTINCT FROM d.owner_id AND t.goal_id IS NULL
                    ) t ON date_trunc('week', t.created_at) = w
                    GROUP BY w ORDER BY w""");
                 ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    weeks.add(new Week(row.getObject("monday", LocalDate.class), row.getBigDecimal("total")));
                }
            }
            return weeks;
        });
    }

    public List<FrozenAccount> frozen(User administrator) {
        Bank.requireAdministrator(administrator);
        return database.transaction(connection -> {
            List<FrozenAccount> frozen = new ArrayList<>();
            try (PreparedStatement query = prepare(connection, """
                    SELECT a.id, a.type, a.balance, u.first_name || ' ' || u.last_name AS owner, u.payee_address
                    FROM accounts a JOIN users u ON u.id = a.owner_id
                    WHERE a.frozen ORDER BY u.last_name, u.first_name, a.id""");
                 ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    frozen.add(new FrozenAccount(row.getString("owner"), row.getString("payee_address"),
                            new Account(row.getLong("id"), Account.Type.valueOf(row.getString("type")),
                                    row.getBigDecimal("balance"), true)));
                }
            }
            return frozen;
        });
    }

    // shortcut: the newest 500 movements, page through them once the bank is busier
    public List<Activity> activity(User administrator) {
        Bank.requireAdministrator(administrator);
        return database.transaction(connection -> {
            List<Activity> activity = new ArrayList<>();
            try (PreparedStatement query = prepare(connection, """
                    SELECT t.created_at, t.amount,
                           CASE WHEN t.note = '' AND f.owner_id = d.owner_id THEN 'Own accounts'
                                ELSE t.note END AS note,
                           coalesce(fu.first_name || ' ' || fu.last_name, g.name, 'Cash') AS money_from,
                           coalesce(du.first_name || ' ' || du.last_name, g.name, 'Cash') AS money_to
                    FROM transactions t
                    LEFT JOIN goals g ON g.id = t.goal_id
                    LEFT JOIN accounts f ON f.id = t.from_account
                    LEFT JOIN users fu ON fu.id = f.owner_id
                    LEFT JOIN accounts d ON d.id = t.to_account
                    LEFT JOIN users du ON du.id = d.owner_id
                    ORDER BY t.created_at DESC, t.id DESC
                    LIMIT 500""");
                 ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    activity.add(new Activity(row.getObject("created_at", OffsetDateTime.class),
                            row.getString("money_from"), row.getString("money_to"), row.getString("note"),
                            row.getBigDecimal("amount")));
                }
            }
            return activity;
        });
    }
}
