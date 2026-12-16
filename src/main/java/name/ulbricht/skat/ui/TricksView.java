package name.ulbricht.skat.ui;

import java.util.List;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import name.ulbricht.skat.engine.Session;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.PlayerId;

/**
 * The windows to look at played tricks again: the last one, or all of them after the game.
 */
final class TricksView {

    private static final int ALL_TRICKS_COLUMNS = 3;
    /** Card width in the window with all tricks. */
    private static final double SMALL_CARD = 46;

    private final GameController controller;
    private final Texts texts;
    private final Describe describe;
    private final Session session;
    private final Settings settings;

    TricksView(final GameController controller, final Texts texts, final Describe describe,
            final Session session, final Settings settings) {
        this.controller = controller;
        this.texts = texts;
        this.describe = describe;
        this.session = session;
        this.settings = settings;
    }

    /** All tricks of the game in playing order, three per row, and the skat at the end. */
    Node allTricks() {
        final var game = this.controller.game();
        final var grid = new GridPane();
        grid.setHgap(30);
        grid.setVgap(10);
        grid.setAlignment(Pos.CENTER);
        final var tricks = game.tricks();
        for (var i = 0; i < tricks.size(); i++) {
            final var trick = tricks.get(i);
            final var winner = this.session.playerAt(trick.winner());
            final var text = winner == PlayerId.HUMAN ? this.texts.get("allTricks.you", i + 1)
                    : this.texts.get("allTricks.other", i + 1, this.texts.player(winner));
            grid.add(cardRow(text, trick.cards()), i % ALL_TRICKS_COLUMNS, i / ALL_TRICKS_COLUMNS);
        }
        final var skat = this.texts.get("allTricks.skat", Card.totalPoints(game.skat()));
        final var index = tricks.size();
        grid.add(cardRow(skat, game.skat()), index % ALL_TRICKS_COLUMNS, index / ALL_TRICKS_COLUMNS);
        return Controls.panel(820, Controls.label(this.texts.get("allTricks.title"), "panel-title"), grid,
                Controls.closeButton(this.texts, this.controller::closeOverlay));
    }

    private Node cardRow(final String text, final List<Card> cards) {
        final var row = new HBox(4);
        for (final var card : cards) {
            row.getChildren().add(new CardView(card, SMALL_CARD, this.texts, this.settings.deck()));
        }
        return new VBox(4, Controls.label(text, "panel-note"), row);
    }

    /** The last trick with who played which card. */
    Node lastTrick() {
        final var tricks = this.controller.game().tricks();
        final var trick = tricks.get(tricks.size() - 1);
        final var cards = new HBox(24);
        cards.setAlignment(Pos.CENTER);
        for (var i = 0; i < trick.cards().size(); i++) {
            final var who = Controls.label(this.texts.get("table.trickOrder", i + 1,
                    this.texts.player(this.session.playerAt(trick.playerOf(i)))),
                    "panel-note");
            final var column = new VBox(6, who, new CardView(trick.cards().get(i), TableScreen.TRICK_CARD,
                    this.texts, this.settings.deck()));
            column.setAlignment(Pos.CENTER);
            cards.getChildren().add(column);
        }
        final var winner = this.session.playerAt(trick.winner());
        final var sum = this.describe.trickSum(trick.cards());
        final var text = winner == PlayerId.HUMAN ? this.texts.get("lastTrick.you", sum)
                : this.texts.get("lastTrick.other", this.texts.player(winner), sum);
        return Controls.panel(620, Controls.label(this.texts.get("lastTrick.title"), "panel-title"), cards,
                Controls.label(text, "panel-text"),
                Controls.closeButton(this.texts, this.controller::closeOverlay));
    }
}
