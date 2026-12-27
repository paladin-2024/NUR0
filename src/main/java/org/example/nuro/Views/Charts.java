package org.example.nuro.Views;

import java.math.BigDecimal;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Tooltip;
import javafx.util.Duration;
import org.example.nuro.Models.Money;

/** What every bar chart in NURO shares. */
public final class Charts {

    private static final double BAR_WIDTH = 24;

    private Charts() {
    }

    /** JavaFX stretches bars to fill the chart, so the gap has to grow with the width to keep them slim. */
    public static void keepBarsSlim(BarChart<String, Number> chart, int categories) {
        chart.getXAxis().widthProperty().addListener((property, old, width) -> space(chart, categories));
        space(chart, categories);
    }

    private static void space(BarChart<String, Number> chart, int categories) {
        int series = chart.getData().size();
        chart.setCategoryGap(Math.max(8, chart.getXAxis().getWidth() / categories
                - series * BAR_WIDTH - (series - 1) * chart.getBarGap()));
    }

    /** One bar that shows its exact amount when pointed at. */
    public static XYChart.Data<String, Number> bar(String category, BigDecimal amount, String description) {
        XYChart.Data<String, Number> data = new XYChart.Data<>(category, amount);
        data.nodeProperty().addListener((property, old, node) -> {
            Tooltip tooltip = new Tooltip(description + ": " + Money.format(amount));
            tooltip.setShowDelay(Duration.millis(80));
            Tooltip.install(node, tooltip);
        });
        return data;
    }
}
