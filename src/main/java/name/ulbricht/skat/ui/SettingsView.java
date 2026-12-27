package name.ulbricht.skat.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import name.ulbricht.skat.ai.Strength;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Rank;
import name.ulbricht.skat.model.Suit;

/**
 * The settings window ("Einstellungen").
 */
final class SettingsView {

    /** Card width of the samples. */
    private static final double SAMPLE_CARD = 48;

    private final GameController controller;
    private final Texts texts;
    private final Settings settings;

    SettingsView(final GameController controller, final Texts texts, final Settings settings) {
        this.controller = controller;
        this.texts = texts;
        this.settings = settings;
    }

    /** The settings window: strength of the computer players, card deck and sound; changes count at once. */
    Node node() {
        final var panel = Controls.panel(640, Controls.label(this.texts.get("settings.title"), "panel-title"),
                Controls.label(this.texts.get("settings.strength"), "panel-heading"), strengthChoice(),
                Controls.label(this.texts.get("settings.deck"), "panel-heading"), deckChoice(), soundRow(),
                Controls.closeButton(this.texts, this.controller::closeOverlay));
        panel.setAlignment(Pos.TOP_LEFT);
        return panel;
    }

    /** One button per strength with a short description. */
    private Node strengthChoice() {
        final var strengths = new VBox(8);
        for (final var strength : Strength.values()) {
            // Wrapping labels inside a button are measured too tall, so these short texts stay on one line.
            final var name = Controls.label(this.texts.get("strength." + strength.name()), "panel-heading");
            final var note = Controls.label(this.texts.get("strength.text." + strength.name()), "panel-note");
            name.setWrapText(false);
            note.setWrapText(false);
            final var choice = choiceButton(new VBox(2, name, note), strength == this.settings.strength());
            choice.setOnAction(event -> this.controller.onStrength(strength));
            strengths.getChildren().add(choice);
        }
        return strengths;
    }

    /** One button per card deck with an Ober and an ace as samples; the chosen deck is framed green. */
    private Node deckChoice() {
        final var decks = new HBox(10);
        for (final var deck : CardDeck.values()) {
            final var samples = new HBox(4,
                    new CardView(Card.of(Suit.LEAVES, Rank.OBER), SAMPLE_CARD, this.texts, deck),
                    new CardView(Card.of(Suit.HEARTS, Rank.ACE), SAMPLE_CARD, this.texts, deck));
            samples.setAlignment(Pos.CENTER);
            final var name = Controls.label(this.texts.get("deck." + deck.name()), "panel-text");
            name.setWrapText(false);
            final var content = new VBox(6, samples, name);
            content.setAlignment(Pos.CENTER);
            final var choice = choiceButton(content, deck == this.settings.deck());
            HBox.setHgrow(choice, Priority.ALWAYS);
            choice.setOnAction(event -> this.controller.onDeck(deck));
            decks.getChildren().add(choice);
        }
        return decks;
    }

    /** A button that fills the available width; the chosen one is framed. */
    private static Button choiceButton(final Node content, final boolean chosen) {
        final var choice = new Button();
        choice.setGraphic(content);
        choice.getStyleClass().add("strength-choice");
        if (chosen) {
            choice.getStyleClass().add("on");
        }
        choice.setMaxWidth(Double.MAX_VALUE);
        return choice;
    }

    private Node soundRow() {
        final var soundOn = this.settings.isSoundOn();
        final var sound = Controls.button(this.texts.get(soundOn ? "sound.on" : "sound.off"), event -> {
            this.controller.onToggleSound();
            this.controller.onSettings();
        }, "toggle");
        if (soundOn) {
            sound.getStyleClass().add("on");
        }
        final var row = new HBox(14, Controls.label(this.texts.get("settings.sound"), "panel-heading"), sound);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }
}
