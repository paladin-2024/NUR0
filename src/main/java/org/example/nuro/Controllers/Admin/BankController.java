package org.example.nuro.Controllers.Admin;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import org.example.nuro.Models.BankReport;
import org.example.nuro.Models.Model;
import org.example.nuro.Models.Money;
import org.example.nuro.Models.User;
import org.example.nuro.Views.Background;
import org.example.nuro.Views.Charts;
import org.example.nuro.Views.Dates;

public class BankController {

    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);

    private record Loaded(BankReport.Summary summary, List<BankReport.Week> weeks, List<BankReport.FrozenAccount> frozen) {
    }

    @FXML private Label held;
    @FXML private Label clients;
    @FXML private Label inGoals;
    @FXML private Label lockedOut;
    @FXML private BarChart<String, Number> chart;
    @FXML private VBox frozen;
    @FXML private Label message;

    @FXML
    private void initialize() {
        Model model = Model.get();
        BankReport report = model.report();
        User user = model.user();
        Background.run(() -> new Loaded(report.summary(user), report.weeks(user), report.frozen(user)),
                this::show, message::setText);
    }

    private void show(Loaded loaded) {
        held.setText(Money.format(loaded.summary().held()));
        clients.setText(String.valueOf(loaded.summary().clients()));
        inGoals.setText(Money.format(loaded.summary().inGoals()));
        lockedOut.setText(String.valueOf(loaded.summary().lockedOut()));

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        for (BankReport.Week week : loaded.weeks()) {
            series.getData().add(Charts.bar(SHORT.format(week.monday()), week.amount(),
                    "Week of " + Dates.DAY.format(week.monday())));
        }
        chart.getData().add(series);
        Charts.keepBarsSlim(chart, loaded.weeks().size());

        message.setText(loaded.frozen().isEmpty() ? "No account is frozen"
                : "Open the client from Clients to unfreeze an account");
        for (BankReport.FrozenAccount account : loaded.frozen()) {
            Label owner = new Label(account.owner());
            owner.getStyleClass().add("strong");
            Label detail = new Label(account.account().type() + ", " + Money.format(account.account().balance()));
            detail.getStyleClass().add("quiet");
            frozen.getChildren().add(new VBox(2, owner, detail));
        }
    }
}
