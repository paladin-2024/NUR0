package org.example.nuro.Controllers.Client;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.example.nuro.Models.Insights;
import org.example.nuro.Models.Model;
import org.example.nuro.Models.Money;
import org.example.nuro.Models.User;
import org.example.nuro.Views.Background;
import org.example.nuro.Views.Charts;

public class InsightsController {

    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH);
    private static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private record Loaded(List<Insights.Month> months, List<Insights.Spending> spending, List<Insights.Payee> payees) {
    }

    @FXML private BarChart<String, Number> chart;
    @FXML private VBox spending;
    @FXML private VBox payees;
    @FXML private Label message;

    @FXML
    private void initialize() {
        Model model = Model.get();
        Insights insights = model.insights();
        User user = model.user();
        Background.run(() -> new Loaded(insights.months(user), insights.spending(user), insights.topPayees(user)),
                this::show, message::setText);
    }

    private void show(Loaded loaded) {
        chart.getData().setAll(List.of(
                series("Money in", loaded.months(), Insights.Month::in),
                series("Money out", loaded.months(), Insights.Month::out)));
        Charts.keepBarsSlim(chart, loaded.months().size());

        if (loaded.spending().isEmpty()) {
            message.setText("Send money and choose what it is for, and it will be added up here");
            return;
        }
        message.setVisible(false);
        message.setManaged(false);
        BigDecimal most = loaded.spending().get(0).amount();
        spending.getChildren().addAll(loaded.spending().stream()
                .map(part -> bar(part.category().toString(), part.amount(), most)).toList());
        payees.getChildren().addAll(loaded.payees().stream().map(InsightsController::payee).toList());
    }

    private static XYChart.Series<String, Number> series(String name, List<Insights.Month> months,
                                                         Function<Insights.Month, BigDecimal> value) {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName(name);
        for (Insights.Month month : months) {
            BigDecimal amount = value.apply(month);
            series.getData().add(Charts.bar(SHORT.format(month.month()), amount,
                    name + ", " + LONG.format(month.month())));
        }
        return series;
    }

    private static VBox bar(String name, BigDecimal amount, BigDecimal most) {
        ProgressBar bar = new ProgressBar(amount.doubleValue() / most.doubleValue());
        bar.setMinHeight(8);
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.setAccessibleText(name + " " + Money.format(amount));
        return new VBox(6, line(new Label(name), amount), bar);
    }

    private static HBox payee(Insights.Payee payee) {
        Label name = new Label(payee.name());
        name.getStyleClass().add("strong");
        Label address = new Label(payee.address());
        address.getStyleClass().add("quiet");
        VBox text = new VBox(2, name, address);
        return line(text, payee.amount());
    }

    private static HBox line(Region text, BigDecimal amount) {
        Label value = new Label(Money.format(amount));
        value.getStyleClass().add("strong");
        value.setMinWidth(Label.USE_PREF_SIZE);
        text.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(text, Priority.ALWAYS);
        return new HBox(12, text, value);
    }
}
