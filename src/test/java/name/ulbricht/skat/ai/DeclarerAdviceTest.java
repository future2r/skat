package name.ulbricht.skat.ai;

import static name.ulbricht.skat.TestCards.card;
import static name.ulbricht.skat.TestCards.cards;
import static name.ulbricht.skat.TestCards.deal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import name.ulbricht.skat.engine.Game;
import name.ulbricht.skat.engine.PlayerView;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Deal;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.Seat;
import name.ulbricht.skat.rules.CardOrder;

/**
 * Checks the advice around the bidding, the skat and the announcement, each with its reason.
 */
class DeclarerAdviceTest {

    private static final String SIX_LEAVES = "aU bU aK aO lA l10 lO l9 hO b7";
    private static final String LOW_CARDS = "a7 aO l8 l10 h7 h9 hU b8 bU b10";

    private final SimplePlayer player = new SimplePlayer();

    /** Middlehand says values up to {@code bid}; forehand is asked to hold it. */
    private static Game askedToHold(final String hand, final String skat, final int bid) {
        final var game = new Game(deal(hand, skat));
        game.acceptBid();
        while (game.pendingBidValue() < bid) {
            game.acceptBid();
            game.acceptBid();
        }
        assertEquals(bid, game.pendingBidValue());
        return game;
    }

    /** Forehand has won the bidding with {@code bid}. */
    private static Game won(final String hand, final String skat, final int bid) {
        final var game = askedToHold(hand, skat, bid);
        game.acceptBid();
        game.passBid();
        game.passBid();
        assertEquals(Seat.FOREHAND, game.declarer());
        return game;
    }

    private static PlayerView forehand(final Game game) {
        return new PlayerView(game, Seat.FOREHAND);
    }

    @Test
    void aBidAboveTheValueIsPassed() {
        // With 1, game 2 x 11 for leaves.
        final var advice = this.player.adviseBid(forehand(askedToHold(SIX_LEAVES, "h7 b8", 23)));
        assertFalse(advice.accept());
        assertEquals(Advice.Reason.BID_TOO_HIGH, advice.reason());
        assertEquals(22, advice.number());
    }

    @Test
    void aHandWithoutAHandGameTakesTheSkat() {
        final var advice = this.player.adviseSkat(forehand(won(SIX_LEAVES, "h7 b8", 18)));
        assertTrue(advice.accept());
        assertEquals(Advice.Reason.TAKE_SKAT, advice.reason());
    }

    @Test
    void tensAreSavedInTheSkat() {
        final var game = won("lU bU lA l10 lO l9 l8 h10 b10 bK", "hK bO", 18);
        game.takeSkat();
        final var advice = this.player.adviseDiscard(forehand(game));
        assertEquals(cards("h10 b10"), advice.cards());
        assertEquals(Advice.Reason.DISCARD_POINTS, advice.reason());
        assertEquals(20, advice.number());
    }

    @Test
    void aNullHandPutsAwayItsHighestCardsAndPlaysNull() {
        final var game = won(LOW_CARDS, "a9 l9", 23);
        game.takeSkat();
        final var discard = this.player.adviseDiscard(forehand(game));
        assertEquals(cards("aO hU"), discard.cards());
        assertEquals(Advice.Reason.DISCARD_NULL, discard.reason());
        game.discard(card("aO"), card("hU"));
        final var advice = this.player.adviseDeclaration(forehand(game));
        assertEquals(Declaration.of(GameType.NULL), advice.declaration());
        assertEquals(Advice.Reason.DECLARE_NULL, advice.reason());
    }

    /** An ace and a king in the skat do not spoil a Null hand: they go straight back. */
    @Test
    void highCardsInTheSkatDoNotEndAPlannedNull() {
        final var game = won(LOW_CARDS, "aA bK", 18);
        game.takeSkat();
        final var discard = this.player.adviseDiscard(forehand(game));
        assertEquals(Set.of(card("aA"), card("bK")), Set.copyOf(discard.cards()));
        assertEquals(Advice.Reason.DISCARD_NULL, discard.reason());
        game.discard(card("aA"), card("bK"));
        assertEquals(Declaration.of(GameType.NULL), this.player.adviseDeclaration(forehand(game)).declaration());
    }

