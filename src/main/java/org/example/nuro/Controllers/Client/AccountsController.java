package org.example.nuro.Controllers.Client;

import java.math.BigDecimal;
import java.util.List;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.example.nuro.Models.Account;
import org.example.nuro.Models.Bank;
import org.example.nuro.Models.BankException;
import org.example.nuro.Models.Model;
import org.example.nuro.Models.Money;
import org.example.nuro.Models.User;
import org.example.nuro.Views.Background;
import org.example.nuro.Views.Notice;

public class AccountsController {

    private final Bank bank = Model.get().bank();
    private final User user = Model.get().user();

    @FXML private VBox rows;
    @FXML private ChoiceBox<Account> from;
    @FXML private ChoiceBox<Account> to;
    @FXML private TextField amount;
    @FXML private Button move;
    @FXML private Notice notice;

    @FXML
    private void initialize() {
        refresh();
    }

    private void refresh() {
        Background.run(() -> bank.accounts(user), this::show, notice::error);
    }

    private void show(List<Account> accounts) {
        rows.getChildren().setAll(accounts.stream().map(AccountsController::row).toList());
        fill(from, accounts, 0);
        fill(to, accounts, 1);
        move.setDisable(accounts.size() < 2);
        if (accounts.size() < 2) {
            notice.error("You have one account, so there is nothing to move between");
        }
    }

    private static void fill(ChoiceBox<Account> box, List<Account> accounts, int fallback) {
        int selected = box.getSelectionModel().getSelectedIndex();
        box.getItems().setAll(accounts);
        box.getSelectionModel().select(selected < 0 ? fallback : selected);
    }

    private static HBox row(Account account) {
        Label type = new Label(account.type().toString());
        type.getStyleClass().add("strong");
        HBox heading = new HBox(8, type);
        heading.setAlignment(Pos.CENTER_LEFT);
        if (account.frozen()) {
            Label frozen = new Label("Frozen by the bank");
            frozen.getStyleClass().add("tag");
            heading.getChildren().add(frozen);
        }
        Label number = new Label(account.number());
        number.getStyleClass().add("quiet");
        Label balance = new Label(Money.format(account.balance()));
        balance.getStyleClass().add("figure");
        VBox text = new VBox(2, heading, number);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox row = new HBox(text, balance);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("account-row");
        return row;
    }

    @FXML
    private void moveMoney() {
        Account source = from.getValue();
        Account target = to.getValue();
        BigDecimal value;
        try {
            value = Money.parse(amount.getText());
        } catch (BankException e) {
            notice.error(e.getMessage());
            return;
        }
        notice.clear();
        move.setDisable(true);
        Background.run(() -> {
            bank.moveBetweenOwn(user, source, target, value);
            return null;
        }, done -> {
            amount.clear();
            notice.success("Moved " + Money.format(value) + " to " + target.type());
            refresh();
        }, error -> {
            move.setDisable(false);
            notice.error(error);
        });
    }
}
