package name.ulbricht.skat;

import static name.ulbricht.skat.TestCards.card;
import static name.ulbricht.skat.TestCards.cards;
import static name.ulbricht.skat.TestCards.leavesDeal;
import static org.junit.jupiter.api.Assertions.assertEquals;

import name.ulbricht.skat.engine.Game;
import name.ulbricht.skat.model.Deal;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.Seat;

/**
 * Brings games into the state a test starts from.
 */
public final class TestGames {

    private TestGames() {
    }

    /** A game in which {@code declarer} has won the bidding with 18 and decides about the skat. */
    public static Game biddingWonBy(final Seat declarer, final Deal deal) {
        final var game = new Game(deal);
        switch (declarer) {
            case FOREHAND:
                game.passBid();
                game.passBid();
                game.acceptBid();
                break;
            case MIDDLEHAND:
                game.acceptBid();
                game.passBid();
                game.passBid();
                break;
            default:
                game.passBid();
                game.acceptBid();
                game.passBid();
                break;
        }
        assertEquals(declarer, game.declarer());
        return game;
    }

    /** A hand game of {@code declarer}, up to the first card. */
    public static Game handGame(final Seat declarer, final Deal deal, final Declaration declaration) {
        final var game = biddingWonBy(declarer, deal);
        game.playHand();
        game.declare(declaration);
        return game;
    }

    /** Forehand plays leaves with the {@link TestCards#leavesDeal()}, the king and seven of bells put away. */
    public static Game leavesGame() {
        final var game = biddingWonBy(Seat.FOREHAND, leavesDeal());
        game.takeSkat();
        game.discard(card("bK"), card("b7"));
        game.declare(Declaration.of(GameType.LEAVES));
        return game;
    }

    /** Plays and collects complete tricks, each given as three cards in playing order. */
    public static void playTricks(final Game game, final String... tricks) {
        for (final var trick : tricks) {
            for (final var played : cards(trick)) {
                game.play(played);
            }
            game.collectTrick();
        }
    }
}
