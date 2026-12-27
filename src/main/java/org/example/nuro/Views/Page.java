package org.example.nuro.Views;

import java.util.List;
import org.example.nuro.Models.Role;

/** The screens in the sidebar, in order. */
public enum Page {
    OVERVIEW("Overview", "home", "Client/Overview"),
    TRANSACTIONS("Transactions", "list-bullet", "Client/Transactions"),
    ACCOUNTS("Accounts", "credit-card", "Client/Accounts"),
    GOALS("Goals", "flag", "Client/Goals"),
    REQUESTS("Requests", "hand-raised", "Client/Requests"),
    STANDING_ORDERS("Standing orders", "calendar-days", "Client/StandingOrders"),
    INSIGHTS("Insights", "chart-bar", "Client/Insights"),
    BANK("Overview", "home", "Admin/Bank"),
    CLIENTS("Clients", "users", "Admin/Clients"),
    NEW_CLIENT("New client", "user-plus", "Admin/NewClient"),
    CASH_DESK("Cash desk", "banknotes", "Admin/CashDesk"),
    ACTIVITY("Activity", "clipboard-document-list", "Admin/Activity"),
    PROFILE("Profile", "user-circle", "Profile");

    public final String title;
    public final String icon;
    public final String fxml;

    Page(String title, String icon, String fxml) {
        this.title = title;
        this.icon = icon;
        this.fxml = fxml;
    }

    public static List<Page> of(Role role) {
        return role == Role.ADMINISTRATOR
                ? List.of(BANK, CLIENTS, NEW_CLIENT, CASH_DESK, ACTIVITY, PROFILE)
                : List.of(OVERVIEW, TRANSACTIONS, ACCOUNTS, GOALS, REQUESTS, STANDING_ORDERS, INSIGHTS, PROFILE);
    }
}
