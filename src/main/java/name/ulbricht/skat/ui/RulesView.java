package name.ulbricht.skat.ui;

import java.util.EnumMap;
import java.util.Map;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * The rules window: the chapters as big buttons on the left, the chosen chapter on the right.
 * "Warum?" opens it at the chapter that fits the situation.
 */
final class RulesView {

    private static final double WIDTH = 900;
    private static final double TEXT_WIDTH = 590;

    private final Texts texts;
    private final Map<RuleTopic, Button> buttons = new EnumMap<>(RuleTopic.class);
    private final Label heading = new Label();
    private final Label text = new Label();
    private final VBox panel;

    RulesView(final Texts texts, final Node closeButton) {
        this.texts = texts;
        final var chapters = new VBox(6);
        for (final var topic : RuleTopic.values()) {
            final var button = new Button(texts.get("rules.title." + topic.name()));
            button.getStyleClass().add("rules-chapter");
            button.setMaxWidth(Double.MAX_VALUE);
            button.setOnAction(event -> show(topic));
            this.buttons.put(topic, button);
            chapters.getChildren().add(button);
        }
        this.heading.getStyleClass().add("panel-heading");
        this.text.getStyleClass().add("rules-text");
        this.text.setWrapText(true);
        this.text.setPrefWidth(TEXT_WIDTH);
        this.text.setMinHeight(Region.USE_PREF_SIZE);
        final var page = new VBox(10, this.heading, this.text);
        HBox.setHgrow(page, Priority.ALWAYS);
        final var body = new HBox(22, chapters, page);

        final var title = new Label(texts.get("rules.title"));
        title.getStyleClass().add("panel-title");
        this.panel = new VBox(14, title, body, closeButton);
        this.panel.getStyleClass().add("panel");
        this.panel.setAlignment(Pos.TOP_LEFT);
        this.panel.setMaxWidth(WIDTH);
        this.panel.setMaxHeight(Region.USE_PREF_SIZE);
    }

    /** Returns the window showing {@code topic}. */
    Node node(final RuleTopic topic) {
        show(topic);
        return this.panel;
    }

    private void show(final RuleTopic topic) {
        this.heading.setText(this.texts.get("rules.title." + topic.name()));
        this.text.setText(this.texts.get("rules.text." + topic.name()));
        for (final var entry : this.buttons.entrySet()) {
            entry.getValue().getStyleClass().remove("on");
            if (entry.getKey() == topic) {
                entry.getValue().getStyleClass().add("on");
            }
        }
    }
}
