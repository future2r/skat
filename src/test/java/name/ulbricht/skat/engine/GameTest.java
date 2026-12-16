package name.ulbricht.skat.engine;

import static name.ulbricht.skat.TestCards.card;
import static name.ulbricht.skat.TestCards.cards;
import static name.ulbricht.skat.TestCards.nullDeal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;

import org.junit.jupiter.api.Test;

import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Deal;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.Seat;
import name.ulbricht.skat.rules.CardOrder;

class GameTest {

    /** Forehand holds all leaves, the Unter of acorns and the ace of hearts: a strong leaves game. */
    private static Deal deal() {
        final var hands = new EnumMap<Seat, List<Card>>(Seat.class);
        hands.put(Seat.FOREHAND, cards("aU lU lA l10 lK lO l9 l8 l7 hA"));
        hands.put(Seat.MIDDLEHAND, cards("hU bU aA a10 aK aO a9 a8 a7 h10"));
        hands.put(Seat.REARHAND, cards("bA b10 bK bO b9 b8 b7 hK hO h9"));
        return new Deal(hands, cards("h8 h7"));
    }

    /** Middlehand passes, rearhand passes, forehand plays for 18 and takes the skat. */
    private static Game gameWithForehandDeclaring(final GameType type) {
        final var game = new Game(deal());
        game.passBid();
        game.passBid();
        game.acceptBid();
        assertEquals(Phase.SKAT_DECISION, game.phase());
        game.takeSkat();
        assertEquals(12, game.hand(Seat.FOREHAND).size());
        game.discard(card("h8"), card("h7"));
        game.declare(Declaration.of(type));
        return game;
    }

    @Test
    void biddingLeadsToSkatDecision() {
        final var game = new Game(deal());
        assertEquals(Seat.MIDDLEHAND, game.actingSeat());
        game.passBid();
        game.passBid();
        game.acceptBid();
        assertEquals(Seat.FOREHAND, game.declarer());
        assertEquals(18, game.bid());
    }

    @Test
    void allPassedIsPassedIn() {
        final var game = new Game(deal());
        game.passBid();
        game.passBid();
        game.passBid();
        assertEquals(Phase.PASSED_IN, game.phase());
    }

    @Test
    void declarationMustMatchHandDecision() {
        final var game = new Game(deal());
        game.passBid();
        game.passBid();
        game.acceptBid();
        game.playHand();
        assertFalse(game.canDeclare(Declaration.of(GameType.LEAVES)));
        assertTrue(game.canDeclare(Declaration.hand(GameType.LEAVES)));
    }

    @Test
    void forehandLeadsAndPlayerMustZugeben() {
        final var game = gameWithForehandDeclaring(GameType.LEAVES);
        assertEquals(Seat.FOREHAND, game.actingSeat());
        game.play(card("hA"));
        assertEquals(cards("h10"), game.playableCards());
        assertThrows(IllegalArgumentException.class, () -> game.play(card("aA")));
    }

    @Test
    void trickWaitsForCollectionAndWinnerLeads() {
        final var game = gameWithForehandDeclaring(GameType.LEAVES);
        game.play(card("hA"));
        game.play(card("h10"));
        game.play(card("h9"));
        assertEquals(Phase.TRICK_COMPLETE, game.phase());
        assertEquals(Seat.FOREHAND, game.currentTrickWinner());
        game.collectTrick();
        assertEquals(Seat.FOREHAND, game.actingSeat());
        assertEquals(21, game.trickPoints(Seat.FOREHAND));
    }

    @Test
    void takeBackOnlyWhileNobodyPlayedAfterwards() {
        final var game = gameWithForehandDeclaring(GameType.LEAVES);
        game.play(card("hA"));
        assertTrue(game.canTakeBack(Seat.FOREHAND));
        game.play(card("h10"));
        assertFalse(game.canTakeBack(Seat.FOREHAND));
        assertThrows(IllegalStateException.class, () -> game.takeBack(Seat.FOREHAND));
        game.play(card("h9"));
        assertFalse(game.canTakeBack(Seat.MIDDLEHAND));
        assertTrue(game.canTakeBack(Seat.REARHAND));
        game.takeBack(Seat.REARHAND);
        assertEquals(Phase.PLAYING, game.phase());
        assertEquals(cards("hA h10"), game.currentTrick());
        assertEquals(Seat.REARHAND, game.actingSeat());
        assertTrue(game.hand(Seat.REARHAND).contains(card("h9")));
    }

