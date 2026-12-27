package org.example.nuro.Models;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Everything NURO can do with customers and their money. Calls block, so keep them off the UI thread. */
public final class Bank {

    public static final int MIN_PASSWORD_LENGTH = 8;
    private static final String UNIQUE_VIOLATION = "23505";

    public record MonthTotals(BigDecimal in, BigDecimal out) {
    }

    private final Database database;

    Bank(Database database) {
        this.database = database;
    }

    public Optional<User> signIn(String payeeAddress, String password, Role role) {
        return database.transaction(connection -> {
            try (PreparedStatement query = prepare(connection,
                    "SELECT * FROM users WHERE payee_address = ? AND role = ?", normalise(payeeAddress), role.name());
                 ResultSet row = query.executeQuery()) {
                return row.next() && Passwords.matches(password, row.getString("password_hash"))
                        ? Optional.of(user(row)) : Optional.empty();
            }
        });
    }

    public void changePassword(User user, String current, String next) {
        requireStrong(next);
        database.transaction(connection -> {
            try (PreparedStatement query = prepare(connection,
                    "SELECT password_hash FROM users WHERE id = ? FOR UPDATE", user.id());
                 ResultSet row = query.executeQuery()) {
                if (!row.next() || !Passwords.matches(current, row.getString(1))) {
                    throw new BankException("Your current password is not right");
                }
            }
            return update(connection, "UPDATE users SET password_hash = ? WHERE id = ?",
                    Passwords.hash(next), user.id());
        });
    }

