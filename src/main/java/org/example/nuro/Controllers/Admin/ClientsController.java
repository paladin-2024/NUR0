package org.example.nuro.Controllers.Admin;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.function.Function;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;
import org.example.nuro.Models.Account;
import org.example.nuro.Models.Client;
import org.example.nuro.Models.Model;
import org.example.nuro.Models.Money;
import org.example.nuro.Views.Background;
import org.example.nuro.Views.ViewFactory;

public class ClientsController {

    private final ObservableList<Client> all = FXCollections.observableArrayList();
    private final FilteredList<Client> shown = new FilteredList<>(all);

    @FXML private Label summary;
    @FXML private TextField search;
    @FXML private TableView<Client> clients;
    @FXML private Label empty;
    @FXML private Button manage;

    @FXML
    private void initialize() {
        text("Name", client -> client.user().fullName());
        text("Payee address", client -> client.user().payeeAddress());
        for (Account.Type type : Account.Type.values()) {
            money(type.toString(), client -> client.accounts().stream()
                    .filter(account -> account.type() == type).findFirst()
                    .map(account -> Money.format(account.balance())).orElse("\u2013"));
        }
        money("Total", client -> Money.format(client.total()));
        clients.setItems(shown);
        manage.disableProperty().bind(clients.getSelectionModel().selectedItemProperty().isNull());
        clients.setOnMouseClicked(click -> {
            if (click.getButton() == MouseButton.PRIMARY && click.getClickCount() == 2) {
                manageClient();
            }
        });
        search.textProperty().addListener((property, old, value) -> {
            String wanted = value.strip().toLowerCase(Locale.ROOT);
            shown.setPredicate(client -> client.toString().toLowerCase(Locale.ROOT).contains(wanted));
        });

        Model model = Model.get();
        Background.run(() -> model.bank().clients(model.user()), result -> {
            all.setAll(result);
            BigDecimal held = result.stream().map(Client::total).reduce(BigDecimal.ZERO, BigDecimal::add);
            summary.setText(result.size() + (result.size() == 1 ? " client holding " : " clients holding ")
                    + Money.format(held));
            empty.setText(result.isEmpty() ? "Clients you add under New client will be listed here"
                    : "Nobody matches. Try another name or address");
        }, empty::setText);
    }

    @FXML
    private void manageClient() {
        Client selected = clients.getSelectionModel().getSelectedItem();
        if (selected != null) {
            ViewFactory.open("Admin/Client", (ClientController page) -> page.show(selected.user()));
        }
    }

    private TableColumn<Client, String> text(String title, Function<Client, String> value) {
        TableColumn<Client, String> column = new TableColumn<>(title);
        column.setCellValueFactory(row -> new ReadOnlyStringWrapper(value.apply(row.getValue())));
        column.setSortable(false);
        column.setReorderable(false);
        clients.getColumns().add(column);
        return column;
    }

    private void money(String title, Function<Client, String> value) {
        text(title, value).getStyleClass().add("number");
    }
}
