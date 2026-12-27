package org.example.nuro.Controllers.Admin;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.BiConsumer;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import org.example.nuro.Models.Account;
import org.example.nuro.Models.Bank;
import org.example.nuro.Models.BankException;
import org.example.nuro.Models.Client;
import org.example.nuro.Models.Model;
import org.example.nuro.Models.Money;
import org.example.nuro.Models.User;
import org.example.nuro.Views.Background;
import org.example.nuro.Views.Notice;

public class CashDeskController {

    private final Bank bank = Model.get().bank();
    private final User administrator = Model.get().user();

    // shortcut: a plain list of every client, make it searchable once scrolling gets slow
    @FXML private ComboBox<Client> client;
    @FXML private ChoiceBox<Account> account;
    @FXML private TextField amount;
    @FXML private Button deposit;
    @FXML private Button payOut;
    @FXML private Notice notice;

    @FXML
    private void initialize() {
        client.valueProperty().addListener((property, old, value) -> {
            account.getItems().setAll(value == null ? List.of() : value.accounts());
            account.getSelectionModel().selectFirst();
        });
        refresh();
    }

    private void refresh() {
        int selectedClient = client.getSelectionModel().getSelectedIndex();
        int selectedAccount = account.getSelectionModel().getSelectedIndex();
        Background.run(() -> bank.clients(administrator), clients -> {
            client.getItems().setAll(clients);
            client.getSelectionModel().select(selectedClient);
            account.getSelectionModel().select(Math.max(0, selectedAccount));
            setBusy(false);
        }, notice::error);
    }

    @FXML
    private void makeDeposit() {
        submit((account, value) -> bank.deposit(administrator, account, value), "Deposited %s for %s");
    }

    @FXML
    private void makePayOut() {
        submit((account, value) -> bank.payOut(administrator, account, value), "Paid out %s to %s");
    }

    private void submit(BiConsumer<Account, BigDecimal> action, String done) {
        Client customer = client.getValue();
        Account target = account.getValue();
        BigDecimal value;
        try {
            if (target == null) {
                throw new BankException("Choose the client at the desk");
            }
            value = Money.parse(amount.getText());
        } catch (BankException e) {
            notice.error(e.getMessage());
            return;
        }
        notice.clear();
        setBusy(true);
        Background.run(() -> {
            action.accept(target, value);
            return null;
        }, result -> {
            amount.clear();
            notice.success(done.formatted(Money.format(value), customer.user().fullName()));
            refresh();
        }, error -> {
            setBusy(false);
            notice.error(error);
        });
    }

    private void setBusy(boolean busy) {
        deposit.setDisable(busy);
        payOut.setDisable(busy);
    }
}
