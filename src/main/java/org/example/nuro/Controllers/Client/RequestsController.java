package org.example.nuro.Controllers.Client;

import java.util.List;
import java.util.function.Supplier;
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
import org.example.nuro.Models.Model;
import org.example.nuro.Models.Money;
import org.example.nuro.Models.MoneyRequest;
import org.example.nuro.Models.MoneyRequests;
import org.example.nuro.Models.User;
import org.example.nuro.Views.Background;
import org.example.nuro.Views.Icon;
import org.example.nuro.Views.Notice;

public class RequestsController {

    private record Loaded(List<MoneyRequest> requests, List<Account> accounts) {
    }

    private final Bank bank = Model.get().bank();
    private final MoneyRequests requests = Model.get().requests();
    private final User user = Model.get().user();

    @FXML private ChoiceBox<Account> from;
    @FXML private Notice answerNotice;
    @FXML private VBox received;
    @FXML private VBox sent;
    @FXML private TextField payer;
    @FXML private TextField amount;
    @FXML private TextField note;
    @FXML private Notice notice;

    @FXML
    private void initialize() {
        refresh();
    }

    private void refresh() {
        Background.run(() -> new Loaded(requests.list(user), bank.accounts(user)), loaded -> {
            Model.get().requestsWaiting().set(loaded.requests().stream().filter(MoneyRequest::needsAnswer).count());
            int selected = Math.max(0, from.getSelectionModel().getSelectedIndex());
            from.getItems().setAll(loaded.accounts());
            from.getSelectionModel().select(selected);
            fill(received, loaded.requests().stream().filter(request -> !request.mine()).toList(),
                    "Nobody has asked you for money");
            fill(sent, loaded.requests().stream().filter(MoneyRequest::mine).toList(),
                    "People you ask will be listed here with their answer");
        }, answerNotice::error);
    }

    private void fill(VBox box, List<MoneyRequest> rows, String empty) {
        if (rows.isEmpty()) {
            Label label = new Label(empty);
            label.getStyleClass().addAll("quiet", "account-row");
            label.setMaxWidth(Double.MAX_VALUE);
            box.getChildren().setAll(label);
        } else {
            box.getChildren().setAll(rows.stream().map(this::row).toList());
        }
    }

    private HBox row(MoneyRequest request) {
        Label name = new Label(request.otherName());
        name.getStyleClass().add("strong");
        Label detail = new Label(request.note().isEmpty() ? request.otherAddress() : request.note());
        detail.getStyleClass().add("quiet");
        VBox text = new VBox(2, name, detail);
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        Label value = new Label(Money.format(request.amount()));
        value.getStyleClass().add("strong");
        value.setMinWidth(Label.USE_PREF_SIZE);
        HBox row = new HBox(12, text, value);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("account-row");
        if (request.needsAnswer()) {
            row.getChildren().addAll(
                    button("Pay", "check", () -> {
                        requests.pay(user, request, from.getValue());
                        return "Paid " + Money.format(request.amount()) + " to " + request.otherName();
                    }),
                    button("Decline", "x-mark", () -> {
                        requests.decline(user, request);
                        return "Declined the request from " + request.otherName();
                    }));
        } else {
            if (request.mine() && request.status() == MoneyRequest.Status.WAITING) {
                row.getChildren().add(button("Withdraw", "x-mark", () -> {
                    requests.withdraw(user, request);
                    return "Withdrew the request to " + request.otherName();
                }));
            }
            Label status = new Label(request.status().toString());
            status.getStyleClass().add("tag");
            status.setMinWidth(Label.USE_PREF_SIZE);
            row.getChildren().add(status);
        }
        return row;
    }

    private Button button(String text, String icon, Supplier<String> action) {
        Button button = new Button(text, new Icon(icon));
        button.getStyleClass().setAll("small");
        button.setMinWidth(Button.USE_PREF_SIZE);
        button.setOnAction(event -> {
            button.setDisable(true);
            Background.run(action, message -> {
                answerNotice.success(message);
                refresh();
            }, error -> {
                button.setDisable(false);
                answerNotice.error(error);
            });
        });
        return button;
    }

    @FXML
    private void ask() {
        String address = payer.getText();
        String price = amount.getText();
        String reason = note.getText();
        if (address.isBlank()) {
            notice.error("Enter the payee address of the person who should pay you");
            return;
        }
        notice.clear();
        Background.run(() -> {
            requests.ask(user, address, Money.parse(price), reason);
            return "Asked " + address.strip() + " for " + Money.format(Money.parse(price));
        }, message -> {
            payer.clear();
            amount.clear();
            note.clear();
            notice.success(message);
            refresh();
        }, notice::error);
    }
}
