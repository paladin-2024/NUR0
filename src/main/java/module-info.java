module org.example.nuro {
    requires javafx.controls;
    requires javafx.fxml;

    opens org.example.nuro.Controllers to javafx.fxml;
    exports org.example.nuro;
}
