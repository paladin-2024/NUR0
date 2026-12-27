package org.example.nuro.Controllers;

import java.util.Optional;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import org.example.nuro.Models.Model;
import org.example.nuro.Models.Role;
import org.example.nuro.Models.User;
import org.example.nuro.Views.Background;
import org.example.nuro.Views.Notice;
import org.example.nuro.Views.ViewFactory;

public class LoginController {

    @FXML private ChoiceBox<Role> acc_selector;
    @FXML private TextField payee_address_field;
    @FXML private PasswordField password_field;
    @FXML private Button login_btn;
    @FXML private Notice notice;

    @FXML
    private void initialize() {
        acc_selector.getItems().setAll(Role.values());
        acc_selector.setValue(Role.CUSTOMER);
        Platform.runLater(payee_address_field::requestFocus);
    }

    @FXML
    private void signIn() {
        String payeeAddress = payee_address_field.getText();
        String password = password_field.getText();
        Role role = acc_selector.getValue();
        if (payeeAddress.isBlank() || password.isEmpty()) {
            notice.error("Enter your payee address and password");
            return;
        }
        notice.clear();
        login_btn.setDisable(true);
        Model model = Model.get();
        Background.run(() -> {
            // Here and not at launch, so signing in works as soon as the database is back.
            model.prepare();
            return model.bank().signIn(payeeAddress, password, role);
        }, this::finish, this::fail);
    }

    private void finish(Optional<User> user) {
        if (user.isEmpty()) {
            password_field.clear();
            fail("That address, password and account type do not match. Check all three");
            return;
        }
        Model.get().setUser(user.get());
        ViewFactory.showShell();
    }

    private void fail(String message) {
        login_btn.setDisable(false);
        notice.error(message);
    }
}
