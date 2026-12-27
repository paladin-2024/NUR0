package org.example.nuro.Views;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;

/** Loads screens and swaps them inside the one window. */
public final class ViewFactory {

    private static Scene scene;

    private ViewFactory() {
    }

    public static Scene createScene() {
        scene = new Scene(load("Login"), 1200, 780);
        scene.getStylesheets().add(ViewFactory.class.getResource("/Styles/nuro.css").toExternalForm());
        return scene;
    }

    public static void showLogin() {
        scene.setRoot(load("Login"));
    }

    public static void showShell() {
        scene.setRoot(load("Shell"));
    }

    public static Parent load(String name) {
        URL location = ViewFactory.class.getResource("/fxml/" + name + ".fxml");
        if (location == null) {
            throw new IllegalArgumentException("No screen called " + name);
        }
        try {
            return FXMLLoader.load(location);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load " + location, e);
        }
    }
}
