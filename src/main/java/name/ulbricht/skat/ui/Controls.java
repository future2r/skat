package name.ulbricht.skat.ui;

import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Creates the buttons, texts and panels that all parts of the table have in common.
 */
final class Controls {

    private Controls() {
    }

    static VBox panel(final double width, final Node... children) {
        final var panel = new VBox(12, children);
        panel.getStyleClass().add("panel");
        panel.setAlignment(Pos.CENTER);
        panel.setMaxWidth(width);
        panel.setMaxHeight(Region.USE_PREF_SIZE);
        return panel;
    }

    static Label label(final String text, final String styleClass) {
        final var label = new Label(text);
        label.getStyleClass().add(styleClass);
        label.setWrapText(true);
        return label;
    }

    static Node helpBox(final String text) {
        final var icon = new Label("?");
        icon.getStyleClass().add("help-icon");
        final var sentence = new Label(text);
        sentence.setWrapText(true);
        final var box = new HBox(10, icon, sentence);
        box.getStyleClass().add("help-box");
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    static Button button(final String text, final EventHandler<ActionEvent> action, final String... styleClasses) {
        final var button = new Button(text);
        button.getStyleClass().addAll(styleClasses);
        button.setOnAction(action);
        return button;
    }

    /** Marks the button the tip suggests with a glow. */
    static void markTip(final Button button, final boolean suggested) {
        if (suggested) {
            button.getStyleClass().add("tip");
        }
    }

    /** The button at the bottom of a window that closes it. */
    static Node closeButton(final Texts texts, final Runnable close) {
        final var row = new HBox(button(texts.get("button.close"), event -> close.run(), "go", "big"));
        row.setAlignment(Pos.CENTER);
        return row;
    }
}
