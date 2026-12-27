package name.ulbricht.skat.ui;

import java.util.ArrayList;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import name.ulbricht.skat.engine.Session;

/**
 * The menu and its questions before a running game is given up.
 */
final class MenuView {

    private final GameController controller;
    private final Texts texts;
    private final Session session;

    MenuView(final GameController controller, final Texts texts, final Session session) {
        this.controller = controller;
        this.texts = texts;
        this.session = session;
    }

    /** The menu; leaving a running game asks for a confirmation first. */
    Node node() {
        final var items = new ArrayList<Node>();
        items.add(menuItem(this.texts.get("menu.newGame"), event -> onNewGame()));
        if (!this.controller.game().tricks().isEmpty()) {
            items.add(menuItem(this.texts.get("menu.lastTrick"), event -> this.controller.onLastTrick()));
        }
        items.add(menuItem(this.texts.get("menu.settings"), event -> this.controller.onSettings()));
        items.add(menuItem(this.texts.get("menu.rules"), event -> this.controller.onRules()));
        items.add(menuItem(this.texts.get("menu.about"), event -> this.controller.onAbout()));
        items.add(menuItem(this.texts.get("menu.quit"), event -> onQuit()));
        items.add(menuItem(this.texts.get("menu.back"), event -> this.controller.closeOverlay()));
        final var menu = new VBox(8);
        menu.getChildren().addAll(items);
        menu.getStyleClass().add("menu-panel");
        menu.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return menu;
    }

    private void onNewGame() {
        if (!this.session.isGameRunning()) {
            this.controller.onNextGame();
            return;
        }
        this.controller.showOverlay(confirmPanel(this.texts.get("confirm.newGame.title"),
                this.texts.get("confirm.newGame.text"),
                this.texts.get("confirm.newGame.yes"), this.controller::onNextGame), Pos.CENTER);
    }

    private void onQuit() {
        this.controller.showOverlay(confirmPanel(this.texts.get("confirm.quit.title"),
                this.session.isGameRunning() ? this.texts.get("confirm.quit.text") : "",
                this.texts.get("confirm.quit.yes"), Platform::exit), Pos.CENTER);
    }

    private static Button menuItem(final String text, final EventHandler<ActionEvent> action) {
        final var item = Controls.button(text, action, "menu-item");
        item.setMaxWidth(Double.MAX_VALUE);
        return item;
    }

    private Node confirmPanel(final String title, final String text, final String yes, final Runnable action) {
        final var answers = new HBox(18,
                Controls.button(yes, event -> action.run(), "go", "big"),
                Controls.button(this.texts.get("confirm.keepPlaying"), event -> this.controller.closeOverlay(), "big"));
        answers.setAlignment(Pos.CENTER);
        final var lines = new ArrayList<Node>();
        lines.add(Controls.label(title, "panel-title"));
        if (!text.isEmpty()) {
            lines.add(Controls.label(text, "panel-text"));
        }
        lines.add(answers);
        return Controls.panel(520, lines.toArray(Node[]::new));
    }
}
