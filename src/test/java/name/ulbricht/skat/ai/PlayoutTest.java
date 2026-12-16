package name.ulbricht.skat.ai;

import static name.ulbricht.skat.TestCards.card;
import static name.ulbricht.skat.TestCards.cards;
import static name.ulbricht.skat.TestCards.deal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.List;

import org.junit.jupiter.api.Test;

import name.ulbricht.skat.engine.Game;
import name.ulbricht.skat.engine.PlayerView;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.Seat;

/**
 * Checks how the strong player rates the end of a game, and that it finds an obvious card.
 */
class PlayoutTest {

    private static final Declaration SCHWARZ = new Declaration(GameType.LEAVES, true, true, true, false);

    /** Forehand declares a hand game, leads {@code first}, and the real distribution is played out. */
    private static double handGame(final String hand, final String skat, final Declaration declaration,
            final String first) {
        final var game = new Game(deal(hand, skat));
        game.passBid();
        game.passBid();
        game.acceptBid();
        game.playHand();
        game.declare(declaration);
        final var hands = new EnumMap<Seat, List<Card>>(Seat.class);
        for (final var seat : Seat.values()) {
            hands.put(seat, game.hand(seat));
        }
        final var world = new Sampler.World(hands, game.skat());
        return new Playout(new PlayerView(game, Seat.FOREHAND), world).run(card(first));
    }

    @Test
    void aNullCountsOnlyWhetherItIsWon() {
        final var nullHand = Declaration.hand(GameType.NULL);
        assertEquals(1, handGame("a7 a8 a9 l7 l8 l9 h7 h8 b7 b8", "bO bA", nullHand, "a7"), 1e-9);
        assertEquals(0, handGame("aA a8 a9 l7 l8 l9 h7 h8 b7 b8", "bO bA", nullHand, "aA"), 1e-9);
    }

    @Test
    void announcedSchwarzIsWonWithAllTricksOnly() {
        // All 120 points: 1 for the win, 120/240 and the bonus for Schneider.
        assertEquals(1.75, handGame("aU lU lA l10 lK lO l9 l8 l7 hA", "h8 h7", SCHWARZ, "aU"), 1e-9);
        // Without the Unter of acorns one trick is lost, and with it the game.
        assertTrue(handGame("lU hU lA l10 lK lO l9 l8 l7 hA", "h8 h7", SCHWARZ, "lU") < 1);
    }

    @Test
    void theStrongPlayerAvoidsATrickThatLosesANull() {
        final var game = new Game(deal("a10 aK lA lK hA hK bA bK b10 h10", "bO hO"));
        game.acceptBid();
        game.passBid();
        game.passBid();
        game.playHand();
        game.declare(Declaration.hand(GameType.NULL));
        game.play(card("a10"));
        final var view = new PlayerView(game, Seat.MIDDLEHAND);
        assertTrue(view.playableCards().contains(card("aA")));
        for (long seed = 0; seed < 5; seed++) {
            final var chosen = new StrongPlayer(seed).play(view);
            assertTrue(cards("a9 a8 a7").contains(chosen), "Played " + chosen);
        }
    }
}
