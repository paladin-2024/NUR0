package org.example.nuro.Views;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.function.Consumer;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;

/** Loads screens and swaps them inside the one window. */
public final class ViewFactory {

    private static Scene scene;
    private static ScrollPane content;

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

    /** Tells the factory where pages go; the shell calls this once it is built. */
    public static void setContent(ScrollPane pane) {
        content = pane;
    }

    public static void open(String page) {
        content.setContent(load(page));
    }

    /** Opens a page about one thing, handing that thing to the page's controller. */
    public static <C> void open(String page, Consumer<C> setUp) {
        content.setContent(load(page, setUp));
    }

    public static Parent load(String name) {
        return load(name, controller -> { });
    }

    private static <C> Parent load(String name, Consumer<C> setUp) {
        URL location = ViewFactory.class.getResource("/fxml/" + name + ".fxml");
        if (location == null) {
            throw new IllegalArgumentException("No screen called " + name);
        }
        try {
            FXMLLoader loader = new FXMLLoader(location);
            Parent view = loader.load();
            setUp.accept(loader.getController());
            return view;
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load " + location, e);
        }
    }
}
