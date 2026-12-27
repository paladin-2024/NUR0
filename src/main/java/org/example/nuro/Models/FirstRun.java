package org.example.nuro.Models;

import java.math.BigDecimal;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.example.nuro.Models.Account.Type.BUSINESS;
import static org.example.nuro.Models.Account.Type.PERSONAL;
import static org.example.nuro.Models.Account.Type.SAVINGS;

/** Fills an empty database: demo customers with NURO_DEMO=1, or one administrator with NURO_ADMIN_PASSWORD. */
final class FirstRun {

    static final String DEMO_PASSWORD = "nuro-demo";

    private FirstRun() {
    }

    static void prepare(Database database, Bank bank) {
        database.createTables();
        if (!bank.hasNoUsers()) {
            return;
        }
        String adminPassword = Database.env("NURO_ADMIN_PASSWORD", "");
        if (Database.env("NURO_DEMO", "").equals("1")) {
            demo(database, bank);
        } else if (!adminPassword.isEmpty()) {
            bank.createUser("Bank", "Administrator", "@admin", adminPassword, Role.ADMINISTRATOR, List.of());
        } else {
            throw new BankException("This bank is empty. Restart NURO with NURO_DEMO=1 or NURO_ADMIN_PASSWORD set");
        }
    }

    static void demo(Database database, Bank bank) {
        bank.createUser("Grace", "Akello", "@admin", DEMO_PASSWORD, Role.ADMINISTRATOR, List.of());
        User admin = bank.signIn("@admin", DEMO_PASSWORD, Role.ADMINISTRATOR).orElseThrow();
        bank.createCustomer(admin, "Amina", "Kabeya", "@amina", DEMO_PASSWORD, List.of(PERSONAL, BUSINESS, SAVINGS));
        bank.createCustomer(admin, "Joel", "Mumbere", "@joel", DEMO_PASSWORD, List.of(PERSONAL, SAVINGS));
        bank.createCustomer(admin, "Sarah", "Nakato", "@sarah", DEMO_PASSWORD, List.of(PERSONAL));
        bank.createCustomer(admin, "Kivu", "Coffee", "@kivucoffee", DEMO_PASSWORD, List.of(BUSINESS));

        Map<String, Client> clients = bank.clients(admin).stream()
                .collect(Collectors.toMap(client -> client.user().payeeAddress(), Function.identity()));
        User amina = clients.get("@amina").user();
        List<Account> aminas = clients.get("@amina").accounts();
        User joel = clients.get("@joel").user();
        Account joels = clients.get("@joel").accounts().get(0);
        User coffee = clients.get("@kivucoffee").user();
        Account coffees = clients.get("@kivucoffee").accounts().get(0);

        bank.deposit(admin, coffees, new BigDecimal("18400.00"));
        bank.deposit(admin, joels, new BigDecimal("1260.00"));
        bank.deposit(admin, aminas.get(0), new BigDecimal("850.00"));
        bank.send(coffee, coffees, "@amina", new BigDecimal("2400.00"), "October design work");
        bank.send(amina, aminas.get(0), "@sarah", new BigDecimal("320.00"), "Rent share");
        bank.moveBetweenOwn(amina, aminas.get(0), aminas.get(2), new BigDecimal("600.00"));
        bank.send(joel, joels, "@amina", new BigDecimal("45.50"), "Dinner on Friday");
        bank.send(coffee, coffees, "@amina", new BigDecimal("2400.00"), "November design work");
        bank.moveBetweenOwn(amina, aminas.get(0), aminas.get(1), new BigDecimal("1100.00"));
        bank.send(amina, aminas.get(1), "@kivucoffee", new BigDecimal("186.40"), "Coffee for the office");
        bank.send(amina, aminas.get(0), "@joel", new BigDecimal("72.25"), "Concert tickets");
        bank.send(joel, joels, "@sarah", new BigDecimal("110.00"), "Bike repair");
        bank.moveBetweenOwn(amina, aminas.get(0), aminas.get(2), new BigDecimal("400.00"));

        Goals goals = new Goals(database);
        goals.create(amina, "New laptop", new BigDecimal("1500.00"));
        goals.create(amina, "Trip to Kigali", new BigDecimal("400.00"));
        goals.putAside(amina, goals.list(amina).get(0), aminas.get(2), new BigDecimal("250.00"));

        MoneyRequests requests = new MoneyRequests(database);
        requests.ask(joel, "@amina", new BigDecimal("38.00"), "Taxi to the airport");
        requests.ask(clients.get("@sarah").user(), "@amina", new BigDecimal("320.00"), "Rent share");
        requests.ask(amina, "@joel", new BigDecimal("24.75"), "Birthday cake");

        StandingOrders standingOrders = new StandingOrders(database);
        LocalDate today = LocalDate.now();
        standingOrders.create(amina, aminas.get(0), "@sarah", new BigDecimal("320.00"), "Rent share",
                StandingOrder.Every.MONTH, today.plusDays(9), today);
        standingOrders.create(amina, aminas.get(1), "@kivucoffee", new BigDecimal("46.60"), "Coffee for the office",
                StandingOrder.Every.WEEK, today.plusDays(3), today);

        // Spread the history out, so the statement does not show everything in the same minute.
        database.transaction(connection -> {
            try (Statement statement = connection.createStatement()) {
                return statement.executeUpdate("""
                        UPDATE transactions
                        SET created_at = created_at - ((SELECT max(id) FROM transactions) - id) * interval '53 hours'""");
            }
        });
    }
}
