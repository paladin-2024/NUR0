package org.example.nuro;

import javafx.application.Application;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import org.example.nuro.Views.ViewFactory;

public class App extends Application {

    @Override
    public void start(Stage stage) {
        stage.setTitle("NURO Bank");
        stage.getIcons().add(new Image(App.class.getResource("/images/safe.png").toExternalForm()));
        stage.setMinWidth(1180);
        stage.setMinHeight(700);
        stage.setScene(ViewFactory.createScene());
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