    @Test
    void nullEndsAsSoonAsDeclarerTakesATrick() {
        final var game = gameWithForehandDeclaring(GameType.NULL);
        game.play(card("hA"));
        game.play(card("h10"));
        game.play(card("h9"));
        game.collectTrick();
        assertEquals(Phase.FINISHED, game.phase());
        assertFalse(game.result().isWon());
        assertEquals(23, game.result().value());
    }

    @Test
    void nullBelowBidCannotBeDeclared() {
        final var game = new Game(deal());
        game.acceptBid();
        for (var i = 0; i < 4; i++) {
            game.acceptBid();
            game.acceptBid();
        }
        game.passBid();
        game.passBid();
        assertTrue(game.bid() > 23);
        game.takeSkat();
        final var hand = new ArrayList<Card>(game.hand(game.declarer()));
        game.discard(hand.get(0), hand.get(1));
        assertFalse(game.canDeclare(Declaration.of(GameType.NULL)));
    }

    /** Plays the first playable card for everybody until the game is over. */
    private static void playToTheEnd(final Game game) {
        while (game.phase() != Phase.FINISHED) {
            if (game.phase() == Phase.TRICK_COMPLETE) {
                game.collectTrick();
            } else {
                game.play(game.playableCards().get(0));
            }
        }
    }

    @Test
    void theSkatCountsForTheHandDeclarer() {
        // The skat holds the Unter of hearts: forehand is "with 3" and gets its two points.
        final var hands = new EnumMap<Seat, List<Card>>(Seat.class);
        hands.put(Seat.FOREHAND, cards("aU lU lA l10 lK lO l9 l8 l7 hA"));
        hands.put(Seat.MIDDLEHAND, cards("h8 bU aA a10 aK aO a9 a8 a7 h10"));
        hands.put(Seat.REARHAND, cards("bA b10 bK bO b9 b8 b7 hK hO h9"));
        final var game = new Game(new Deal(hands, cards("hU h7")));
        game.passBid();
        game.passBid();
        game.acceptBid();
        game.playHand();
        game.declare(Declaration.hand(GameType.LEAVES));
        playToTheEnd(game);
        final var result = game.result();
        assertEquals(10, game.tricks().size());
        assertEquals(3, result.matadors());
        assertTrue(result.isWon());
        assertTrue(result.isSchwarz());
        assertEquals(120, result.declarerPoints());
        // With 3, game 4, hand 5, Schneider 6, Schwarz 7.
        assertEquals(77, result.value());
    }

    @Test
    void nullIsWonAfterTenTricksWithoutATrick() {
        final var game = new Game(nullDeal());
        game.passBid();
        game.passBid();
        game.acceptBid();
        game.playHand();
        game.declare(new Declaration(GameType.NULL, true, false, false, true));
        while (game.phase() != Phase.FINISHED) {
            if (game.phase() == Phase.TRICK_COMPLETE) {
                game.collectTrick();
            } else {
                final var playable = new ArrayList<Card>(game.playableCards());
                final var byStrength = Comparator.comparingInt((Card c) -> CardOrder.strength(c, GameType.NULL));
                final var lowest = Collections.min(playable, byStrength);
                game.play(lowest);
            }
        }
        assertEquals(10, game.tricks().size());
        assertTrue(game.result().isWon());
        assertEquals(59, game.result().value());
    }

    @Test
    void onlyTwoDifferentOwnCardsCanBePutAway() {
        final var game = new Game(deal());
        game.passBid();
        game.passBid();
        game.acceptBid();
        game.takeSkat();
        assertThrows(IllegalArgumentException.class, () -> game.discard(card("h8"), card("h8")));
        assertThrows(IllegalArgumentException.class, () -> game.discard(card("h8"), card("bA")));
        assertEquals(Phase.DISCARD, game.phase());
        assertEquals(12, game.hand(Seat.FOREHAND).size());
    }

    @Test
    void actionsOfAnotherPhaseAreRejected() {
        final var bidding = new Game(deal());
        assertThrows(IllegalStateException.class, () -> bidding.play(card("aU")));
        assertThrows(IllegalStateException.class, bidding::takeSkat);
        final var playing = gameWithForehandDeclaring(GameType.LEAVES);
        assertThrows(IllegalStateException.class, playing::acceptBid);
        assertThrows(IllegalStateException.class, playing::takeSkat);
        playing.play(card("hA"));
        assertThrows(IllegalStateException.class, playing::collectTrick);
    }
}
