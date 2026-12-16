package name.ulbricht.skat.ai;

import static name.ulbricht.skat.TestCards.cards;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;

class HandEvaluatorTest {

    /** Six trumps including the trump ace and ten, but no side ace: a game of leaves worth 22. */
    @Test
    void sixTrumpsWithAceAndTenAreEnoughForASuitGame() {
        final var hand = cards("lU bU aK aO lA l10 lO l9 hO b7");
        assertEquals(6.5, HandEvaluator.strength(hand, GameType.LEAVES), 1e-9);
        assertEquals(GameType.LEAVES, HandEvaluator.preferredGame(hand));
        // Without the Unter of acorns: without 1, game 2 x 11.
        assertEquals(22, HandEvaluator.maxBid(hand));
    }

    @Test
    void sixPlainTrumpsAreNotEnough() {
        final var hand = cards("lU bU aK aO lK l8 lO l9 hO b7");
        assertEquals(6.0, HandEvaluator.strength(hand, GameType.LEAVES), 1e-9);
        assertEquals(0, HandEvaluator.maxBid(hand));
    }

    @Test
    void safeNullNeedsALowerCardForEveryCard() {
        assertTrue(HandEvaluator.isSafeNull(cards("a7 a9 aU l7 l8 h7 b7 b9 bU bK")));
        assertFalse(HandEvaluator.isSafeNull(cards("a8 a9 aU l7 l8 h7 b7 b9 bU bK")));
        assertEquals(new Declaration(GameType.NULL, true, false, false, true),
                HandEvaluator.handGame(cards("a7 a9 aU l7 l8 h7 b7 b9 bU bK")));
        assertNull(HandEvaluator.handGame(cards("a8 a9 aU l7 l8 h7 b7 b9 bU bK")));
    }

    @Test
    void nullNeedsALowCardInEverySuitAndNoAceOrKing() {
        assertTrue(HandEvaluator.isNullCandidate(cards("a7 aO l8 l10 h7 h9 hU b8 bU b10")));
        assertFalse(HandEvaluator.isNullCandidate(cards("a7 aK l8 l10 h7 h9 hU b8 bU b10")));
        assertFalse(HandEvaluator.isNullCandidate(cards("a9 aO l8 l10 h7 h9 hU b8 bU b10")));
    }

    @Test
    void grandNeedsTwoUnterAndAces() {
        assertEquals(GameType.GRAND, HandEvaluator.preferredGame(cards("aU lU aA lA l10 h9 h8 hO b9 b8")));
        assertEquals(72, HandEvaluator.maxBid(cards("aU lU aA lA l10 h9 h8 hO b9 b8")));
        assertEquals(GameType.BELLS, HandEvaluator.preferredGame(cards("aU aA a10 lA l10 hA h10 b9 b8 b7")));
    }

    @Test
    void grandHandNeedsThreeUnterAndSideTricks() {
        assertEquals(Declaration.hand(GameType.GRAND),
                HandEvaluator.handGame(cards("aU lU hU aA a10 lA l10 hA b9 b8")));
        assertNull(HandEvaluator.handGame(cards("aU lU hU aA a10 lA h8 h9 b9 b8")));
    }

    @Test
    void suitHandGameCountsMoreThanTheGameWithTheSkat() {
        final var hand = cards("lU hU lA l10 lK lO l9 l8 aA bK");
        assertEquals(Declaration.hand(GameType.LEAVES), HandEvaluator.handGame(hand));
        assertEquals(22, HandEvaluator.maxBid(hand));
        assertEquals(33, HandEvaluator.maxBidWithHand(hand));
    }
}
