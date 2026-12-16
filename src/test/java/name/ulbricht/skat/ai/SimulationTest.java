package name.ulbricht.skat.ai;

import static name.ulbricht.skat.TestCards.deal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import name.ulbricht.skat.engine.Game;
import name.ulbricht.skat.engine.Phase;
import name.ulbricht.skat.engine.Session;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Deal;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.PlayerId;
import name.ulbricht.skat.model.Seat;
import name.ulbricht.skat.rules.GameResult;

/**
 * Lets three computer players play many complete games to catch rule or flow errors.
 */
class SimulationTest {

    private static final int GAMES = 2000;

    @Test
    void computerPlayersFinishEveryGameConsistently() {
        final var session = new Session(7, PlayerId.HUMAN);
        final ComputerPlayer player = new SimplePlayer();
        var played = 0;
        for (var i = 0; i < GAMES; i++) {
            final var game = session.startGame();
            var actions = 0;
            while (game.phase() != Phase.FINISHED && game.phase() != Phase.PASSED_IN) {
                if (game.phase() == Phase.TRICK_COMPLETE) {
                    game.collectTrick();
                } else {
                    ComputerMove.perform(game, player);
                }
                assertTrue(++actions < 200, "Game does not end");
            }
            if (game.phase() == Phase.FINISHED) {
                played++;
                assertNotNull(game.result());
                if (game.declaration().type() != GameType.NULL || game.tricks().size() == 10) {
                    assertEquals(120, totalPoints(game));
                }
            }
        }
        assertTrue(played > GAMES / 2, "Too few games were played: " + played);
    }

    @Test
    void everyStrengthPlaysLegalGames() {
        for (final var strength : Strength.values()) {
            final var session = new Session(11, PlayerId.HUMAN);
            final var player = strength.create(3);
            final var games = strength == Strength.STRONG ? 6 : 200;
            for (var i = 0; i < games; i++) {
                final var game = session.startGame();
                var actions = 0;
                while (game.phase() != Phase.FINISHED && game.phase() != Phase.PASSED_IN) {
                    if (game.phase() == Phase.TRICK_COMPLETE) {
                        game.collectTrick();
                    } else {
                        ComputerMove.perform(game, player);
                    }
                    assertTrue(++actions < 200, "Game does not end");
                }
            }
        }
    }

    /** The strong player also masters the rare games, which random deals hardly ever bring. */
    @Test
    void theStrongPlayerFinishesNullHandAndOuvertGames() {
        final var nullHand = deal("a7 a9 aU l7 l8 h7 b7 b9 bU bK", "bO bA");
        final var leavesHand = deal("aU lU lA l10 lK lO l9 l8 l7 hA", "h8 h7");
        playToTheEnd(nullHand, Declaration.hand(GameType.NULL));
        playToTheEnd(nullHand, new Declaration(GameType.NULL, true, false, false, true));
        // These cards take every trick, however the others play.
        assertTrue(playToTheEnd(leavesHand, new Declaration(GameType.LEAVES, true, true, false, false)).isWon());
        assertTrue(playToTheEnd(leavesHand, new Declaration(GameType.LEAVES, true, true, true, true)).isWon());
    }

    private static GameResult playToTheEnd(final Deal deal, final Declaration declaration) {
        final var game = new Game(deal);
        game.passBid();
        game.passBid();
        game.acceptBid();
        game.playHand();
        game.declare(declaration);
        final var player = new StrongPlayer(1);
        for (var actions = 0; game.phase() != Phase.FINISHED; actions++) {
            assertTrue(actions < 50, "Game does not end");
            if (game.phase() == Phase.TRICK_COMPLETE) {
                game.collectTrick();
            } else {
                ComputerMove.perform(game, player);
            }
        }
        return game.result();
    }

    private static int totalPoints(final Game game) {
        var sum = Card.totalPoints(game.skat());
        for (final var seat : Seat.values()) {
            sum += game.trickPoints(seat);
        }
        return sum;
    }
}
