package org.example.nuro.Models;

import java.awt.image.BufferedImage;
import java.io.File;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumnBase;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.layout.VBox;
import javax.imageio.ImageIO;
import org.example.nuro.Views.ViewFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

/** Drives the real screens on demo data and leaves a picture of each in target/screens. No window opens. */
class ScreensTest {

    private static TestDatabase test;
    private static final List<Throwable> UNCAUGHT = new CopyOnWriteArrayList<>();
    private static Scene scene;

    @BeforeAll
    static void start() throws Exception {
        try {
            Platform.startup(() -> { });
        } catch (UnsupportedOperationException e) {
            abort("JavaFX needs a display");
        }
        Platform.setImplicitExit(false);
        test = new TestDatabase();
        FirstRun.demo(test.database, new Bank(test.database));
        Model.get().connect(test.database);
        new File("target/screens").mkdirs();
        onScreen(() -> {
            Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> UNCAUGHT.add(error));
            return null;
        });
        scene = onScreen(ViewFactory::createScene);
    }

    @AfterAll
    static void stop() throws Exception {
        if (test != null) {
            test.close();
        }
    }

    @Test
    void customersAndAdministratorsCanDoTheirWork() throws Exception {
        picture("sign-in");
        press("#login_btn");
        waitForNotice("Enter your payee address and password");
        type("#payee_address_field", "@amina");
        type("#password_field", "wrong password");
        press("#login_btn");
        waitForNotice("That address, password and account type do not match");
        picture("sign-in-error");

        signIn("@amina");
        waitFor(() -> !list().getItems().isEmpty());
        BigDecimal before = new BigDecimal(label("#balance").replaceAll("[$,]", ""));
        picture("overview");
        type("#payee", "@nobody");
        type("#amount", "12.50");
        press("#send");
        waitForNotice("No customer uses @nobody");
        picture("overview-error");
        type("#payee", "@joel");
        press("#send");
        waitForNotice("Sent $12.50 to @joel");
        waitFor(() -> label("#balance").equals(Money.format(before.subtract(new BigDecimal("12.50")))));

        open("Transactions");
        waitFor(() -> list().getItems().size() > 40);
        picture("transactions");
        type("#search", "coffee");
        waitFor(() -> list().getItems().size() == 12);
        type("#search", "zzz");
        waitFor(() -> label("#empty").startsWith("Nothing matches"));
        picture("transactions-empty");

        open("Accounts");
        waitFor(() -> !((ChoiceBox<?>) find("#to")).getItems().isEmpty());
        type("#amount", "20");
        press("#move");
        waitForNotice("Moved $20.00 to Business");
        picture("accounts");

        open("Goals");
        waitFor(() -> find("#list") != null && ((ListView<?>) find("#list")).getItems().size() == 2);
        type("#amount", "35");
        press("#putAside");
        waitForNotice("Put $35.00 aside for New laptop");
        picture("goals");

        open("Requests");
        waitFor(() -> find("#received") != null && ((VBox) find("#received")).getChildren().size() == 2);
        type("#payer", "@sarah");
        type("#amount", "15");
        press("#ask");
        waitForNotice("Asked @sarah for $15.00");
        waitFor(() -> ((VBox) find("#sent")).getChildren().size() == 2);
        pressText("Pay");
        waitFor(() -> all(Label.class).anyMatch(label -> label.getText().startsWith("Paid $")));
        waitFor(() -> buttonWith("Pay") != null && all(Label.class).anyMatch(label -> label.getText().equals("Paid")));
        waitFor(() -> all(ToggleButton.class).anyMatch(item -> item.getText().equals("Requests (1)")));
        picture("requests");

        open("Standing orders");
        waitFor(() -> find("#rows") != null && ((VBox) find("#rows")).getChildren().size() == 2);
        type("#payee", "@joel");
        type("#amount", "30");
        press("#create");
        waitForNotice("Set up. The first payment is on");
        waitFor(() -> ((VBox) find("#rows")).getChildren().size() == 3);
        pressText("Cancel");
        waitForNotice("Cancelled the payments to");
        picture("standing-orders");

        open("Insights");
        waitFor(() -> find("#payees") != null && ((VBox) find("#payees")).getChildren().size() == 4);
        picture("insights");

        open("Profile");
        type("#current", FirstRun.DEMO_PASSWORD);
        type("#next", "short");
        type("#repeat", "short");
        press("#save");
        waitForNotice("Use at least 8 characters");
        picture("profile");

        onScreen(() -> {
            scene.getRoot().lookupAll(".nav-item").stream().filter(Button.class::isInstance)
                    .forEach(node -> ((Button) node).fire());
            return null;
        });
        onScreen(() -> {
            ((ChoiceBox<?>) find("#acc_selector")).getSelectionModel().select(1);
            return null;
        });
        signIn("@admin");
        waitFor(() -> label("#held").startsWith("$"));
        picture("bank");

        open("Clients");
        waitFor(() -> find("#clients") != null && !((TableView<?>) find("#clients")).getItems().isEmpty());
        picture("clients");
        onScreen(() -> {
            ((TableView<?>) find("#clients")).getSelectionModel().select(3);
            return null;
        });
        press("#manage");
        waitFor(() -> find("#rows") != null && !((VBox) find("#rows")).getChildren().isEmpty());
        pressText("Freeze");
        waitFor(() -> buttonWith("Unfreeze") != null);
        pressText("Open savings");
        waitFor(() -> ((VBox) find("#rows")).getChildren().size() == 2);
        picture("client");

        open("New client");
        type("#firstName", "David");
        type("#lastName", "Okello");
        type("#payeeAddress", "@amina");
        type("#password", "first password");
        press("#create");
        waitForNotice("@amina is already taken");
        picture("new-client");
        type("#payeeAddress", "@david");
        press("#create");
        waitForNotice("David Okello can sign in now");

        open("Cash desk");
        waitFor(() -> ((ComboBox<?>) find("#client")).getItems().size() == 5);
        onScreen(() -> {
            ((ComboBox<?>) find("#client")).getSelectionModel().select(1);
            return null;
        });
        type("#amount", "75.00");
        press("#deposit");
        waitForNotice("Deposited $75.00 for");
        picture("cash-desk");

        open("Activity");
        waitFor(() -> find("#activity") != null && ((TableView<?>) find("#activity")).getItems().size() > 40);
        picture("activity");
    }

    private static void signIn(String address) throws Exception {
        type("#payee_address_field", address);
        type("#password_field", FirstRun.DEMO_PASSWORD);
        press("#login_btn");
        waitFor(() -> find("#nav") != null);
    }

    private static void open(String page) throws Exception {
        onScreen(() -> {
            scene.getRoot().lookupAll(".nav-item").stream()
                    .filter(node -> node instanceof ToggleButton item && item.getText().startsWith(page))
                    .forEach(node -> ((ToggleButton) node).fire());
            return null;
        });
    }

    private static void type(String field, String text) throws Exception {
        onScreen(() -> {
            ((TextField) find(field)).setText(text);
            return null;
        });
    }

    private static void press(String button) throws Exception {
        waitFor(() -> !find(button).isDisabled());
        onScreen(() -> {
            ((Button) find(button)).fire();
            return null;
        });
    }

    private static Button buttonWith(String text) {
        return all(Button.class).filter(button -> text.equals(button.getText())).findFirst().orElse(null);
    }

    private static void pressText(String text) throws Exception {
        waitFor(() -> buttonWith(text) != null && !buttonWith(text).isDisabled());
        onScreen(() -> {
            buttonWith(text).fire();
            return null;
        });
    }

    private static void waitForNotice(String start) throws Exception {
        waitFor(() -> find("#notice") != null && find("#notice").isVisible() && find("#notice").lookupAll(".label").stream()
                .anyMatch(node -> ((Label) node).getText().startsWith(start)));
    }

    private static void waitFor(BooleanSupplier condition) throws Exception {
        for (long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10); System.nanoTime() < end; Thread.sleep(20)) {
            if (onScreen(() -> {
                scene.getRoot().applyCss(); // Nothing lays out a window that is never shown.
                scene.getRoot().layout();
                return condition.getAsBoolean();
            })) {
                return;
            }
        }
        picture("failure");
        fail("Timed out; target/screens/failure.png shows where");
    }

    @SuppressWarnings("unchecked")
    private static ListView<Transaction> list() {
        return (ListView<Transaction>) find("#transactions");
    }

    private static String label(String id) {
        return ((Label) find(id)).getText();
    }

    private static Node find(String selector) {
        return scene.getRoot().lookup(selector);
    }

    private static void picture(String name) throws Exception {
        assertEquals(List.of(), UNCAUGHT, "Errors on the UI thread by " + name);
        assertTrue(onScreen(ScreensTest::columnsFit), "A table column is squeezed or out of view on " + name);
        assertEquals("", onScreen(ScreensTest::fieldsWithoutLabel), "Fields a screen reader cannot name on " + name);
        onScreen(() -> scene.snapshot(null)); // The first pass lays out new cells, the second one draws them.
        Image shot = onScreen(() -> scene.snapshot(null));
        int width = (int) shot.getWidth();
        int height = (int) shot.getHeight();
        int[] pixels = new int[width * height];
        shot.getPixelReader().getPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, width, height, pixels, 0, width);
        assertTrue(ImageIO.write(image, "png", new File("target/screens/" + name + ".png")));
    }

    private static boolean columnsFit() {
        return all(TableView.class).allMatch(table -> {
            var widths = ((TableView<?>) table).getColumns().stream().mapToDouble(TableColumnBase::getWidth).summaryStatistics();
            return widths.getMin() >= 100 && widths.getSum() <= table.getWidth();
        });
    }

    private static String fieldsWithoutLabel() {
        Set<Node> labelled = all(Label.class).map(Label::getLabelFor).filter(Objects::nonNull).collect(Collectors.toSet());
        return all(Control.class)
                .filter(node -> node instanceof TextField || node instanceof ChoiceBox || node instanceof ComboBoxBase)
                .filter(node -> !(node.getParent() instanceof ComboBoxBase)) // A date picker's own text box.
                .filter(node -> !labelled.contains(node) && node.getAccessibleText() == null)
                .map(Node::getId).collect(Collectors.joining(", "));
    }

    private static <N extends Node> Stream<N> all(Class<N> type) {
        return under(scene.getRoot()).filter(type::isInstance).map(type::cast);
    }

    private static Stream<Node> under(Node node) {
        return Stream.concat(Stream.of(node), node instanceof Parent parent
                ? parent.getChildrenUnmodifiable().stream().flatMap(ScreensTest::under) : Stream.empty());
    }

    private static <T> T onScreen(Supplier<T> work) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                result.complete(work.get());
            } catch (Throwable e) {
                result.completeExceptionally(e);
            }
        });
        return result.get(20, TimeUnit.SECONDS);
    }
}