    /** Null is worth 23, so above that the cards are put away for the suit game announced later. */
    @Test
    void theCardsPutAwayFitTheGameThatReachesTheBid() {
        final var game = won(LOW_CARDS, "a9 l9", 24);
        game.takeSkat();
        final var discard = this.player.adviseDiscard(forehand(game));
        assertNotEquals(Advice.Reason.DISCARD_NULL, discard.reason());
        game.discard(discard.cards().get(0), discard.cards().get(1));
        final var declared = this.player.adviseDeclaration(forehand(game));
        assertTrue(declared.declaration().type().isSuitGame());
        for (final var card : discard.cards()) {
            assertFalse(CardOrder.isTrump(card, declared.declaration().type()), "Put away " + card);
        }
    }

    @Test
    void onlyTheTrumpsInHandAreCounted() {
        final var game = won(SIX_LEAVES, "h7 b8", 18);
        game.takeSkat();
        game.discard(card("l9"), card("b8"));
        assertEquals(5, this.player.adviseDeclaration(forehand(game)).number());
    }

    /** The partner leads the seven of trump and the declarer, who plays last, may hold a higher one. */
    @Test
    void aTrickTheDeclarerMayStillTakeGetsFewPoints() {
        final var game = new Game(deal("l7 a7 a8 a9 aO h7 h8 h9 b7 b8", "hO bO"));
        game.passBid();
        game.acceptBid();
        game.passBid();
        assertEquals(Seat.REARHAND, game.declarer());
        game.playHand();
        game.declare(Declaration.hand(GameType.LEAVES));
        game.play(card("l7"));
        final var view = new PlayerView(game, Seat.MIDDLEHAND);
        assertTrue(view.playableCards().contains(card("l10")));
        final var advice = this.player.advisePlay(view);
        assertEquals(Advice.Reason.PARTNER_AHEAD, advice.reason());
        assertNotEquals(card("l10"), advice.card());
    }

    /** The declarer's ace of acorns lies open, so the ten is not the highest card. */
    @Test
    void openCardsAreNotTakenForPlayedOnes() {
        final var game = new Game(deal("a10 a7 l9 l8 l7 h9 h8 h7 b9 b8", "b7 a8"));
        game.acceptBid();
        game.passBid();
        game.passBid();
        assertEquals(Seat.MIDDLEHAND, game.declarer());
        game.playHand();
        game.declare(new Declaration(GameType.GRAND, true, true, true, true));
        assertTrue(game.hand(Seat.MIDDLEHAND).contains(card("aA")));
        final var advice = this.player.advisePlay(forehand(game));
        assertEquals(Advice.Reason.LEAD_LOW, advice.reason());
    }

    /** With the declarer's cards open, the partner's ace is safe as long as the declarer has to follow. */
    @Test
    void openCardsShowThatAnAceIsSafe() {
        final var hands = new EnumMap<Seat, List<Card>>(Seat.class);
        hands.put(Seat.FOREHAND, cards("bA b9 b8 l9 l8 l7 h9 h8 h7 a7"));
        hands.put(Seat.MIDDLEHAND, cards("b10 b7 lO lK hO hK a8 a9 aO aK"));
        hands.put(Seat.REARHAND, cards("aU lU hU bU aA a10 lA l10 hA bK"));
        final var game = new Game(new Deal(hands, cards("h10 bO")));
        game.passBid();
        game.acceptBid();
        game.passBid();
        assertEquals(Seat.REARHAND, game.declarer());
        game.playHand();
        game.declare(new Declaration(GameType.GRAND, true, true, true, true));
        game.play(card("bA"));
        final var advice = this.player.advisePlay(new PlayerView(game, Seat.MIDDLEHAND));
        assertEquals(card("b10"), advice.card());
        assertEquals(Advice.Reason.SMEAR, advice.reason());
    }

