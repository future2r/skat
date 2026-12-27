package name.ulbricht.skat.ui;

import java.util.ArrayList;
import java.util.List;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/**
 * The bar at the top of the table: a bold title, further items, an optional points badge and
 * buttons on the right. The items are ordered by importance; if the bar is too narrow, the last
 * ones are left out instead of cutting every text short.
 */
final class TopBar extends HBox {

    /** Room kept free, as text may come out a little wider on screen than measured. */
    private static final double RESERVE = 12;

    private String title = "";
    private List<String> items = List.of();
    private String points;
    private List<Button> buttons = List.of();

    TopBar() {
        getStyleClass().add("top-bar");
    }

    /** Shows the given content; {@code newPoints} may be {@code null}. */
    void show(final String newTitle, final List<String> newItems, final String newPoints,
            final List<Button> newButtons) {
        this.title = newTitle;
        this.items = List.copyOf(newItems);
        this.points = newPoints;
        this.buttons = List.copyOf(newButtons);
        fill();
    }

    /** Changes the size and shows as many items as fit now. */
    void resizeTo(final double width, final double height) {
        setPrefSize(width, height);
        fill();
    }

    private void fill() {
        getChildren().clear();
        getChildren().add(uncutLabel(this.title, "title"));
        final var itemLabels = new ArrayList<Label>();
        for (final var item : this.items) {
            itemLabels.add(uncutLabel(item));
        }
        getChildren().addAll(itemLabels);
        final var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        getChildren().add(spacer);
        if (this.points != null) {
            getChildren().add(uncutLabel(this.points, "pill"));
        }
        for (final var button : this.buttons) {
            button.setMinWidth(Region.USE_PREF_SIZE);
            getChildren().add(button);
        }
        // Without the styles the widths would be measured with the wrong font.
        applyCss();
        while (!itemLabels.isEmpty() && contentWidth() > getPrefWidth() - RESERVE) {
            getChildren().remove(itemLabels.remove(itemLabels.size() - 1));
        }
    }

    private static Label uncutLabel(final String text, final String... styleClasses) {
        final var label = new Label(text);
        label.getStyleClass().addAll(styleClasses);
        label.setMinWidth(Region.USE_PREF_SIZE);
        return label;
    }

    /** The width the children need, without stretching. */
    private double contentWidth() {
        var width = snappedLeftInset() + snappedRightInset();
        for (final var child : getChildren()) {
            width += child.prefWidth(-1);
        }
        return width + getSpacing() * Math.max(0, getChildren().size() - 1);
    }
}
