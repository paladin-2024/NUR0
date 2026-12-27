module org.example.nuro {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;

    opens org.example.nuro.Controllers to javafx.fxml;
    opens org.example.nuro.Controllers.Admin to javafx.fxml;
    opens org.example.nuro.Controllers.Client to javafx.fxml;
    exports org.example.nuro;
    opens org.example.nuro.Views to javafx.fxml;
}
