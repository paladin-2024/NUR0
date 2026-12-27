package org.example.nuro.Controllers.Client;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.converter.LocalDateStringConverter;
import org.example.nuro.Models.Account;
import org.example.nuro.Models.Bank;
import org.example.nuro.Models.Model;
import org.example.nuro.Models.Money;
import org.example.nuro.Models.StandingOrder;
import org.example.nuro.Models.StandingOrders;
import org.example.nuro.Models.User;
import org.example.nuro.Views.Background;
import org.example.nuro.Views.Icon;
import org.example.nuro.Views.Notice;

public class StandingOrdersController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private record Loaded(List<StandingOrder> orders, List<Account> accounts) {
    }

    private final Bank bank = Model.get().bank();
    private final StandingOrders orders = Model.get().standingOrders();
    private final User user = Model.get().user();

    @FXML private VBox rows;
    @FXML private Label empty;
    @FXML private ChoiceBox<Account> from;
    @FXML private TextField payee;
    @FXML private TextField amount;
    @FXML private TextField note;
    @FXML private ChoiceBox<StandingOrder.Every> every;
    @FXML private DatePicker first;
    @FXML private Notice notice;

    @FXML
    private void initialize() {
        every.getItems().setAll(StandingOrder.Every.values());
        every.setValue(StandingOrder.Every.MONTH);
        first.setValue(LocalDate.now().plusDays(1));
        first.setConverter(new LocalDateStringConverter(DATE, DATE));
        first.setEditable(false); // Picking a day avoids guessing between 3/4 and 4/3.
        refresh();
    }

    private void refresh() {
        Background.run(() -> new Loaded(orders.list(user), bank.accounts(user)), loaded -> {
            int selected = Math.max(0, from.getSelectionModel().getSelectedIndex());
            from.getItems().setAll(loaded.accounts());
            from.getSelectionModel().select(selected);
            rows.getChildren().setAll(loaded.orders().stream().map(this::row).toList());
            empty.setVisible(loaded.orders().isEmpty());
            empty.setManaged(loaded.orders().isEmpty());
        }, notice::error);
    }

    private HBox row(StandingOrder order) {
        Label name = new Label(order.payeeName());
        name.getStyleClass().add("strong");
        Label detail = new Label(order.every() + " from " + order.from() + ", next on " + DATE.format(order.nextOn()));
        detail.getStyleClass().add("quiet");
        VBox text = new VBox(2, name, detail);
        if (order.lastProblem() != null) {
            Label problem = new Label("Last payment failed. " + order.lastProblem(), new Icon("exclamation-circle"));
            problem.getStyleClass().add("problem");
            problem.setWrapText(true);
            text.getChildren().add(problem);
        }
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        Label value = new Label(Money.format(order.amount()));
        value.getStyleClass().add("strong");
        value.setMinWidth(Label.USE_PREF_SIZE);
        Button cancel = new Button("Cancel", new Icon("x-mark"));
        cancel.getStyleClass().setAll("small");
        cancel.setMinWidth(Button.USE_PREF_SIZE);
        cancel.setOnAction(event -> {
            cancel.setDisable(true);
            Background.run(() -> {
                orders.cancel(user, order);
                return null;
            }, done -> {
                notice.success("Cancelled the payments to " + order.payeeName());
                refresh();
            }, error -> {
                cancel.setDisable(false);
                notice.error(error);
            });
        });
        HBox row = new HBox(16, text, value, cancel);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("account-row");
        return row;
    }

    @FXML
    private void create() {
        Account account = from.getValue();
        String address = payee.getText();
        String price = amount.getText();
        String reason = note.getText();
        StandingOrder.Every interval = every.getValue();
        LocalDate day = first.getValue();
        if (address.isBlank()) {
            notice.error("Enter the payee address of the person to pay");
            return;
        }
        notice.clear();
        Background.run(() -> {
            LocalDate today = LocalDate.now();
            orders.create(user, account, address, Money.parse(price), reason, interval, day, today);
            orders.runDue(today); // One that starts today pays now.
            return null;
        }, done -> {
            payee.clear();
            amount.clear();
            note.clear();
            notice.success("Set up. The first payment is on " + DATE.format(day));
            refresh();
        }, notice::error);
    }
}
