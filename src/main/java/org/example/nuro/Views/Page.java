package org.example.nuro.Views;

import java.util.List;
import org.example.nuro.Models.Role;

/** The screens in the sidebar, in order. */
public enum Page {
    OVERVIEW("Overview", "home", "Client/Overview"),
    TRANSACTIONS("Transactions", "list-bullet", "Client/Transactions"),
    ACCOUNTS("Accounts", "credit-card", "Client/Accounts"),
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
                ? List.of(PROFILE)
                : List.of(OVERVIEW, TRANSACTIONS, ACCOUNTS, PROFILE);
    }
}
