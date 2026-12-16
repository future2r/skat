package name.ulbricht.skat.ai;

import static name.ulbricht.skat.TestCards.card;
import static name.ulbricht.skat.TestCards.cards;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.Seat;

/**
 * Checks the rules of thumb for following a trick, each with its reason.
 */
class PlayRulesTest {

    private static void assertAdvice(final String card, final Advice.Reason reason, final Advice advice) {
        assertEquals(reason, advice.reason());
        assertEquals(card(card), advice.card());
    }

    /** Follows in a leaves game; forehand leads. */
    private static Advice follow(final String playable, final String trick, final Seat player, final Seat declarer) {
        return follow(playable, trick, player, declarer, false);
    }

    private static Advice follow(final String playable, final String trick, final Seat player, final Seat declarer,
            final boolean safeFromDeclarer) {
        return SimplePlayer.followRule(cards(playable), cards(trick), GameType.LEAVES, Seat.FOREHAND, player, declarer,
                safeFromDeclarer);
    }

    /** The declarer or an opponent plays into a Null trick led by forehand. */
    private static Advice playNull(final String playable, final String trick, final Seat declarer) {
        final var played = trick.isEmpty() ? List.<Card>of() : cards(trick);
        return SimplePlayer.nullRule(cards(playable), played, Seat.FOREHAND, Seat.FOREHAND.after(played.size()),
                declarer, List.of());
    }

    /** An opponent plays into a Null ouvert trick led by forehand and sees the declarer's cards. */
    private static Advice playNullOuvert(final String playable, final String trick, final String openHand) {
        final var played = trick.isEmpty() ? List.<Card>of() : cards(trick);
        return SimplePlayer.nullRule(cards(playable), played, Seat.FOREHAND, Seat.FOREHAND.after(played.size()),
                Seat.REARHAND, cards(openHand));
    }

    @Test
    void theLastPlayerSmearsThePartnersTrick() {
        assertAdvice("a10", Advice.Reason.SMEAR,
                follow("a10 aO a7", "aA a8", Seat.REARHAND, Seat.MIDDLEHAND));
    }

    @Test
    void thePartnerAheadWithAWeakCardGetsLittle() {
        assertAdvice("a7", Advice.Reason.PARTNER_AHEAD,
                follow("a10 a7", "aK", Seat.MIDDLEHAND, Seat.REARHAND));
    }

    @Test
    void theDeclarerWinsWithTheCheapestCard() {
        assertAdvice("l7", Advice.Reason.WIN_CHEAPLY,
                follow("aU l7 lA h7", "aA a10", Seat.REARHAND, Seat.REARHAND));
    }

    @Test
    void anOpponentLeavesACheapTrickToTheDeclarer() {
        assertAdvice("a8", Advice.Reason.NOT_WORTH,
                follow("aA a8", "a9", Seat.MIDDLEHAND, Seat.FOREHAND));
    }

    @Test
    void anOpponentTakesAValuableTrick() {
        assertAdvice("aA", Advice.Reason.GO_AHEAD,
                follow("aA a8", "a10", Seat.MIDDLEHAND, Seat.FOREHAND));
    }

    @Test
    void theDeclarerInTheMiddleIsOnlyAheadForNow() {
        assertAdvice("a8", Advice.Reason.GO_AHEAD,
                follow("a8 aA", "a7", Seat.MIDDLEHAND, Seat.MIDDLEHAND));
    }

    @Test
    void withoutPointsToSpareTheReasonDoesNotPromiseAny() {
        assertAdvice("a7", Advice.Reason.NOTHING_TO_SMEAR,
                follow("a7 a8", "aA a9", Seat.REARHAND, Seat.MIDDLEHAND));
        assertAdvice("bU", Advice.Reason.NOTHING_TO_SMEAR,
                follow("aU bU", "lU l7", Seat.REARHAND, Seat.MIDDLEHAND));
    }

    @Test
    void whoCannotWinGivesTheFewestPoints() {
        assertAdvice("a9", Advice.Reason.CANNOT_WIN,
                follow("a10 aK a9", "aA", Seat.MIDDLEHAND, Seat.FOREHAND));
    }

    @Test
    void theNullDeclarerLeadsLowAndStaysBelow() {
        assertAdvice("a7", Advice.Reason.NULL_LEAD_LOW, playNull("a7 aU bO", "", Seat.FOREHAND));
        assertAdvice("aU", Advice.Reason.NULL_STAY_BELOW, playNull("a7 aU aK", "aO", Seat.MIDDLEHAND));
        assertAdvice("aU", Advice.Reason.NULL_CANNOT_STAY_BELOW, playNull("aU aK", "a10", Seat.MIDDLEHAND));
    }

