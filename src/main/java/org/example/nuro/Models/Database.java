package org.example.nuro.Models;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;

public final class Database {

    @FunctionalInterface
    interface Work<T> {
        T run(Connection connection) throws SQLException;
    }

    static final String TOO_MUCH = "That is more than the receiving account can hold";

    private final String url;
    private final String user;
    private final String password;

    Database(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    static Database fromEnvironment() {
        return new Database(
                env("NURO_DB_URL", "jdbc:postgresql://localhost:5434/nuro"),
                env("NURO_DB_USER", "nuro"),
                env("NURO_DB_PASSWORD", "nuro"));
    }

    static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }

    /** Commits when the work returns and rolls everything back when it throws. */
    // shortcut: one connection per call, add a pool if the database is no longer close by
    <T> T transaction(Work<T> work) {
        try (Connection connection = DriverManager.getConnection(url, user, password)) {
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            if (isTooMuch(e)) {
                throw new BankException(TOO_MUCH);
            }
            throw new IllegalStateException(e);
        }
    }

    /** The balance would no longer fit its column. */
    static boolean isTooMuch(SQLException e) {
        return "22003".equals(e.getSQLState());
    }

    void createTables() {
        try (InputStream schema = Database.class.getResourceAsStream("/db/schema.sql")) {
            String sql = new String(schema.readAllBytes(), StandardCharsets.UTF_8);
            transaction(connection -> {
                try (Statement statement = connection.createStatement()) {
                    // Two copies of the app starting together must not create the tables at once.
                    statement.execute("SELECT pg_advisory_xact_lock(4000100001)");
                    return statement.execute(sql);
                }
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static int update(Connection connection, String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = prepare(connection, sql, values)) {
            return statement.executeUpdate();
        }
    }

    static PreparedStatement prepare(Connection connection, String sql, Object... values) throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        for (int i = 0; i < values.length; i++) {
            statement.setObject(i + 1, values[i]);
        }
        return statement;
    }
}
