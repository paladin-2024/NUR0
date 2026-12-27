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

import static org.example.nuro.Models.Database.prepare;
import static org.example.nuro.Models.Database.update;

/** Everything NURO can do with customers and their money. Calls block, so keep them off the UI thread. */
public final class Bank {

    public static final int MIN_PASSWORD_LENGTH = 8;
    static final int ALLOWED_FAILURES = 5;
    private static final String UNIQUE_VIOLATION = "23505";

    public record MonthTotals(BigDecimal in, BigDecimal out) {
    }

    private final Database database;

    Bank(Database database) {
        this.database = database;
    }

    /** Five wrong passwords in a row lock the user out for 15 minutes. */
    public Optional<User> signIn(String payeeAddress, String password, Role role) {
        return database.transaction(connection -> {
            try (PreparedStatement query = prepare(connection, """
                    SELECT *, coalesce(locked_until > now(), false) AS locked
                    FROM users WHERE payee_address = ? AND role = ? FOR UPDATE""",
                    normalise(payeeAddress), role.name());
                 ResultSet row = query.executeQuery()) {
                if (!row.next()) {
                    return Optional.empty();
                }
                if (row.getBoolean("locked")) {
                    throw new BankException("Too many wrong passwords. Wait 15 minutes, or ask the bank to reset yours");
                }
                User user = user(row);
                if (Passwords.matches(password, row.getString("password_hash"))) {
                    update(connection, "UPDATE users SET failed_sign_ins = 0 WHERE id = ?", user.id());
                    return Optional.of(user);
                }
                boolean lock = row.getInt("failed_sign_ins") + 1 >= ALLOWED_FAILURES;
                update(connection, lock
                        ? "UPDATE users SET failed_sign_ins = 0, locked_until = now() + interval '15 minutes' WHERE id = ?"
                        : "UPDATE users SET failed_sign_ins = failed_sign_ins + 1 WHERE id = ?", user.id());
                return Optional.empty();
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
                    "SELECT id, type, balance, frozen FROM accounts WHERE owner_id = ? ORDER BY id", owner.id());
                 ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    accounts.add(new Account(row.getLong("id"), Account.Type.valueOf(row.getString("type")),
                            row.getBigDecimal("balance"), row.getBoolean("frozen")));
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
                    SELECT t.created_at, t.amount, t.note, t.category, g.name AS goal,
                           f.type AS from_type, f.owner_id AS from_owner, fu.first_name || ' ' || fu.last_name AS from_name,
                           d.type AS to_type, d.owner_id AS to_owner, du.first_name || ' ' || du.last_name AS to_name
                    FROM transactions t
                    LEFT JOIN accounts d ON d.id = t.to_account
                    LEFT JOIN users du ON du.id = d.owner_id
                    LEFT JOIN accounts f ON f.id = t.from_account
                    LEFT JOIN users fu ON fu.id = f.owner_id
                    LEFT JOIN goals g ON g.id = t.goal_id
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
        String goal = row.getString("goal");
        if (goal != null) {
            direction = Transaction.Direction.BETWEEN_OWN;
            party = sent ? Account.Type.valueOf(row.getString("from_type")) + " to " + goal
                    : goal + " to " + Account.Type.valueOf(row.getString("to_type"));
        } else if (sent && received) {
            direction = Transaction.Direction.BETWEEN_OWN;
            party = Account.Type.valueOf(row.getString("from_type")) + " to "
                    + Account.Type.valueOf(row.getString("to_type"));
        } else if (sent) {
            direction = Transaction.Direction.OUT;
            party = row.getString("to_name") == null ? "Cash paid out" : row.getString("to_name");
        } else {
            direction = Transaction.Direction.IN;
            party = row.getString("from_name") == null ? "Cash deposit" : row.getString("from_name");
        }
        return new Transaction(row.getObject("created_at", OffsetDateTime.class), party, row.getString("note"),
                Category.valueOf(row.getString("category")), direction, row.getBigDecimal("amount"));
    }

    /** Money in and out this calendar month, leaving out moves between the customer's own accounts and goals. */
    public MonthTotals monthTotals(User owner) {
        return database.transaction(connection -> {
            try (PreparedStatement query = prepare(connection, """
                    SELECT coalesce(sum(t.amount) FILTER (WHERE d.owner_id = ?), 0),
                           coalesce(sum(t.amount) FILTER (WHERE f.owner_id = ?), 0)
                    FROM transactions t
                    LEFT JOIN accounts d ON d.id = t.to_account
                    LEFT JOIN accounts f ON f.id = t.from_account
                    WHERE t.created_at >= date_trunc('month', now())
                      AND ? IN (f.owner_id, d.owner_id)
                      AND f.owner_id IS DISTINCT FROM d.owner_id
                      AND t.goal_id IS NULL""", owner.id(), owner.id(), owner.id());
                 ResultSet row = query.executeQuery()) {
                row.next();
                return new MonthTotals(row.getBigDecimal(1), row.getBigDecimal(2));
            }
        });
    }

    /** Pays another customer; the money lands in the first account they opened. */
    public void send(User sender, Account from, String payeeAddress, BigDecimal amount, String note, Category category) {
        String payee = normalise(payeeAddress);
        if (payee.equals(sender.payeeAddress())) {
            throw new BankException("That is your own address. Use Accounts to move money between your accounts");
        }
        database.transaction(connection -> {
            try (PreparedStatement query = prepare(connection,
                    "SELECT id FROM users WHERE payee_address = ? AND role = 'CUSTOMER'", payee);
                 ResultSet row = query.executeQuery()) {
                if (!row.next()) {
                    throw unknownPayee(payee);
                }
                return move(connection, sender, from.id(), firstAccount(connection, row.getLong(1)), amount, note,
                        category);
            }
        });
    }

    public void moveBetweenOwn(User owner, Account from, Account to, BigDecimal amount) {
        if (from.id() == to.id()) {
            throw new BankException("Choose two different accounts");
        }
        database.transaction(connection -> {
            requireOwner(connection, owner, to.id());
            return move(connection, owner, from.id(), to.id(), amount, "", Category.OTHER);
        });
    }

    static int move(Connection connection, User owner, long from, long to, BigDecimal amount, String note,
                    Category category) throws SQLException {
        // Locking both rows in id order stops double spending, and two opposite payments from deadlocking.
        try (PreparedStatement lock = prepare(connection,
                "SELECT 1 FROM accounts WHERE id IN (?, ?) ORDER BY id FOR UPDATE", from, to)) {
            lock.execute();
        }
        requireOwner(connection, owner, from);
        take(connection, from, amount);
        update(connection, "UPDATE accounts SET balance = balance + ? WHERE id = ?", amount, to);
        return update(connection, """
                INSERT INTO transactions (from_account, to_account, amount, note, category) VALUES (?, ?, ?, ?, ?)""",
                from, to, amount, note.strip(), category.name());
    }

    static BankException unknownPayee(String payeeAddress) {
        return new BankException("No customer uses " + payeeAddress + ". Check the address and try again");
    }

    /** Where money sent to a person lands. Every customer has at least one account. */
    static long firstAccount(Connection connection, long owner) throws SQLException {
        try (PreparedStatement query = prepare(connection, "SELECT min(id) FROM accounts WHERE owner_id = ?", owner);
             ResultSet row = query.executeQuery()) {
            row.next();
            return row.getLong(1);
        }
    }

    static void requireOwner(Connection connection, User owner, long account) throws SQLException {
        try (PreparedStatement query = prepare(connection,
                "SELECT 1 FROM accounts WHERE id = ? AND owner_id = ?", account, owner.id());
             ResultSet row = query.executeQuery()) {
            if (!row.next()) {
                throw new BankException("That account is not yours");
            }
        }
    }

    /** The one place money leaves an account, so the frozen and balance checks cannot be skipped. */
    static void take(Connection connection, long account, BigDecimal amount) throws SQLException {
        try (PreparedStatement query = prepare(connection,
                "SELECT balance, frozen FROM accounts WHERE id = ? FOR UPDATE", account);
             ResultSet row = query.executeQuery()) {
            row.next();
            if (row.getBoolean("frozen")) {
                throw new BankException("This account is frozen, so no money can leave it");
            }
            if (row.getBigDecimal("balance").compareTo(amount) < 0) {
                throw new BankException("Not enough money: this account holds " + Money.format(row.getBigDecimal("balance")));
            }
        }
        update(connection, "UPDATE accounts SET balance = balance - ? WHERE id = ?", amount, account);
    }

    public void deposit(User administrator, Account to, BigDecimal amount) {
        requireAdministrator(administrator);
        database.transaction(connection -> {
            update(connection, "UPDATE accounts SET balance = balance + ? WHERE id = ?", amount, to.id());
            return update(connection, "INSERT INTO transactions (to_account, amount) VALUES (?, ?)", to.id(), amount);
        });
    }

    public void payOut(User administrator, Account from, BigDecimal amount) {
        requireAdministrator(administrator);
        database.transaction(connection -> {
            take(connection, from.id(), amount);
            return update(connection, "INSERT INTO transactions (from_account, amount) VALUES (?, ?)", from.id(), amount);
        });
    }

    /** A frozen account still receives money, but none can leave it. */
    public void setFrozen(User administrator, Account account, boolean frozen) {
        requireAdministrator(administrator);
        database.transaction(connection ->
                update(connection, "UPDATE accounts SET frozen = ? WHERE id = ?", frozen, account.id()));
    }

    public void openAccount(User administrator, User customer, Account.Type type) {
        requireAdministrator(administrator);
        database.transaction(connection -> update(connection,
                "INSERT INTO accounts (owner_id, type) VALUES (?, ?) ON CONFLICT DO NOTHING", customer.id(), type.name()));
    }

    public void resetPassword(User administrator, User customer, String password) {
        requireAdministrator(administrator);
        requireStrong(password);
        database.transaction(connection -> update(connection, """
                UPDATE users SET password_hash = ?, failed_sign_ins = 0, locked_until = NULL
                WHERE id = ? AND role = 'CUSTOMER'""", Passwords.hash(password), customer.id()));
    }

    public List<Client> clients(User administrator) {
        requireAdministrator(administrator);
        return database.transaction(connection -> {
            Map<User, List<Account>> clients = new LinkedHashMap<>();
            try (PreparedStatement query = prepare(connection, """
                    SELECT u.*, a.id AS account_id, a.type, a.balance, a.frozen
                    FROM users u JOIN accounts a ON a.owner_id = u.id
                    WHERE u.role = 'CUSTOMER'
                    ORDER BY u.last_name, u.first_name, u.id, a.id""");
                 ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    clients.computeIfAbsent(user(row), user -> new ArrayList<>()).add(new Account(
                            row.getLong("account_id"), Account.Type.valueOf(row.getString("type")),
                            row.getBigDecimal("balance"), row.getBoolean("frozen")));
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
    static String normalise(String payeeAddress) {
        String address = payeeAddress.strip().toLowerCase(Locale.ROOT);
        return address.startsWith("@") ? address : "@" + address;
    }

    private static User user(ResultSet row) throws SQLException {
        return new User(row.getLong("id"), row.getString("payee_address"), row.getString("first_name"),
                row.getString("last_name"), Role.valueOf(row.getString("role")));
    }
}
