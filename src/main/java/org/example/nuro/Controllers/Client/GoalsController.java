package org.example.nuro.Controllers.Client;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Supplier;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import org.example.nuro.Models.Account;
import org.example.nuro.Models.Bank;
import org.example.nuro.Models.Goal;
import org.example.nuro.Models.Goals;
import org.example.nuro.Models.Model;
import org.example.nuro.Models.Money;
import org.example.nuro.Models.User;
import org.example.nuro.Views.Background;
import org.example.nuro.Views.GoalCell;
import org.example.nuro.Views.Notice;

public class GoalsController {

    private record Loaded(List<Goal> goals, List<Account> accounts) {
    }

    private final Bank bank = Model.get().bank();
    private final Goals goals = Model.get().goals();
    private final User user = Model.get().user();

    @FXML private ListView<Goal> list;
    @FXML private TextField name;
    @FXML private TextField target;
    @FXML private Button create;
    @FXML private Notice newGoalNotice;
    @FXML private VBox selectedPanel;
    @FXML private Label selectedName;
    @FXML private ChoiceBox<Account> account;
    @FXML private TextField amount;
    @FXML private Notice notice;

    @FXML
    private void initialize() {
        list.setCellFactory(view -> new GoalCell());
        var selected = list.getSelectionModel().selectedItemProperty();
        selectedPanel.disableProperty().bind(selected.isNull());
        selectedName.textProperty().bind(Bindings.createStringBinding(
                () -> selected.get() == null ? "Choose a goal" : selected.get().name(), selected));
        refresh();
    }

    private void refresh() {
        Background.run(() -> new Loaded(goals.list(user), bank.accounts(user)), loaded -> {
            int goal = Math.max(0, list.getSelectionModel().getSelectedIndex());
            int from = Math.max(0, account.getSelectionModel().getSelectedIndex());
            list.getItems().setAll(loaded.goals());
            list.getSelectionModel().select(Math.min(goal, loaded.goals().size() - 1));
            account.getItems().setAll(loaded.accounts());
            account.getSelectionModel().select(from);
            create.setDisable(false);
        }, notice::error);
    }

    @FXML
    private void createGoal() {
        String wanted = name.getText();
        String price = target.getText();
        run(newGoalNotice, () -> {
            goals.create(user, wanted, Money.parse(price));
            return "Goal added. Choose it to put money aside";
        }, () -> {
            name.clear();
            target.clear();
        });
    }

    @FXML
    private void putAside() {
        Goal goal = list.getSelectionModel().getSelectedItem();
        Account from = account.getValue();
        String text = amount.getText();
        run(notice, () -> {
            BigDecimal value = Money.parse(text);
            goals.putAside(user, goal, from, value);
            return "Put " + Money.format(value) + " aside for " + goal.name();
        }, amount::clear);
    }

    @FXML
    private void takeBack() {
        Goal goal = list.getSelectionModel().getSelectedItem();
        Account to = account.getValue();
        String text = amount.getText();
        run(notice, () -> {
            BigDecimal value = Money.parse(text);
            goals.takeBack(user, goal, to, value);
            return "Moved " + Money.format(value) + " back to " + to.type();
        }, amount::clear);
    }

    @FXML
    private void closeGoal() {
        Goal goal = list.getSelectionModel().getSelectedItem();
        Account to = account.getValue();
        run(notice, () -> {
            goals.close(user, goal, to);
            return goal.name() + " is closed and its money is back in " + to.type();
        }, amount::clear);
    }

    private void run(Notice where, Supplier<String> action, Runnable onDone) {
        notice.clear();
        newGoalNotice.clear();
        Background.run(action, message -> {
            onDone.run();
            where.success(message);
            refresh();
        }, where::error);
    }
}