    @Test
    void theNullDeclarerDiscardsTheHighestCard() {
        assertAdvice("bK", Advice.Reason.NULL_STAY_BELOW, playNull("h7 bK", "aO", Seat.MIDDLEHAND));
    }

    @Test
    void theNullOpponentsPlayLow() {
        assertAdvice("a8", Advice.Reason.NULL_OPPONENT_LOW, playNull("a8 aA", "", Seat.REARHAND));
        assertAdvice("a8", Advice.Reason.NULL_OPPONENT_LOW, playNull("a8 aA", "a9", Seat.REARHAND));
    }

    @Test
    void theNullOpponentsLeaveTheTrickToTheDeclarer() {
        assertAdvice("a8", Advice.Reason.NULL_OPPONENT_STAY_BELOW, playNull("a8 aA", "a9", Seat.FOREHAND));
        assertAdvice("a8", Advice.Reason.NULL_OPPONENT_STAY_BELOW, playNull("a8 aA", "a7 a9", Seat.MIDDLEHAND));
    }

    @Test
    void theNullOpponentsKeepTheirLowCardsWhenTheCardDoesNotMatter() {
        // No acorns, so any card may go.
        assertAdvice("hA", Advice.Reason.NULL_OPPONENT_DISCARD, playNull("h7 hA", "aK", Seat.REARHAND));
        // No acorns, and the declarer is ahead.
        assertAdvice("hA", Advice.Reason.NULL_OPPONENT_DISCARD, playNull("h7 hA bK", "a9", Seat.FOREHAND));
        // The partner is already above the declarer.
        assertAdvice("aA", Advice.Reason.NULL_OPPONENT_DISCARD, playNull("a8 aA", "aK a9", Seat.MIDDLEHAND));
        // Every card goes above the declarer.
        assertAdvice("aA", Advice.Reason.NULL_OPPONENT_DISCARD, playNull("a10 aA", "a9", Seat.FOREHAND));
    }

    @Test
    void openNullCardsShowWhereTheDeclarerCannotStayBelow() {
        // The declarer has no acorns and would discard the king; on hearts the king has to take the trick.
        assertAdvice("h8", Advice.Reason.NULL_OPPONENT_FORCE, playNullOuvert("a7 h8 hA", "", "hK b7"));
        assertAdvice("a7", Advice.Reason.NULL_OPPONENT_LOW, playNullOuvert("a7 hA", "", "hK b7"));
        assertAdvice("h8", Advice.Reason.NULL_OPPONENT_FORCE, playNullOuvert("h8 hA", "h9", "hK b7"));
        // The declarer stays below whatever is played, so the high card may go.
        assertAdvice("hA", Advice.Reason.NULL_OPPONENT_DISCARD, playNullOuvert("h8 hA", "h9", "h7 hK"));
    }

    @Test
    void anUnterIsNotGivenAway() {
        // A worthless trick of the declarer, the partner's unsafe trick, and one that stays with the partner.
        assertAdvice("hO", Advice.Reason.NOT_WORTH,
                follow("aU hO hK", "a9", Seat.MIDDLEHAND, Seat.FOREHAND));
        assertAdvice("hO", Advice.Reason.PARTNER_AHEAD,
                follow("aU hO", "aK", Seat.MIDDLEHAND, Seat.REARHAND));
        assertAdvice("b8", Advice.Reason.NOTHING_TO_SMEAR,
                follow("aU b9 b8", "aA a7", Seat.REARHAND, Seat.MIDDLEHAND));
        assertAdvice("lK", Advice.Reason.CANNOT_WIN,
                follow("bU lK", "lU", Seat.MIDDLEHAND, Seat.FOREHAND));
    }

    @Test
    void aWorthlessTrickIsLeftToTheDeclarerIfPossible() {
        // The king costs more than the seven of trump, but the seven would take the trick.
        assertAdvice("hK", Advice.Reason.NOT_WORTH,
                follow("l7 hK", "a9", Seat.MIDDLEHAND, Seat.FOREHAND));
        assertAdvice("l7", Advice.Reason.NOT_WORTH,
                follow("l7 l8", "a9", Seat.MIDDLEHAND, Seat.FOREHAND));
    }

    @Test
    void aTrickTheDeclarerCannotTakeGetsThePoints() {
        assertAdvice("a10", Advice.Reason.SMEAR,
                follow("a10 a7", "aA", Seat.MIDDLEHAND, Seat.REARHAND, true));
        assertAdvice("a7", Advice.Reason.PARTNER_AHEAD,
                follow("a10 a7", "aA", Seat.MIDDLEHAND, Seat.REARHAND, false));
    }
}
