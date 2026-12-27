package org.example.nuro.Controllers;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import org.example.nuro.Models.Model;
import org.example.nuro.Models.User;
import org.example.nuro.Views.Background;
import org.example.nuro.Views.Notice;

public class ProfileController {

    private final Model model = Model.get();
    private final User user = model.user();

    @FXML private Label name;
    @FXML private Label address;
    @FXML private Label role;
    @FXML private PasswordField current;
    @FXML private PasswordField next;
    @FXML private PasswordField repeat;
    @FXML private Button save;
    @FXML private Notice notice;

    @FXML
    private void initialize() {
        name.setText(user.fullName());
        address.setText(user.payeeAddress());
        role.setText(user.role().toString());
    }

    @FXML
    private void changePassword() {
        String from = current.getText();
        String to = next.getText();
        if (!to.equals(repeat.getText())) {
            notice.error("The two new passwords are different. Type them again");
            return;
        }
        save.setDisable(true);
        Background.run(() -> {
            model.bank().changePassword(user, from, to);
            return null;
        }, done -> {
            save.setDisable(false);
            current.clear();
            next.clear();
            repeat.clear();
            notice.success("Password changed. Use the new one next time you sign in");
        }, message -> {
            save.setDisable(false);
            notice.error(message);
        });
    }
}