    public List<Account> accounts(User owner) {
        return database.transaction(connection -> {
            List<Account> accounts = new ArrayList<>();
            try (PreparedStatement query = prepare(connection,
                    "SELECT id, type, balance FROM accounts WHERE owner_id = ? ORDER BY id", owner.id());
                 ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    accounts.add(new Account(row.getLong("id"), Account.Type.valueOf(row.getString("type")),
                            row.getBigDecimal("balance")));
                }
            }
            return accounts;
        });
    }

    // shortcut: the newest 500 lines only, page through them once a customer has more
    public List<Transaction> transactions(User owner) {
        return database.transaction(connection -> {
            List<Transaction> transactions = new ArrayList<>();
            try (PreparedStatement query = prepare(connection, """
                    SELECT t.created_at, t.amount, t.note,
                           f.type AS from_type, f.owner_id AS from_owner, fu.first_name || ' ' || fu.last_name AS from_name,
                           d.type AS to_type, d.owner_id AS to_owner, du.first_name || ' ' || du.last_name AS to_name
                    FROM transactions t
                    JOIN accounts d ON d.id = t.to_account
                    JOIN users du ON du.id = d.owner_id
                    LEFT JOIN accounts f ON f.id = t.from_account
                    LEFT JOIN users fu ON fu.id = f.owner_id
                    WHERE ? IN (f.owner_id, d.owner_id)
                    ORDER BY t.created_at DESC, t.id DESC
                    LIMIT 500""", owner.id());
                 ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    transactions.add(transaction(row, owner));
                }
            }
            return transactions;
        });
    }

    private static Transaction transaction(ResultSet row, User owner) throws SQLException {
        boolean sent = row.getLong("from_owner") == owner.id();
        boolean received = row.getLong("to_owner") == owner.id();
        Transaction.Direction direction;
        String party;
        if (sent && received) {
            direction = Transaction.Direction.BETWEEN_OWN;
            party = Account.Type.valueOf(row.getString("from_type")) + " to "
                    + Account.Type.valueOf(row.getString("to_type"));
        } else if (sent) {
            direction = Transaction.Direction.OUT;
            party = row.getString("to_name");
        } else {
            direction = Transaction.Direction.IN;
            party = row.getString("from_name") == null ? "Cash deposit" : row.getString("from_name");
        }
        return new Transaction(row.getObject("created_at", OffsetDateTime.class), party, row.getString("note"),
                direction, row.getBigDecimal("amount"));
    }

    /** Money in and out this calendar month, leaving out moves between the customer's own accounts. */
    public MonthTotals monthTotals(User owner) {
        return database.transaction(connection -> {
            try (PreparedStatement query = prepare(connection, """
                    SELECT coalesce(sum(t.amount) FILTER (WHERE d.owner_id = ?), 0),
                           coalesce(sum(t.amount) FILTER (WHERE f.owner_id = ?), 0)
                    FROM transactions t
                    JOIN accounts d ON d.id = t.to_account
                    LEFT JOIN accounts f ON f.id = t.from_account
                    WHERE t.created_at >= date_trunc('month', now())
                      AND ? IN (f.owner_id, d.owner_id)
                      AND f.owner_id IS DISTINCT FROM d.owner_id""", owner.id(), owner.id(), owner.id());
                 ResultSet row = query.executeQuery()) {
                row.next();
                return new MonthTotals(row.getBigDecimal(1), row.getBigDecimal(2));
            }
        });
    }

    /** Pays another customer; the money lands in the first account they opened. */
    public void send(User sender, Account from, String payeeAddress, BigDecimal amount, String note) {
        String payee = normalise(payeeAddress);
        if (payee.equals(sender.payeeAddress())) {
            throw new BankException("That is your own address. Use Accounts to move money between your accounts");
        }
        database.transaction(connection -> {
            try (PreparedStatement query = prepare(connection, """
                    SELECT a.id FROM accounts a JOIN users u ON u.id = a.owner_id
                    WHERE u.payee_address = ? ORDER BY a.id LIMIT 1""", payee);
                 ResultSet row = query.executeQuery()) {
                if (!row.next()) {
                    throw new BankException("No customer uses " + payee + ". Check the address and try again");
                }
                return move(connection, sender, from.id(), row.getLong(1), amount, note);
            }
        });
    }

    public void moveBetweenOwn(User owner, Account from, Account to, BigDecimal amount) {
        if (from.id() == to.id()) {
            throw new BankException("Choose two different accounts");
        }
        database.transaction(connection -> {
            try (PreparedStatement query = prepare(connection,
                    "SELECT 1 FROM accounts WHERE id = ? AND owner_id = ?", to.id(), owner.id());
                 ResultSet row = query.executeQuery()) {
                if (!row.next()) {
                    throw new BankException("That account is not yours");
                }
            }
            return move(connection, owner, from.id(), to.id(), amount, "");
        });
    }

    private static int move(Connection connection, User owner, long from, long to, BigDecimal amount, String note)
            throws SQLException {
        BigDecimal available = null;
        // Locking both rows in id order stops double spending, and two opposite payments from deadlocking.
        try (PreparedStatement query = prepare(connection,
                "SELECT id, owner_id, balance FROM accounts WHERE id IN (?, ?) ORDER BY id FOR UPDATE", from, to);
             ResultSet row = query.executeQuery()) {
            while (row.next()) {
                if (row.getLong("id") == from && row.getLong("owner_id") == owner.id()) {
                    available = row.getBigDecimal("balance");
                }
            }
        }
        if (available == null) {
            throw new BankException("That account is not yours");
        }
        if (available.compareTo(amount) < 0) {
            throw new BankException("Not enough money: this account holds " + Money.format(available));
        }
        update(connection, "UPDATE accounts SET balance = balance - ? WHERE id = ?", amount, from);
        update(connection, "UPDATE accounts SET balance = balance + ? WHERE id = ?", amount, to);
        return update(connection, "INSERT INTO transactions (from_account, to_account, amount, note) VALUES (?, ?, ?, ?)",
                from, to, amount, note.strip());
    }

    public void deposit(User administrator, Account to, BigDecimal amount) {
        requireAdministrator(administrator);
        database.transaction(connection -> {
            update(connection, "UPDATE accounts SET balance = balance + ? WHERE id = ?", amount, to.id());
            return update(connection, "INSERT INTO transactions (to_account, amount) VALUES (?, ?)", to.id(), amount);
        });
    }

    public List<Client> clients(User administrator) {
        requireAdministrator(administrator);
        return database.transaction(connection -> {
            Map<User, List<Account>> clients = new LinkedHashMap<>();
            try (PreparedStatement query = prepare(connection, """
                    SELECT u.*, a.id AS account_id, a.type, a.balance
                    FROM users u JOIN accounts a ON a.owner_id = u.id
                    WHERE u.role = 'CUSTOMER'
                    ORDER BY u.last_name, u.first_name, u.id, a.id""");
                 ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    clients.computeIfAbsent(user(row), user -> new ArrayList<>()).add(new Account(
                            row.getLong("account_id"), Account.Type.valueOf(row.getString("type")),
                            row.getBigDecimal("balance")));
                }
            }
            return clients.entrySet().stream().map(entry -> new Client(entry.getKey(), entry.getValue())).toList();
        });
    }

    public void createCustomer(User administrator, String firstName, String lastName, String payeeAddress,
                               String password, Collection<Account.Type> accounts) {
        requireAdministrator(administrator);
        if (accounts.isEmpty()) {
            throw new BankException("Open at least one account for the customer");
        }
        createUser(firstName, lastName, payeeAddress, password, Role.CUSTOMER, accounts);
    }

    boolean hasNoUsers() {
        return database.transaction(connection -> {
            try (PreparedStatement query = prepare(connection, "SELECT 1 FROM users LIMIT 1");
                 ResultSet row = query.executeQuery()) {
                return !row.next();
            }
        });
    }

    void createUser(String firstName, String lastName, String payeeAddress, String password, Role role,
                    Collection<Account.Type> accounts) {
        String address = normalise(payeeAddress);
        if (firstName.isBlank() || lastName.isBlank()) {
            throw new BankException("Enter a first and a last name");
        }
        if (!address.matches("@[a-z0-9._]{3,30}")) {
            throw new BankException("A payee address is 3 to 30 letters, digits, dots or underscores, like @amina");
        }
        requireStrong(password);
        database.transaction(connection -> {
            try (PreparedStatement insert = prepare(connection, """
                    INSERT INTO users (payee_address, first_name, last_name, password_hash, role)
                    VALUES (?, ?, ?, ?, ?) RETURNING id""",
                    address, firstName.strip(), lastName.strip(), Passwords.hash(password), role.name());
                 ResultSet row = insert.executeQuery()) {
                row.next();
                for (Account.Type type : accounts) {
                    update(connection, "INSERT INTO accounts (owner_id, type) VALUES (?, ?)", row.getLong(1), type.name());
                }
                return null;
            } catch (SQLException e) {
                if (UNIQUE_VIOLATION.equals(e.getSQLState())) {
                    throw new BankException(address + " is already taken. Choose another address");
                }
                throw e;
            }
        });
    }

    private static void requireAdministrator(User user) {
        if (user.role() != Role.ADMINISTRATOR) {
            throw new BankException("Only an administrator can do that");
        }
    }

    private static void requireStrong(String password) {
        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw new BankException("Use at least " + MIN_PASSWORD_LENGTH + " characters for the password");
        }
    }

    /** People leave out the @ or type capitals; both still mean the same address. */
    private static String normalise(String payeeAddress) {
        String address = payeeAddress.strip().toLowerCase(Locale.ROOT);
        return address.startsWith("@") ? address : "@" + address;
    }

    private static User user(ResultSet row) throws SQLException {
        return new User(row.getLong("id"), row.getString("payee_address"), row.getString("first_name"),
                row.getString("last_name"), Role.valueOf(row.getString("role")));
    }

    private static int update(Connection connection, String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = prepare(connection, sql, values)) {
            return statement.executeUpdate();
        }
    }

    private static PreparedStatement prepare(Connection connection, String sql, Object... values) throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        for (int i = 0; i < values.length; i++) {
            statement.setObject(i + 1, values[i]);
        }
        return statement;
    }
}
