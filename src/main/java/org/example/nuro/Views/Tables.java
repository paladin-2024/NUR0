package org.example.nuro.Views;

import java.util.function.Function;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

public final class Tables {

    private Tables() {
    }

    public static <T> void text(TableView<T> table, String title, Function<T, String> value) {
        column(table, title, value);
    }

    /** Right-aligned, so the digits line up. */
    public static <T> void money(TableView<T> table, String title, Function<T, String> value) {
        column(table, title, value).getStyleClass().add("number");
    }

    private static <T> TableColumn<T, String> column(TableView<T> table, String title, Function<T, String> value) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(row -> new ReadOnlyStringWrapper(value.apply(row.getValue())));
        column.setSortable(false);
        column.setReorderable(false);
        table.getColumns().add(column);
        return column;
    }
}
