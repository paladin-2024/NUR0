package org.example.nuro.Views;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.example.nuro.Models.Category;
import org.example.nuro.Models.Money;
import org.example.nuro.Models.Transaction;

/** One statement line: what it was, when, and how much. */
public class TransactionCell extends ListCell<Transaction> {

    public static final double HEIGHT = 64;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);

    private final StackPane badge = new StackPane();
    private final Label party = new Label();
    private final Label note = new Label();
    private final Label date = new Label();
    private final Label amount = new Label();
    private final HBox line;

    public TransactionCell() {
        getStyleClass().add("transaction");
        badge.setMinSize(36, 36);
        badge.setMaxSize(36, 36);
        party.getStyleClass().add("strong");
        note.getStyleClass().add("quiet");
        date.getStyleClass().add("quiet");
        date.setMinWidth(USE_PREF_SIZE);
        amount.getStyleClass().add("amount");
        amount.setMinWidth(120);
        amount.setAlignment(Pos.CENTER_RIGHT);

        VBox text = new VBox(2, party, note);
        text.setAlignment(Pos.CENTER_LEFT);
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        line = new HBox(14, badge, text, date, amount);
        line.setAlignment(Pos.CENTER_LEFT);
        setPrefWidth(0); // Long notes shorten instead of making the list scroll sideways.
    }

    @Override
    protected void updateItem(Transaction transaction, boolean empty) {
        super.updateItem(transaction, empty);
        if (empty || transaction == null) {
            setGraphic(null);
            return;
        }
        String icon = switch (transaction.direction()) {
            case IN -> "arrow-down-left";
            case OUT -> "arrow-up-right";
            case BETWEEN_OWN -> "arrows-right-left";
        };
        String sign = switch (transaction.direction()) {
            case IN -> "+";
            case OUT -> "\u2212";
            case BETWEEN_OWN -> "";
        };
        badge.getChildren().setAll(new Icon(icon));
        badge.getStyleClass().setAll("badge", transaction.direction() == Transaction.Direction.IN ? "in" : "other");
        party.setText(transaction.party());
        String category = transaction.category() == Category.OTHER ? "" : transaction.category().toString();
        note.setText(transaction.note().isEmpty() ? category : transaction.note());
        note.setManaged(!note.getText().isEmpty());
        date.setText(transaction.at().atZoneSameInstant(ZoneId.systemDefault()).format(DATE));
        amount.setText(sign + Money.format(transaction.amount()));
        setGraphic(line);
    }
}
