package org.example.nuro.Models;

import java.math.BigDecimal;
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

        LocalDate today = LocalDate.now();
        bank.deposit(admin, coffees, new BigDecimal("18400.00"));
        moveBack(database, today.minusMonths(5).minusDays(26));
        bank.deposit(admin, joels, new BigDecimal("1260.00"));
        moveBack(database, today.minusMonths(5).minusDays(26));
        bank.deposit(admin, aminas.get(0), new BigDecimal("850.00"));
        moveBack(database, today.minusMonths(5).minusDays(26));

        String[] pay = {"1650.00", "1900.00", "1650.00", "2150.00", "1800.00", "2400.00"};
        String[] shopping = {"112.40", "64.90", "238.00", "85.15", "149.99", "96.30"};
        for (int i = 0; i < pay.length; i++) {
            LocalDate month = today.minusMonths(pay.length - 1 - i);
            bank.send(coffee, coffees, "@amina", new BigDecimal(pay[i]), "Design work", Category.OTHER);
            moveBack(database, month.minusDays(24));
            bank.send(amina, aminas.get(0), "@sarah", new BigDecimal("320.00"), "Rent share", Category.HOME);
            moveBack(database, month.minusDays(22));
            bank.moveBetweenOwn(amina, aminas.get(0), aminas.get(1), new BigDecimal("150.00"));
            moveBack(database, month.minusDays(19));
            bank.send(amina, aminas.get(1), "@kivucoffee", new BigDecimal("46.60"), "Coffee for the office", Category.FOOD);
            moveBack(database, month.minusDays(15));
            bank.send(amina, aminas.get(0), "@joel", new BigDecimal(shopping[i]), "Market run", Category.SHOPPING);
            moveBack(database, month.minusDays(11));
            bank.send(amina, aminas.get(0), "@joel", new BigDecimal("38.00"), "Taxi to work", Category.TRANSPORT);
            moveBack(database, month.minusDays(8));
            bank.moveBetweenOwn(amina, aminas.get(0), aminas.get(2), new BigDecimal("300.00"));
            moveBack(database, month.minusDays(5));
        }
        bank.send(joel, joels, "@amina", new BigDecimal("45.50"), "Dinner on Friday", Category.FUN);
        moveBack(database, today.minusDays(3));
        bank.send(amina, aminas.get(0), "@joel", new BigDecimal("72.25"), "Concert tickets", Category.FUN);
        moveBack(database, today.minusDays(2));

        Goals goals = new Goals(database);
        goals.create(amina, "New laptop", new BigDecimal("1500.00"));
        goals.create(amina, "Trip to Kigali", new BigDecimal("400.00"));
        goals.putAside(amina, goals.list(amina).get(0), aminas.get(2), new BigDecimal("250.00"));

        MoneyRequests requests = new MoneyRequests(database);
        requests.ask(joel, "@amina", new BigDecimal("38.00"), "Taxi to the airport");
        requests.ask(clients.get("@sarah").user(), "@amina", new BigDecimal("320.00"), "Rent share");
        requests.ask(amina, "@joel", new BigDecimal("24.75"), "Birthday cake");

        StandingOrders standingOrders = new StandingOrders(database);
        standingOrders.create(amina, aminas.get(0), "@sarah", new BigDecimal("320.00"), "Rent share",
                StandingOrder.Every.MONTH, today.plusDays(9), today);
        standingOrders.create(amina, aminas.get(1), "@kivucoffee", new BigDecimal("46.60"), "Coffee for the office",
                StandingOrder.Every.WEEK, today.plusDays(3), today);
    }

    /** Dates the newest transaction to that day, so the demo has a past to show. */
    private static void moveBack(Database database, LocalDate day) {
        database.transaction(connection -> Database.update(connection, """
                UPDATE transactions SET created_at = ?::date + created_at::time
                WHERE id = (SELECT max(id) FROM transactions)""", day));
    }
}
