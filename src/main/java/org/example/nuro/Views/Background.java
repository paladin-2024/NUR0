package org.example.nuro.Views;

import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.application.Platform;
import org.example.nuro.Models.BankException;

/** Runs bank calls away from the UI thread and brings the answer back to it. */
public final class Background {

    private static final System.Logger LOG = System.getLogger(Background.class.getName());

    private Background() {
    }

    public static <T> void run(Supplier<T> work, Consumer<T> onDone, Consumer<String> onError) {
        Thread.ofVirtual().start(() -> {
            try {
                T result = work.get();
                Platform.runLater(() -> onDone.accept(result));
            } catch (BankException e) {
                Platform.runLater(() -> onError.accept(e.getMessage()));
            } catch (RuntimeException e) {
                LOG.log(System.Logger.Level.ERROR, "Bank call failed", e);
                Platform.runLater(() -> onError.accept(
                        "NURO could not reach its database. Check that PostgreSQL is running, then try again"));
            }
        });
    }
}