    @Test
    void grandIsDeclaredWithTwoUnterAndAces() {
        final var game = won("aU lU aA lA l10 h9 h8 hO b9 b8", "b7 h7", 18);
        game.takeSkat();
        game.discard(card("b7"), card("h7"));
        final var advice = this.player.adviseDeclaration(forehand(game));
        assertEquals(Declaration.of(GameType.GRAND), advice.declaration());
        assertEquals(Advice.Reason.DECLARE_GRAND, advice.reason());
        assertEquals(2, advice.number());
    }

    @Test
    void aSafeNullIsPlayedOuvertWithoutTheSkat() {
        final var game = won("a7 a9 aU l7 l8 h7 b7 b9 bU bK", "bO bA", 18);
        assertFalse(this.player.adviseSkat(forehand(game)).accept());
        game.playHand();
        final var advice = this.player.adviseDeclaration(forehand(game));
        assertEquals(new Declaration(GameType.NULL, true, false, false, true), advice.declaration());
        assertEquals(Advice.Reason.DECLARE_NULL_OUVERT, advice.reason());
    }

    @Test
    void theStrongestSuitIsTheFallbackWhenNoGameReachesTheBid() {
        // With 1 even Grand is only worth 48.
        final var game = won(SIX_LEAVES, "h7 b8", 50);
        game.takeSkat();
        game.discard(card("h7"), card("b8"));
        final var advice = this.player.adviseDeclaration(forehand(game));
        assertEquals(Declaration.of(GameType.LEAVES), advice.declaration());
        assertEquals(Advice.Reason.DECLARE_FALLBACK, advice.reason());
        assertEquals(6, advice.number());
    }

    /** Through the open cards of the view, not only in the rule itself. */
    @Test
    void theOpenCardsOfNullOuvertAreUsed() {
        final var hands = new EnumMap<Seat, List<Card>>(Seat.class);
        hands.put(Seat.FOREHAND, cards("a8 a9 a10 h8 h9 lA lK lO bA bK"));
        hands.put(Seat.MIDDLEHAND, cards("hK l7 l8 l9 l10 b7 b8 b9 b10 bU"));
        hands.put(Seat.REARHAND, cards("a7 aU aO aK aA h7 h10 hU hO hA"));
        final var game = new Game(new Deal(hands, cards("lU bO")));
        game.acceptBid();
        game.passBid();
        game.passBid();
        assertEquals(Seat.MIDDLEHAND, game.declarer());
        game.playHand();
        game.declare(new Declaration(GameType.NULL, true, false, false, true));
        final var advice = this.player.advisePlay(forehand(game));
        assertEquals(card("h8"), advice.card());
        assertEquals(Advice.Reason.NULL_OPPONENT_FORCE, advice.reason());
    }

    /** Only aces and tens are left besides trumps, and the declarer may trump them. */
    @Test
    void aCostlyLeadIsNotCalledCheap() {
        final var game = new Game(deal("h10 b10 lK lO l9 l8 l7 aU lU hU", "a7 b7"));
        game.acceptBid();
        game.passBid();
        game.passBid();
        assertEquals(Seat.MIDDLEHAND, game.declarer());
        game.playHand();
        game.declare(Declaration.hand(GameType.LEAVES));
        final var advice = this.player.advisePlay(forehand(game));
        assertEquals(10, advice.card().points());
        assertEquals(Advice.Reason.LEAD_COSTLY, advice.reason());
    }

    @Test
    void anOpponentWithoutHighCardsLeadsLow() {
        final var game = new Game(deal("lO l9 hO h9 h8 aK aO a9 bK b9", "a7 b7"));
        game.acceptBid();
        game.passBid();
        game.passBid();
        assertEquals(Seat.MIDDLEHAND, game.declarer());
        game.playHand();
        game.declare(Declaration.hand(GameType.LEAVES));
        final var advice = this.player.advisePlay(forehand(game));
        assertEquals(card("h8"), advice.card());
        assertEquals(Advice.Reason.LEAD_LOW, advice.reason());
    }
}
