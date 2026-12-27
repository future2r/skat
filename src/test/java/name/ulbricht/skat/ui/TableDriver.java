package name.ulbricht.skat.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

import name.ulbricht.skat.ai.HandEvaluator;
import name.ulbricht.skat.engine.Game;
import name.ulbricht.skat.engine.Phase;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.sound.Sound;

/**
 * Plays at the table like the player does, without a window, animations or sound, and reads what
 * the table shows. Everything here runs on the JavaFX thread, see {@link FxToolkit}.
 */
final class TableDriver {

    /** A deal in which the human wins the bidding. */
    static final long SEED = 3;
    /** Plays no sound. */
    static final Consumer<Sound> SILENT = sound -> { };

    private TableDriver() {
    }

    // ----------------------------------------------------------------------------------------
    // Playing

    /** In-memory settings; the deck can be chosen with -Ddeck=CLEAR, ALTENBURG or FRENCH. */
    static Settings settings() {
        final var settings = new Settings(new InMemoryPreferences(null, ""));
        final var deck = System.getProperty("deck");
        if (deck != null) {
            settings.setDeck(CardDeck.valueOf(deck));
        }
        return settings;
    }

    /** Creates a table without animations; the cards are not dealt yet. */
    static GameController table(final long seed, final Settings settings, final Consumer<Sound> sounds) {
        final var controller = new GameController(seed, settings, sounds);
        controller.setAnimated(false);
        return controller;
    }

    /** Deals the cards and lets the computer players act until it is the human's turn. */
    static GameController start(final long seed) {
        final var controller = deal(seed, settings());
        runComputers(controller);
        return controller;
    }

    /** Deals the cards; a computer player may be the first to act. */
    static GameController deal(final long seed, final Settings settings) {
        final var controller = table(seed, settings, SILENT);
        controller.start();
        return controller;
    }

    /** Lets the computer players move until it is the human's turn. */
    static void runComputers(final GameController controller) {
        while (controller.isComputerTurn()) {
            controller.computerStep();
        }
    }

    /** The human says and holds everything until the bidding is over. */
    static void acceptEveryBid(final GameController controller) {
        answerEveryBid(controller, true);
    }

    /** The human passes; the computer players go on until the human has to act or the game is passed in. */
    static void passBidding(final GameController controller) {
        answerEveryBid(controller, false);
    }

    private static void answerEveryBid(final GameController controller, final boolean accept) {
        while (controller.game().phase() == Phase.BIDDING) {
            controller.onBid(accept);
            runComputers(controller);
        }
    }

    /** The human has won the bidding and decides about the skat. */
    static GameController humanWonBidding() {
        final var controller = start(SEED);
        acceptEveryBid(controller);
        assertEquals(controller.humanSeat(), controller.game().declarer());
        return controller;
    }

    /** The human declares a suit game or Grand and it is the human's turn to play the first card. */
    static GameController humanPlays() {
        final var controller = humanWonBidding();
        controller.onTakeSkat();
        controller.onTip();
        controller.onDiscard();
        controller.onDeclare(declaration(controller.game()));
        runComputers(controller);
        assertEquals(controller.humanSeat(), controller.game().actingSeat());
        return controller;
    }

    /** Chooses the first game whose value reaches the bid, or else the best suit game. */
    static Declaration declaration(final Game game) {
        final var cards = new ArrayList<Card>(game.hand(game.declarer()));
        cards.addAll(game.skat());
        for (final var type : GameType.values()) {
            final var candidate = Declaration.of(type);
            if (type != GameType.NULL && HandEvaluator.value(cards, candidate) >= game.bid()) {
                return candidate;
            }
        }
        return Declaration.of(HandEvaluator.bestSuitGame(game.hand(game.declarer())));
    }

    /** One step while cards are played; the human always plays the first allowed card. */
    static void playStep(final GameController controller) {
        if (controller.game().phase() == Phase.TRICK_COMPLETE) {
            controller.onCollect();
        } else if (controller.isComputerTurn()) {
            controller.computerStep();
        } else {
            controller.onCard(controller.game().playableCards().get(0));
        }
    }

    /** Plays until the current trick is complete, but not collected yet. */
    static void completeTrick(final GameController controller) {
        while (controller.game().phase() != Phase.TRICK_COMPLETE) {
            playStep(controller);
        }
    }

    /** Plays the running game to its end. */
    static void finish(final GameController controller) {
        while (controller.game().phase() != Phase.FINISHED) {
            playStep(controller);
        }
    }

    // ----------------------------------------------------------------------------------------
    // Looking at the table

    static List<Card> humanHand(final GameController controller) {
        return new ArrayList<>(controller.game().hand(controller.humanSeat()));
    }

    /** The button with this text, or {@code null} if it is not shown. */
    static Button button(final GameController controller, final String text) {
        for (final var node : controller.node().lookupAll(".button")) {
            if (text.equals(((Button) node).getText())) {
                return (Button) node;
            }
        }
        return null;
    }

    /** The text of the label with this style class. */
    static String label(final GameController controller, final String styleClass) {
        return ((Label) controller.node().lookup("." + styleClass)).getText();
    }

    /** The texts of all labels in {@code parent}. */
    static Set<String> labels(final Parent parent) {
        final var shown = new HashSet<String>();
        for (final var node : parent.lookupAll(".label")) {
            shown.add(((Label) node).getText());
        }
        return shown;
    }

    /** Applies the styles and arranges the nodes, which otherwise only happens in a window. */
    static void layout(final Parent root) {
        root.applyCss();
        root.layout();
    }
}
