package org.example.nuro.Controllers;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.VBox;
import org.example.nuro.Models.Model;
import org.example.nuro.Models.MoneyRequest;
import org.example.nuro.Models.User;
import org.example.nuro.Views.Background;
import org.example.nuro.Views.Icon;
import org.example.nuro.Views.Page;
import org.example.nuro.Views.ViewFactory;

/** The sidebar and the page beside it, for customers and administrators alike. */
public class ShellController {

    private ToggleButton requestsItem;

    @FXML private VBox nav;
    @FXML private Label name;
    @FXML private Label address;
    @FXML private ScrollPane content;

    @FXML
    private void initialize() {
        ViewFactory.setContent(content);
        User user = Model.get().user();
        name.setText(user.fullName());
        address.setText(user.payeeAddress());

        ToggleGroup group = new ToggleGroup();
        for (Page page : Page.of(user.role())) {
            ToggleButton item = new ToggleButton(page.title, new Icon(page.icon));
            item.getStyleClass().setAll("nav-item");
            item.setToggleGroup(group);
            item.setOnAction(event -> open(item, page));
            nav.getChildren().add(item);
            if (page == Page.REQUESTS) {
                requestsItem = item;
            }
        }
        ((ToggleButton) nav.getChildren().get(0)).fire();
    }

    private void open(ToggleButton item, Page page) {
        countRequests();
        item.setSelected(true); // A second click on a toggle would clear it.
        ViewFactory.open(page.fxml);
    }

    /** Counted again on every page change, which is when a new request or an answer matters. */
    private void countRequests() {
        if (requestsItem == null) {
            return;
        }
        Model model = Model.get();
        User user = model.user();
        Background.run(() -> model.requests().list(user).stream().filter(MoneyRequest::needsAnswer).count(),
                waiting -> requestsItem.setText(Page.REQUESTS.title + (waiting == 0 ? "" : " (" + waiting + ")")),
                error -> { });
    }

    @FXML
    private void signOut() {
        Model.get().setUser(null);
        ViewFactory.showLogin();
    }
}
