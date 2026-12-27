package org.example.nuro.Controllers.Client;

import java.util.Locale;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import org.example.nuro.Models.Model;
import org.example.nuro.Models.Transaction;
import org.example.nuro.Views.Background;
import org.example.nuro.Views.TransactionCell;

public class TransactionsController {

    private enum Filter {
        ALL("All transactions", null),
        IN("Money in", Transaction.Direction.IN),
        OUT("Money out", Transaction.Direction.OUT),
        BETWEEN_OWN("Between your accounts", Transaction.Direction.BETWEEN_OWN);

        private final String label;
        private final Transaction.Direction direction;

        Filter(String label, Transaction.Direction direction) {
            this.label = label;
            this.direction = direction;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final ObservableList<Transaction> all = FXCollections.observableArrayList();
    private final FilteredList<Transaction> shown = new FilteredList<>(all);

    @FXML private TextField search;
    @FXML private ChoiceBox<Filter> filter;
    @FXML private ListView<Transaction> transactions;
    @FXML private Label empty;

    @FXML
    private void initialize() {
        filter.getItems().setAll(Filter.values());
        filter.setValue(Filter.ALL);
        filter.valueProperty().addListener((property, old, value) -> applyFilter());
        search.textProperty().addListener((property, old, value) -> applyFilter());
        transactions.setCellFactory(list -> new TransactionCell());
        transactions.setFixedCellSize(TransactionCell.HEIGHT);
        transactions.setItems(shown);

        Model model = Model.get();
        Background.run(() -> model.bank().transactions(model.user()), result -> {
            all.setAll(result);
            empty.setText(result.isEmpty() ? "Payments and deposits will be listed here"
                    : "Nothing matches. Try another name or filter");
        }, empty::setText);
    }

    private void applyFilter() {
        String text = search.getText().strip().toLowerCase(Locale.ROOT);
        Transaction.Direction direction = filter.getValue().direction;
        shown.setPredicate(transaction -> (direction == null || transaction.direction() == direction)
                && (transaction.party() + " " + transaction.note()).toLowerCase(Locale.ROOT).contains(text));
    }
}
