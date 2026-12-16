package name.ulbricht.skat.rules;

import static name.ulbricht.skat.TestCards.cards;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;

class GameResultTest {

    /** Leaves game "with 1": has the Unter of acorns but not the Unter of leaves. */
    private static final List<Card> WITH_ONE = cards("aU hU lA l10 lK hA h9 h7 bO b8 aK b10");
    private static final Declaration LEAVES = Declaration.of(GameType.LEAVES);

    @Test
    void wonWithSixtyOne() {
        final var result = GameResult.evaluate(LEAVES, 22, WITH_ONE, 61, 5);
        assertTrue(result.isWon());
        assertEquals(22, result.value());
    }

    @Test
    void lostWithSixty() {
        final var result = GameResult.evaluate(LEAVES, 22, WITH_ONE, 60, 5);
        assertFalse(result.isWon());
        assertEquals(22, result.value());
    }

    @Test
    void schneiderRaisesTheValue() {
        final var result = GameResult.evaluate(LEAVES, 22, WITH_ONE, 92, 8);
        assertTrue(result.isWon());
        assertTrue(result.isSchneider());
        assertEquals(33, result.value());
    }

    @Test
    void declarerBeingSchneiderAlsoRaisesTheValue() {
        final var result = GameResult.evaluate(LEAVES, 22, WITH_ONE, 25, 2);
        assertFalse(result.isWon());
        assertEquals(33, result.value());
    }

    @Test
    void schwarzCountsSchneiderAndSchwarz() {
        final var result = GameResult.evaluate(LEAVES, 22, WITH_ONE, 120, 10);
        assertTrue(result.isSchwarz());
        assertEquals(44, result.value());
    }

    @Test
    void handGameOverbidBecauseSkatChangedTheMatadors() {
        // Bid 44 expecting "without 2, hand" (4 x 11); the skat brought the Unter of leaves: only "without 1".
        final var declarerCards = cards("lU lA l10 lK lO l9 hA h10 bA b10 hK bK");
        final var result = GameResult.evaluate(Declaration.hand(GameType.LEAVES), 44, declarerCards, 80, 7);
        assertTrue(result.isOverbid());
        assertFalse(result.isWon());
        assertEquals(44, result.value());
    }

    @Test
    void announcedSchneiderMissed() {
        final var declaration = new Declaration(GameType.LEAVES, true, true, false, false);
        final var result = GameResult.evaluate(declaration, 55, WITH_ONE, 85, 7);
        assertFalse(result.isWon());
        assertEquals(55, result.value());
    }

    @Test
    void nullWonWithoutTrick() {
        final var result = GameResult.evaluate(Declaration.of(GameType.NULL), 23, WITH_ONE, 0, 0);
        assertTrue(result.isWon());
        assertEquals(23, result.value());
    }

    @Test
    void nullLostWithOneTrick() {
        final var result = GameResult.evaluate(Declaration.of(GameType.NULL), 23, WITH_ONE, 4, 1);
        assertFalse(result.isWon());
        assertEquals(23, result.value());
    }

    @Test
    void nullBelowBidIsOverbid() {
        final var result = GameResult.evaluate(Declaration.of(GameType.NULL), 24, WITH_ONE, 0, 0);
        assertTrue(result.isOverbid());
        assertFalse(result.isWon());
    }

    @Test
    void announcedSchneiderReached() {
        final var declaration = new Declaration(GameType.LEAVES, true, true, false, false);
        final var result = GameResult.evaluate(declaration, 55, WITH_ONE, 90, 8);
        assertTrue(result.isWon());
        assertEquals(55, result.value());
    }

    @Test
    void announcedSchwarzNeedsAllTricks() {
        final var declaration = new Declaration(GameType.LEAVES, true, true, true, false);
        // With 1, game 2, hand 3, Schneider 4, announced 5, Schwarz 6, announced 7.
        final var won = GameResult.evaluate(declaration, 22, WITH_ONE, 120, 10);
        assertTrue(won.isWon());
        assertEquals(77, won.value());
        final var lost = GameResult.evaluate(declaration, 22, WITH_ONE, 120, 9);
        assertFalse(lost.isWon());
        assertEquals(77, lost.value());
    }

    @Test
    void ouvertNeedsAllTricks() {
        final var declaration = new Declaration(GameType.GRAND, true, true, true, true);
        // With 1, game 2, hand to announced Schwarz 7, ouvert 8.
        final var won = GameResult.evaluate(declaration, 18, cards("aU hU aA lA hA bA a10 l10 h10 b10 aK lK"), 120, 10);
        assertTrue(won.isWon());
        assertEquals(192, won.value());
        assertFalse(GameResult.evaluate(declaration, 18, cards("aU hU aA lA hA bA a10 l10 h10 b10 aK lK"), 116, 9)
                .isWon());
    }

    @Test
    void schneiderMayLiftTheValueToTheBid() {
        final var reached = GameResult.evaluate(LEAVES, 33, WITH_ONE, 90, 8);
        assertTrue(reached.isWon());
        assertFalse(reached.isOverbid());
        final var missed = GameResult.evaluate(LEAVES, 33, WITH_ONE, 89, 8);
        assertFalse(missed.isWon());
        assertTrue(missed.isOverbid());
        assertEquals(33, missed.value());
    }

    @Test
    void aDeclarerWithoutATrickIsSchwarz() {
        // With 1, game 2, Schneider 3, Schwarz 4.
        final var result = GameResult.evaluate(LEAVES, 22, WITH_ONE, 4, 0);
        assertFalse(result.isWon());
        assertTrue(result.isSchwarz());
        assertEquals(44, result.value());
    }
}
