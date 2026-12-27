package org.example.nuro.Models;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

/** A schema of its own on the PostgreSQL from compose.yaml, dropped when closed. */
final class TestDatabase implements AutoCloseable {

    private static final String URL = Database.env("NURO_DB_URL", "jdbc:postgresql://localhost:5434/nuro");
    private static final String USER = Database.env("NURO_DB_USER", "nuro");
    private static final String PASSWORD = Database.env("NURO_DB_PASSWORD", "nuro");

    private final String schema = "test_" + UUID.randomUUID().toString().replace("-", "");
    final Database database =
            new Database(URL + (URL.contains("?") ? "&" : "?") + "currentSchema=" + schema, USER, PASSWORD);

    TestDatabase() throws SQLException {
        execute("CREATE SCHEMA " + schema);
        database.createTables();
    }

    @Override
    public void close() throws SQLException {
        execute("DROP SCHEMA " + schema + " CASCADE");
    }

    private static void execute(String sql) throws SQLException {
        try (Connection connection = DriverManager.getConnection(URL, USER, PASSWORD);
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
