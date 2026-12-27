package org.example.nuro.Controllers.Admin;

import java.math.BigDecimal;
import java.util.List;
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

public class DepositController {

    private final Bank bank = Model.get().bank();
    private final User administrator = Model.get().user();

    // shortcut: a plain list of every client, make it searchable once scrolling gets slow
    @FXML private ComboBox<Client> client;
    @FXML private ChoiceBox<Account> account;
    @FXML private TextField amount;
    @FXML private Button deposit;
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
            deposit.setDisable(false);
        }, notice::error);
    }

    @FXML
    private void makeDeposit() {
        Client receiver = client.getValue();
        Account target = account.getValue();
        BigDecimal value;
        try {
            if (target == null) {
                throw new BankException("Choose the client who is paying in");
            }
            value = Money.parse(amount.getText());
        } catch (BankException e) {
            notice.error(e.getMessage());
            return;
        }
        notice.clear();
        deposit.setDisable(true);
        Background.run(() -> {
            bank.deposit(administrator, target, value);
            return null;
        }, done -> {
            amount.clear();
            notice.success("Deposited " + Money.format(value) + " for " + receiver.user().fullName());
            refresh();
        }, error -> {
            deposit.setDisable(false);
            notice.error(error);
        });
    }
}
