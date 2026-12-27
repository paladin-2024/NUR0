package org.example.nuro.Views;

import javafx.scene.control.Label;
import javafx.scene.layout.HBox;

/** One line under a form that says what went wrong or what was done. Takes no space while empty. */
public class Notice extends HBox {

    public Notice() {
        clear();
    }

    public void error(String message) {
        show("error", "exclamation-circle", message);
    }

    public void success(String message) {
        show("success", "check-circle", message);
    }

    public void clear() {
        setVisible(false);
        setManaged(false);
    }

    private void show(String kind, String icon, String message) {
        Label text = new Label(message);
        text.setWrapText(true);
        text.setMinHeight(USE_PREF_SIZE);
        getStyleClass().setAll("notice", kind);
        getChildren().setAll(new Icon(icon), text);
        setVisible(true);
        setManaged(true);
    }
}
