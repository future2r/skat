package name.ulbricht.skat.ai;

import static name.ulbricht.skat.TestCards.card;
import static name.ulbricht.skat.TestCards.deal;
import static name.ulbricht.skat.TestGames.handGame;
import static name.ulbricht.skat.TestGames.leavesGame;
import static name.ulbricht.skat.TestGames.playTricks;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import name.ulbricht.skat.engine.Game;
import name.ulbricht.skat.engine.PlayerView;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.Seat;

class CardMemoryTest {

    /** Forehand plays leaves; acorns are led, then hearts, which forehand cannot follow. */
    private static Game playedTwoTricks() {
        final var game = leavesGame();
        // The second trick is led by Middlehand (winner of the first), then Rearhand, then Forehand.
        playTricks(game, "a7 aK a8", "hA h7 l8");
        return game;
    }

    @Test
    void remembersVoidsAndHighCards() {
        final var memory = CardMemory.of(new PlayerView(playedTwoTricks(), Seat.MIDDLEHAND));
        assertTrue(memory.isVoid(Seat.FOREHAND, card("hK")));
        assertFalse(memory.isVoid(Seat.REARHAND, card("hK")));
        assertFalse(memory.isVoid(Seat.FOREHAND, card("lA")));
        // The ace of hearts is gone, so the own ten is the highest heart; the ace of acorns is still out.
        assertTrue(memory.isHighest(card("h10")));
        assertFalse(memory.isHighest(card("a10")));
        // Eleven trumps: Middlehand holds two, one was played.
        assertEquals(8, memory.outstandingTrumps());
    }

    /** Forehand leads trump twice; rearhand has one trump, then none. */
    @Test
    void opponentsMayHoldTrumpOnlyWhileOneIsOutstanding() {
        final var game = leavesGame();
        playTricks(game, "lU aU bU", "aK a8 a7");
        assertTrue(CardMemory.of(new PlayerView(game, Seat.FOREHAND)).opponentMayHoldTrump(Seat.FOREHAND));
        playTricks(game, "hA h7 hU");
        game.play(card("lA"));
        game.play(card("l7"));
        game.play(card("b10"));
        final var memory = CardMemory.of(new PlayerView(game, Seat.FOREHAND));
        assertTrue(memory.isTrumpVoid(Seat.REARHAND));
        assertFalse(memory.isTrumpVoid(Seat.MIDDLEHAND));
        // All eleven trumps are in the own hand or played, so nobody is left to draw them from.
        assertEquals(0, memory.outstandingTrumps());
        assertFalse(memory.opponentMayHoldTrump(Seat.FOREHAND));
    }

    /** The declarer's open cards can still be played, and show which suits the declarer lacks. */
    @Test
    void openCardsStillCount() {
        final var game = handGame(Seat.FOREHAND, deal("aU lU hU bU aA lA l10 lK hA h10", "b7 b8"),
                Declaration.hand(GameType.GRAND).withOuvert());
        final var memory = CardMemory.of(new PlayerView(game, Seat.MIDDLEHAND));
        assertFalse(memory.isHighest(card("a10")));
        assertTrue(memory.isHighest(card("bA")));
        assertEquals(4, memory.outstandingTrumps());
        assertTrue(memory.isVoid(Seat.FOREHAND, card("bA")));
        assertFalse(memory.isVoid(Seat.FOREHAND, card("a10")));
        assertFalse(memory.isTrumpVoid(Seat.FOREHAND));
        assertFalse(memory.unseen().contains(card("aA")));
    }
}
