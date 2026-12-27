package org.example.nuro.Controllers.Admin;

import java.util.Arrays;
import java.util.List;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.example.nuro.Models.Account;
import org.example.nuro.Models.Bank;
import org.example.nuro.Models.Model;
import org.example.nuro.Models.Money;
import org.example.nuro.Models.User;
import org.example.nuro.Views.Background;
import org.example.nuro.Views.Icon;
import org.example.nuro.Views.Notice;
import org.example.nuro.Views.ViewFactory;

/** One client, seen by an administrator. */
public class ClientController {

    private final Bank bank = Model.get().bank();
    private final User administrator = Model.get().user();
    private User client;

    @FXML private Label name;
    @FXML private Label address;
    @FXML private VBox rows;
    @FXML private HBox openAccounts;
    @FXML private Notice accountNotice;
    @FXML private PasswordField password;
    @FXML private Button reset;
    @FXML private Notice notice;

    void show(User client) {
        this.client = client;
        name.setText(client.fullName());
        address.setText(client.payeeAddress());
        refresh();
    }

    private void refresh() {
        Background.run(() -> bank.accounts(client), this::showAccounts, accountNotice::error);
    }

    private void showAccounts(List<Account> accounts) {
        rows.getChildren().setAll(accounts.stream().map(this::row).toList());
        List<Account.Type> held = accounts.stream().map(Account::type).toList();
        openAccounts.getChildren().setAll(Arrays.stream(Account.Type.values())
                .filter(type -> !held.contains(type))
                .map(type -> button("Open " + type.toString().toLowerCase(), "plus",
                        () -> bank.openAccount(administrator, client, type)))
                .toList());
    }

    private HBox row(Account account) {
        Label type = new Label(account.type().toString());
        type.getStyleClass().add("strong");
        Label number = new Label(account.number() + (account.frozen() ? "  Frozen" : ""));
        number.getStyleClass().add("quiet");
        VBox text = new VBox(2, type, number);
        HBox.setHgrow(text, Priority.ALWAYS);
        Label balance = new Label(Money.format(account.balance()));
        balance.getStyleClass().add("figure");
        Button freeze = button(account.frozen() ? "Unfreeze" : "Freeze", account.frozen() ? "lock-open" : "lock-closed",
                () -> bank.setFrozen(administrator, account, !account.frozen()));
        freeze.setMinWidth(112);
        HBox row = new HBox(20, text, balance, freeze);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("account-row");
        return row;
    }

    private Button button(String text, String icon, Runnable action) {
        Button button = new Button(text, new Icon(icon));
        button.getStyleClass().setAll("small");
        button.setOnAction(event -> {
            button.setDisable(true);
            Background.run(() -> {
                action.run();
                return null;
            }, done -> refresh(), error -> {
                button.setDisable(false);
                accountNotice.error(error);
            });
        });
        return button;
    }

    @FXML
    private void resetPassword() {
        String next = password.getText();
        reset.setDisable(true);
        Background.run(() -> {
            bank.resetPassword(administrator, client, next);
            return null;
        }, done -> {
            reset.setDisable(false);
            password.clear();
            notice.success("Password reset. Give the new one to " + client.firstName());
        }, error -> {
            reset.setDisable(false);
            notice.error(error);
        });
    }

    @FXML
    private void back() {
        ViewFactory.open("Admin/Clients");
    }
}
