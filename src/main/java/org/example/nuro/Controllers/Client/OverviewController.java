package org.example.nuro.Controllers.Client;

import java.math.BigDecimal;
import java.util.List;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import org.example.nuro.Models.Account;
import org.example.nuro.Models.Bank;
import org.example.nuro.Models.BankException;
import org.example.nuro.Models.Client;
import org.example.nuro.Models.Goal;
import org.example.nuro.Models.Goals;
import org.example.nuro.Models.Model;
import org.example.nuro.Models.Money;
import org.example.nuro.Models.Transaction;
import org.example.nuro.Models.User;
import org.example.nuro.Views.Background;
import org.example.nuro.Views.Notice;
import org.example.nuro.Views.TransactionCell;

public class OverviewController {

    private record Overview(List<Account> accounts, Bank.MonthTotals month, List<Transaction> transactions,
                            BigDecimal setAside) {
    }

    private final Bank bank = Model.get().bank();
    private final Goals goals = Model.get().goals();
    private final User user = Model.get().user();

    @FXML private Label balance;
    @FXML private Label monthIn;
    @FXML private Label monthOut;
    @FXML private Label setAside;
    @FXML private ListView<Transaction> transactions;
    @FXML private ChoiceBox<Account> from;
    @FXML private TextField payee;
    @FXML private TextField amount;
    @FXML private TextField note;
    @FXML private Button send;
    @FXML private Notice notice;

    @FXML
    private void initialize() {
        transactions.setCellFactory(list -> new TransactionCell());
        transactions.setFixedCellSize(TransactionCell.HEIGHT);
        refresh();
    }

    private void refresh() {
        Background.run(() -> new Overview(bank.accounts(user), bank.monthTotals(user), bank.transactions(user),
                        goals.list(user).stream().map(Goal::saved).reduce(BigDecimal.ZERO, BigDecimal::add)),
                this::show, notice::error);
    }

    private void show(Overview overview) {
        balance.setText(Money.format(new Client(user, overview.accounts()).total()));
        monthIn.setText(Money.format(overview.month().in()));
        monthOut.setText(Money.format(overview.month().out()));
        setAside.setText(Money.format(overview.setAside()));
        transactions.getItems().setAll(overview.transactions());
        int selected = Math.max(0, from.getSelectionModel().getSelectedIndex());
        from.getItems().setAll(overview.accounts());
        from.getSelectionModel().select(selected);
        send.setDisable(false);
    }

    @FXML
    private void sendMoney() {
        Account account = from.getValue();
        String address = payee.getText();
        String message = note.getText();
        BigDecimal value;
        try {
            if (address.isBlank()) {
                throw new BankException("Enter the payee address of the person you are paying");
            }
            value = Money.parse(amount.getText());
        } catch (BankException e) {
            notice.error(e.getMessage());
            return;
        }
        notice.clear();
        send.setDisable(true);
        Background.run(() -> {
            bank.send(user, account, address, value, message);
            return null;
        }, done -> {
            payee.clear();
            amount.clear();
            note.clear();
            notice.success("Sent " + Money.format(value) + " to " + address.strip());
            refresh();
        }, error -> {
            send.setDisable(false);
            notice.error(error);
        });
    }
}
