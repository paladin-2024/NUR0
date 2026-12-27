package org.example.nuro.Views;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javafx.scene.Group;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/** A Heroicon from /icons, drawn at 20px. The stylesheet colours it through -icon. */
public class Icon extends StackPane {

    private static final Pattern PATH = Pattern.compile("\\sd=\"([^\"]+)\"");
    private static final double SCALE = 20 / 24.0;

    private String name;

    public Icon() {
        setMinSize(20, 20);
        setMaxSize(20, 20);
    }

    public Icon(String name) {
        this();
        setName(name);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
        // The clear square keeps every icon on the same 24-unit grid, whatever its shape.
        Group drawing = new Group(new Rectangle(24, 24, null));
        Matcher path = PATH.matcher(read(name));
        while (path.find()) {
            SVGPath line = new SVGPath();
            line.setContent(path.group(1));
            line.setStrokeLineCap(StrokeLineCap.ROUND);
            line.setStrokeLineJoin(StrokeLineJoin.ROUND);
            line.getStyleClass().add("icon-line");
            drawing.getChildren().add(line);
        }
        drawing.setScaleX(SCALE);
        drawing.setScaleY(SCALE);
        getChildren().setAll(new Group(drawing));
    }

    private static String read(String name) {
        try (InputStream svg = Icon.class.getResourceAsStream("/icons/" + name + ".svg")) {
            if (svg == null) {
                throw new IllegalArgumentException("No icon called " + name);
            }
            return new String(svg.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
