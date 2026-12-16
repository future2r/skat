package name.ulbricht.skat.engine;

import static name.ulbricht.skat.TestCards.card;
import static name.ulbricht.skat.TestCards.cards;
import static name.ulbricht.skat.TestCards.nullDeal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.Seat;

/**
 * Checks that a player only sees what may be known at the table.
 */
class PlayerViewTest {

    /** Forehand has won the bidding and decides about the skat. */
    private static Game skatDecision() {
        final var game = new Game(nullDeal());
        game.passBid();
        game.passBid();
        game.acceptBid();
        return game;
    }

    private static PlayerView view(final Game game, final Seat seat) {
        return new PlayerView(game, seat);
    }

    @Test
    void theDeclarerKnowsTheSkatOnlyAfterTakingItUp() {
        final var game = skatDecision();
        assertEquals(List.of(), view(game, Seat.FOREHAND).knownSkat());
        game.takeSkat();
        game.discard(card("bK"), card("bA"));
        assertEquals(cards("bK bA"), view(game, Seat.FOREHAND).knownSkat());
        assertEquals(List.of(), view(game, Seat.MIDDLEHAND).knownSkat());
    }

    @Test
    void theSkatStaysUnknownInAHandGame() {
        final var game = skatDecision();
        game.playHand();
        game.declare(Declaration.hand(GameType.GRAND));
        assertEquals(List.of(), view(game, Seat.FOREHAND).knownSkat());
    }

    @Test
    void openCardsAreSeenByTheOpponentsOncePlayHasStarted() {
        final var game = skatDecision();
        game.playHand();
        assertEquals(List.of(), view(game, Seat.REARHAND).openHand());
        game.declare(new Declaration(GameType.NULL, true, false, false, true));
        assertEquals(game.hand(Seat.FOREHAND), view(game, Seat.REARHAND).openHand());
        assertEquals(List.of(), view(game, Seat.FOREHAND).openHand());
    }

    @Test
    void onlyThePlayerOnTurnHasPlayableCards() {
        final var game = skatDecision();
        game.playHand();
        game.declare(Declaration.hand(GameType.GRAND));
        assertEquals(game.hand(Seat.FOREHAND), view(game, Seat.FOREHAND).playableCards());
        assertThrows(IllegalStateException.class, () -> view(game, Seat.MIDDLEHAND).playableCards());
    }
}
