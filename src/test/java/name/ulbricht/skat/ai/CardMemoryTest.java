package name.ulbricht.skat.ai;

import static name.ulbricht.skat.TestCards.card;
import static name.ulbricht.skat.TestCards.cards;
import static name.ulbricht.skat.TestCards.deal;
import static name.ulbricht.skat.TestCards.leavesDeal;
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
        final var game = new Game(leavesDeal());
        game.passBid();
        game.passBid();
        game.acceptBid();
        game.takeSkat();
        game.discard(card("bK"), card("b7"));
        game.declare(Declaration.of(GameType.LEAVES));
        // The second trick is led by Middlehand (winner of the first), then Rearhand, then Forehand.
        for (final var trick : new String[] {"a7 aK a8", "hA h7 l8"}) {
            for (final var played : cards(trick)) {
                game.play(played);
            }
            game.collectTrick();
        }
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
        final var game = new Game(leavesDeal());
        game.passBid();
        game.passBid();
        game.acceptBid();
        game.takeSkat();
        game.discard(card("bK"), card("b7"));
        game.declare(Declaration.of(GameType.LEAVES));
        for (final var played : cards("lU aU bU")) {
            game.play(played);
        }
        game.collectTrick();
        for (final var played : cards("aK a8 a7")) {
            game.play(played);
        }
        game.collectTrick();
        assertTrue(CardMemory.of(new PlayerView(game, Seat.FOREHAND)).opponentMayHoldTrump(Seat.FOREHAND));
        for (final var played : cards("hA h7 hU")) {
            game.play(played);
        }
        game.collectTrick();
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
        final var game = new Game(deal("aU lU hU bU aA lA l10 lK hA h10", "b7 b8"));
        game.passBid();
        game.passBid();
        game.acceptBid();
        game.playHand();
        game.declare(new Declaration(GameType.GRAND, true, true, true, true));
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
