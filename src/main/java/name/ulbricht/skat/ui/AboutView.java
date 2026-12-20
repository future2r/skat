package name.ulbricht.skat.ui;

import javafx.geometry.HPos;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * The window "Über Skat": icon, name, version, one sentence about the game, and the Java, JavaFX and
 * operating system it runs on. It looks like the other windows in front of the table.
 */
final class AboutView {

    private static final double WIDTH = 560;
    /** Shown edge length of the application icon. */
    private static final double ICON = 96;
    /** The icon file that is scaled down to {@link #ICON}, so it stays sharp. */
    private static final int ICON_FILE = 128;

    private final GameController controller;
    private final Texts texts;

    AboutView(final GameController controller, final Texts texts) {
        this.controller = controller;
        this.texts = texts;
    }

    /** The window with the facts of the running program. */
    Node node() {
        return node(AboutInfo.current());
    }

    /** The window with the given facts. */
    Node node(final AboutInfo info) {
        final var icon = new ImageView(new Image(
                AppIcons.class.getResource(AppIcons.resourceName(ICON_FILE)).toExternalForm(),
                ICON, ICON, true, true));
        final var name = Controls.label(this.texts.get("about.name"), "about-name");
        final var version = Controls.label(this.texts.get("about.version", orUnknown(info.version())),
                "panel-note");
        version.getStyleClass().add("about-version");
        final var heading = new VBox(2, name, version);
        heading.setAlignment(Pos.CENTER_LEFT);
        final var top = new HBox(20, icon, heading);
        top.setAlignment(Pos.CENTER_LEFT);

        final var text = Controls.label(this.texts.get("about.text"), "panel-text");

        final var facts = new GridPane();
        facts.getStyleClass().add("about-facts");
        facts.setHgap(18);
        facts.setVgap(6);
        final var keys = new ColumnConstraints();
        keys.setHalignment(HPos.LEFT);
        facts.getColumnConstraints().add(keys);
        addFact(facts, 0, "about.java", info.java());
        addFact(facts, 1, "about.javafx", info.javaFx());
        addFact(facts, 2, "about.os", info.operatingSystem());

        final var panel = Controls.panel(WIDTH, top, text, facts,
                Controls.closeButton(this.texts, this.controller::closeOverlay));
        panel.getStyleClass().add("about-panel");
        panel.setAlignment(Pos.TOP_LEFT);
        return panel;
    }

    private void addFact(final GridPane facts, final int row, final String key, final String value) {
        final var name = Controls.label(this.texts.get(key), "panel-text");
        name.getStyleClass().add("about-key");
        name.setWrapText(false);
        facts.add(name, 0, row);
        facts.add(Controls.label(orUnknown(value), "panel-text"), 1, row);
    }

    private String orUnknown(final String value) {
        return value.isEmpty() ? this.texts.get("about.unknown") : value;
    }
}
