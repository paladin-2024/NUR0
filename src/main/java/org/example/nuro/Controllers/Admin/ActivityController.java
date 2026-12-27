package org.example.nuro.Controllers.Admin;

import java.util.List;
import java.util.Locale;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import org.example.nuro.Models.BankReport.Activity;
import org.example.nuro.Models.Model;
import org.example.nuro.Models.Money;
import org.example.nuro.Views.Background;
import org.example.nuro.Views.Dates;
import org.example.nuro.Views.Tables;

public class ActivityController {

    private static final double SCROLL_BAR = 20;

    private final ObservableList<Activity> all = FXCollections.observableArrayList();
    private final FilteredList<Activity> shown = new FilteredList<>(all);

    @FXML private TextField search;
    @FXML private TableView<Activity> activity;
    @FXML private Label empty;

    @FXML
    private void initialize() {
        Tables.text(activity, "When", line -> Dates.time(line.at()));
        Tables.text(activity, "From", Activity::from);
        Tables.text(activity, "To", Activity::to);
        Tables.text(activity, "Note", Activity::note);
        Tables.money(activity, "Amount", line -> Money.format(line.amount()));
        // By hand: the built-in policy squeezes the last column to nothing once another has a fixed width.
        List<TableColumn<Activity, ?>> columns = activity.getColumns();
        columns.get(0).setPrefWidth(190);
        columns.get(4).setPrefWidth(150);
        columns.subList(1, 4).forEach(column ->
                column.prefWidthProperty().bind(activity.widthProperty().subtract(190 + 150 + SCROLL_BAR).divide(3)));
        activity.setItems(shown);
        search.textProperty().addListener((property, old, value) -> {
            String wanted = value.strip().toLowerCase(Locale.ROOT);
            shown.setPredicate(line -> (line.from() + " " + line.to() + " " + line.note()).toLowerCase(Locale.ROOT)
                    .contains(wanted));
        });

        Model model = Model.get();
        Background.run(() -> model.report().activity(model.user()), lines -> {
            all.setAll(lines);
            empty.setText(lines.isEmpty() ? "Payments, deposits and pay-outs will be listed here"
                    : "Nothing matches. Try another name or note");
        }, empty::setText);
    }
}
