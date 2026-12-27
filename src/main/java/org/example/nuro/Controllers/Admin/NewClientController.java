package org.example.nuro.Controllers.Admin;

import java.util.ArrayList;
import java.util.List;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import org.example.nuro.Models.Account;
import org.example.nuro.Models.Model;
import org.example.nuro.Views.Background;
import org.example.nuro.Views.Notice;

public class NewClientController {

    @FXML private TextField firstName;
    @FXML private TextField lastName;
    @FXML private TextField payeeAddress;
    @FXML private PasswordField password;
    @FXML private CheckBox personal;
    @FXML private CheckBox business;
    @FXML private CheckBox savings;
    @FXML private Button create;
    @FXML private Notice notice;

    @FXML
    private void createClient() {
        String first = firstName.getText();
        String last = lastName.getText();
        String payee = payeeAddress.getText();
        String secret = password.getText();
        List<Account.Type> types = new ArrayList<>();
        if (personal.isSelected()) {
            types.add(Account.Type.PERSONAL);
        }
        if (business.isSelected()) {
            types.add(Account.Type.BUSINESS);
        }
        if (savings.isSelected()) {
            types.add(Account.Type.SAVINGS);
        }
        notice.clear();
        create.setDisable(true);
        Model model = Model.get();
        Background.run(() -> {
            model.bank().createCustomer(model.user(), first, last, payee, secret, types);
            return null;
        }, done -> {
            create.setDisable(false);
            firstName.clear();
            lastName.clear();
            payeeAddress.clear();
            password.clear();
            notice.success(first.strip() + " " + last.strip() + " can sign in now");
            firstName.requestFocus();
        }, error -> {
            create.setDisable(false);
            notice.error(error);
        });
    }
}
