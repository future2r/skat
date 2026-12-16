package name.ulbricht.skat.ui;

import java.util.ArrayList;
import java.util.List;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import name.ulbricht.skat.ai.Advice;
import name.ulbricht.skat.ai.HandEvaluator;
import name.ulbricht.skat.engine.Game;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.Suit;

/**
 * The panel in which the declarer announces the game, with the further announcements
 * ("Weitere Ansagen").
 */
final class DeclarationPanel {

    private final GameController controller;
    private final Texts texts;
    private final Settings settings;
    private final Announcements announcements = new Announcements();
    private boolean showAnnouncements;

    DeclarationPanel(final GameController controller, final Texts texts, final Settings settings) {
        this.controller = controller;
        this.texts = texts;
        this.settings = settings;
    }

    /** Forgets the chosen announcements and hides them again, for a new game. */
    void reset() {
        this.announcements.reset();
        this.showAnnouncements = false;
    }

    void showAnnouncements() {
        this.showAnnouncements = true;
    }

    /** Sets the announcements to the suggested game, so the button marked by the tip plays exactly it. */
    void choose(final Declaration declaration) {
        this.announcements.reset();
        if (declaration.isOuvert()) {
            this.announcements.toggleOuvert();
            this.showAnnouncements = true;
        }
    }

    /** The buttons for all games with their values, and the further announcements. */
    Node node(final Game game, final Advice tip) {
        final var cards = new ArrayList<Card>(game.hand(this.controller.humanSeat()));
        cards.addAll(game.isHand() ? List.of() : game.skat());
        final var title = Controls.label(this.texts.get("declare.title"), "panel-heading");
        final var bid = Controls.label(this.texts.get("top.bid", game.bid()), "panel-note");
        bid.setWrapText(false);
        final var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        final var header = new HBox(12, title, spacer, bid);
        header.setAlignment(Pos.BASELINE_LEFT);

        final var grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setAlignment(Pos.CENTER);
        final var types = GameType.values();
        for (var i = 0; i < types.length; i++) {
            grid.add(gameButton(game, cards, types[i], tip), i % 3, i / 3);
        }
        return Controls.panel(560, header, grid, announcementsBox(game));
    }

    /** The "Weitere Ansagen" part: a single button at first, the three announcements after a click. */
    private Node announcementsBox(final Game game) {
        if (!this.showAnnouncements) {
            final var more = Controls.button(this.texts.get("declare.more"),
                    event -> this.controller.onMoreAnnouncements());
            final var row = new HBox(more);
            row.setAlignment(Pos.CENTER_LEFT);
            return row;
        }
        final var hand = game.isHand();
        final var chosen = this.announcements;
        final var toggles = new HBox(10, Controls.label(this.texts.get("declare.moreTitle"), "panel-text"),
                toggle(this.texts.get("declare.schneider"), chosen.isSchneider(), hand, chosen::toggleSchneider),
                toggle(this.texts.get("declare.schwarz"), chosen.isSchwarz(), hand, chosen::toggleSchwarz),
                toggle(this.texts.get("declare.ouvert"), chosen.isOuvert(), true, chosen::toggleOuvert));
        toggles.setAlignment(Pos.CENTER);
        final String note;
        if (!hand) {
            note = this.texts.get("declare.onlyHand");
        } else if (this.announcements.isOuvert()) {
            note = this.texts.get("declare.ouvertNote");
        } else {
            note = this.texts.get("declare.handNote");
        }
        final var box = new VBox(6, toggles, Controls.label(note, "panel-note"));
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private Button toggle(final String text, final boolean on, final boolean enabled, final Runnable change) {
        final var toggle = Controls.button(text, event -> {
            change.run();
            this.controller.refresh();
        }, "toggle");
        if (on) {
            toggle.getStyleClass().add("on");
        }
        toggle.setDisable(!enabled);
        return toggle;
    }

    private Button gameButton(final Game game, final List<Card> cards, final GameType type, final Advice tip) {
        final var declaration = this.announcements.declaration(type, game.isHand());
        final var name = Controls.label(type.isSuitGame() ? this.texts.suit(type.trumpSuit()) : this.texts.game(type),
                "game-name");
        name.setWrapText(false);
        name.setGraphic(gameSymbol(type));
        name.setContentDisplay(ContentDisplay.LEFT);
        name.setGraphicTextGap(8);
        final Label valueLabel;
        var reaches = false;
        if (declaration == null) {
            valueLabel = Controls.label(this.texts.get("declare.notPossible"), "game-value");
        } else {
            final var value = HandEvaluator.value(cards, declaration);
            reaches = value >= game.bid();
            valueLabel = Controls.label(reaches
                    ? this.texts.get("declare.value", value)
                    : this.texts.get("declare.tooLow", value), "game-value");
        }
        final var content = new VBox(4, name, valueLabel);
        content.setAlignment(Pos.CENTER);
        final var button = new Button();
        button.setGraphic(content);
        button.getStyleClass().add("game-button");
        if (!reaches) {
            button.getStyleClass().add("weak");
        }
        button.setDisable(declaration == null || !game.canDeclare(declaration));
        button.setOnAction(event -> this.controller.onDeclare(declaration));
        Controls.markTip(button, tip != null && declaration != null && declaration.equals(tip.declaration()));
        return button;
    }

    private Node gameSymbol(final GameType type) {
        if (type.isSuitGame()) {
            return SuitSymbol.create(type.trumpSuit(), 0, 0, 28, this.settings.deck().isFrench());
        }
        if (type == GameType.GRAND) {
            final var four = new GridPane();
            four.setHgap(1);
            four.setVgap(1);
            final var suits = Suit.values();
            for (var i = 0; i < suits.length; i++) {
                four.add(SuitSymbol.create(suits[i], 0, 0, 14, this.settings.deck().isFrench()), i % 2, i / 2);
            }
            return four;
        }
        return Controls.label("0", "null-symbol");
    }
}
