package org.example.nuro.Models;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import static org.example.nuro.Models.Database.prepare;

/** Where a customer's money came from and went, over this month and the five before it. */
public final class Insights {

    public record Month(YearMonth month, BigDecimal in, BigDecimal out) {
    }

    public record Spending(Category category, BigDecimal amount) {
    }

    public record Payee(String name, String address, BigDecimal amount) {
    }

    /** Payments that left the customer: not moves between their accounts, and not money put in a goal. */
    private static final String SPENT = """
            FROM transactions t
            JOIN accounts f ON f.id = t.from_account
            LEFT JOIN accounts d ON d.id = t.to_account
            LEFT JOIN users u ON u.id = d.owner_id
            WHERE f.owner_id = ? AND d.owner_id IS DISTINCT FROM f.owner_id AND t.goal_id IS NULL
              AND t.created_at >= date_trunc('month', now()) - interval '5 months'
            """;

    private final Database database;

    Insights(Database database) {
        this.database = database;
    }

    /** Always six months, oldest first; quiet months are zero. */
    public List<Month> months(User owner) {
        return database.transaction(connection -> {
            List<Month> months = new ArrayList<>();
            try (PreparedStatement query = prepare(connection, """
                    SELECT m::date AS month,
                           coalesce(sum(t.amount) FILTER (WHERE t.receiver = ?), 0) AS money_in,
                           coalesce(sum(t.amount) FILTER (WHERE t.sender = ?), 0) AS money_out
                    FROM generate_series(date_trunc('month', now()) - interval '5 months',
                                         date_trunc('month', now()), interval '1 month') m
                    LEFT JOIN (
                        SELECT t.created_at, t.amount, f.owner_id AS sender, d.owner_id AS receiver
                        FROM transactions t
                        LEFT JOIN accounts f ON f.id = t.from_account
                        LEFT JOIN accounts d ON d.id = t.to_account
                        WHERE ? IN (f.owner_id, d.owner_id) AND f.owner_id IS DISTINCT FROM d.owner_id
                          AND t.goal_id IS NULL
                    ) t ON date_trunc('month', t.created_at) = m
                    GROUP BY m ORDER BY m""", owner.id(), owner.id(), owner.id());
                 ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    months.add(new Month(YearMonth.from(row.getObject("month", LocalDate.class)),
                            row.getBigDecimal("money_in"), row.getBigDecimal("money_out")));
                }
            }
            return months;
        });
    }

    public List<Spending> spending(User owner) {
        return database.transaction(connection -> {
            List<Spending> spending = new ArrayList<>();
            try (PreparedStatement query = prepare(connection,
                    "SELECT t.category, sum(t.amount) AS total " + SPENT + "GROUP BY t.category ORDER BY total DESC",
                    owner.id());
                 ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    spending.add(new Spending(Category.valueOf(row.getString("category")), row.getBigDecimal("total")));
                }
            }
            return spending;
        });
    }

    /** The people paid the most, biggest first. */
    public List<Payee> topPayees(User owner) {
        return database.transaction(connection -> {
            List<Payee> payees = new ArrayList<>();
            try (PreparedStatement query = prepare(connection,
                    "SELECT u.first_name || ' ' || u.last_name AS name, u.payee_address, sum(t.amount) AS total " + SPENT
                            + "AND u.id IS NOT NULL GROUP BY u.id ORDER BY total DESC, u.id LIMIT 5", owner.id());
                 ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    payees.add(new Payee(row.getString("name"), row.getString("payee_address"), row.getBigDecimal("total")));
                }
            }
            return payees;
        });
    }
}
