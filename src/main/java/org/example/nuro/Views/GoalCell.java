package org.example.nuro.Views;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.example.nuro.Models.Goal;
import org.example.nuro.Models.Money;

public class GoalCell extends ListCell<Goal> {

    private final Label name = new Label();
    private final Label percent = new Label();
    private final Label saved = new Label();
    private final ProgressBar bar = new ProgressBar();
    private final VBox box;

    public GoalCell() {
        getStyleClass().add("goal");
        name.getStyleClass().add("strong");
        percent.getStyleClass().add("strong");
        percent.setMinWidth(USE_PREF_SIZE);
        saved.getStyleClass().add("quiet");
        name.setMaxWidth(Double.MAX_VALUE);
        bar.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(name, Priority.ALWAYS);
        HBox heading = new HBox(12, name, percent);
        heading.setAlignment(Pos.CENTER_LEFT);
        box = new VBox(8, heading, bar, saved);
        setPrefWidth(0);
    }

    @Override
    protected void updateItem(Goal goal, boolean empty) {
        super.updateItem(goal, empty);
        if (empty || goal == null) {
            setGraphic(null);
            return;
        }
        name.setText(goal.name());
        percent.setText(Math.round(Math.floor(goal.progress() * 100)) + "%");
        bar.setProgress(goal.progress());
        saved.setText(Money.format(goal.saved()) + " of " + Money.format(goal.target()));
        setGraphic(box);
    }
}
