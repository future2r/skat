package name.ulbricht.skat.ai;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import name.ulbricht.skat.engine.PlayerView;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.Rank;
import name.ulbricht.skat.model.Seat;
import name.ulbricht.skat.model.Suit;
import name.ulbricht.skat.rules.CardOrder;
import name.ulbricht.skat.rules.TrickRules;

/**
 * A straightforward computer player built on common rules of thumb. It never cheats: all
 * decisions use the {@link PlayerView} only.
 *
 * <p>Every decision is first made as an {@link Advice} with its reason, so the same rules give
 * the human player a tip.
 */
public final class SimplePlayer implements ComputerPlayer {

    private static final int VOID_BONUS = 5;
    private static final int KEEP_ACE = -100;

    @Override
    public boolean acceptBid(final PlayerView view) {
        return adviseBid(view).accept();
    }

    @Override
    public boolean playHand(final PlayerView view) {
        return !adviseSkat(view).accept();
    }

    @Override
    public List<Card> discard(final PlayerView view) {
        return adviseDiscard(view).cards();
    }

    @Override
    public Declaration declare(final PlayerView view) {
        return adviseDeclaration(view).declaration();
    }

    @Override
    public Card play(final PlayerView view) {
        return advisePlay(view).card();
    }

    /**
     * Decides whether to say or hold the value in question.
     *
     * @param view the bidding player's view
     * @return the advice
     */
    public Advice adviseBid(final PlayerView view) {
        final var value = view.pendingBidValue();
        final var max = HandEvaluator.maxBidWithHand(view.hand());
        if (max == 0) {
            return Advice.bid(false, Advice.Reason.BID_WEAK, 0);
        }
        // Above the value with the skat, a bid only holds if the game is played hand.
        final var maxWithSkat = HandEvaluator.maxBid(view.hand());
        if (value <= 0 || value > max) {
            return Advice.bid(false,
                    max > maxWithSkat ? Advice.Reason.BID_TOO_HIGH_HAND : Advice.Reason.BID_TOO_HIGH, max);
        }
        if (value > maxWithSkat) {
            return Advice.bid(true, Advice.Reason.BID_REACHES_HAND, max);
        }
        return Advice.bid(true, Advice.Reason.BID_REACHES, maxWithSkat);
    }

    /**
     * Decides whether to take up the skat: only very strong hands are played without it.
     *
     * @param view the declarer's view
     * @return the advice
     */
    public Advice adviseSkat(final PlayerView view) {
        final var hand = HandEvaluator.handGame(view.hand());
        if (hand != null && HandEvaluator.value(view.hand(), hand) >= view.bid()) {
            return Advice.skat(false, Advice.Reason.PLAY_HAND);
        }
        return Advice.skat(true, Advice.Reason.TAKE_SKAT);
    }

    /**
     * Chooses two cards to put away.
     *
     * @param view the declarer's view with twelve cards in hand
     * @return the advice
     */
    public Advice adviseDiscard(final PlayerView view) {
        final var cards = view.hand();
        final var forNull = HandEvaluator.nullDiscard(cards);
        final var nullPossible = !forNull.isEmpty();
        final var planned = plannedGame(cards, nullPossible, view.isHand(), view.bid());
        if (planned == GameType.NULL) {
            return Advice.discard(forNull, Advice.Reason.DISCARD_NULL, Card.totalPoints(forNull), null);
        }
        final var type = planned != null ? planned : HandEvaluator.bestSuitGame(cards);
        final var candidates = new ArrayList<Card>(cards);
        candidates.sort(Comparator.comparingInt((Card c) -> discardScore(c, cards, type)).reversed());
        final var chosen = new ArrayList<Card>(candidates.subList(0, 2));
        final var given = suitGivenUp(cards, chosen, type);
        final var reason = given != null ? Advice.Reason.DISCARD_VOID : Advice.Reason.DISCARD_POINTS;
        return Advice.discard(chosen, reason, Card.totalPoints(chosen), given);
    }

    /** Higher means better to put away: points of plain cards, creating voids, never aces or trumps. */
    private static int discardScore(final Card card, final List<Card> cards, final GameType type) {
        if (CardOrder.isTrump(card, type)) {
            return KEEP_ACE * 2 - CardOrder.strength(card, type);
        }
        if (card.rank() == Rank.ACE) {
            return KEEP_ACE;
        }
        return card.points() + (plainCardsOf(cards, card.suit(), type) == 1 ? VOID_BONUS : 0);
    }

    /** Returns the plain suit that no longer appears in the hand after putting the cards away. */
    private static Suit suitGivenUp(final List<Card> cards, final List<Card> putAway, final GameType type) {
        for (final var card : putAway) {
            if (!CardOrder.isTrump(card, type)
                    && plainCardsOf(cards, card.suit(), type) == plainCardsOf(putAway, card.suit(), type)) {
                return card.suit();
            }
        }
        return null;
    }

    private static int plainCardsOf(final List<Card> cards, final Suit suit, final GameType type) {
        var count = 0;
        for (final var card : cards) {
            if (!CardOrder.isTrump(card, type) && card.suit() == suit) {
                count++;
            }
        }
        return count;
    }

    /**
     * Chooses the game to announce.
     *
     * @param view the declarer's view
     * @return the advice
     */
    public Advice adviseDeclaration(final PlayerView view) {
        final var cards = new ArrayList<Card>(view.hand());
        cards.addAll(view.knownSkat());
        final var hand = view.isHand();
        final var bid = view.bid();
        if (hand) {
            final var handGame = HandEvaluator.handGame(cards);
            if (handGame != null && HandEvaluator.value(cards, handGame) >= bid) {
                return handGame.isOuvert()
                        ? Advice.declare(handGame, Advice.Reason.DECLARE_NULL_OUVERT, 0)
                        : declarationAdvice(view, handGame.type(), reasonToDeclare(handGame.type()));
            }
        }
        final var planned = plannedGame(cards, HandEvaluator.isNullCandidate(view.hand()), hand, bid);
        if (planned == null) {
            return declarationAdvice(view, HandEvaluator.bestSuitGame(cards), Advice.Reason.DECLARE_FALLBACK);
        }
        return declarationAdvice(view, planned, reasonToDeclare(planned));
    }

    /**
     * Chooses the game for the declarer's cards, the same before and after putting two away.
     *
     * @param cards all cards of the declarer, with the skat if it is known
     * @param nullPossible whether the hand is or can be made good for Null
     * @param hand whether the declarer plays hand
     * @param bid the value the game has to reach
     * @return the game, or {@code null} if none reaches the bid
     */
    private static GameType plannedGame(final List<Card> cards, final boolean nullPossible, final boolean hand,
            final int bid) {
        final var preferred = HandEvaluator.preferredTrumpGame(cards);
        if (preferred != null && reaches(cards, preferred, hand, bid)) {
            return preferred;
        }
        if (nullPossible && reaches(cards, GameType.NULL, hand, bid)) {
            return GameType.NULL;
        }
        return strongestTrumpGame(cards, hand, bid);
    }

    /** The Grand or suit game with the greatest strength that reaches the bid, or {@code null} if none does. */
    private static GameType strongestTrumpGame(final List<Card> cards, final boolean hand, final int bid) {
        GameType best = null;
        double bestStrength = -1;
        for (final var type : GameType.values()) {
            if (type == GameType.NULL || !reaches(cards, type, hand, bid)) {
                continue;
            }
            final var strength = HandEvaluator.strength(cards, type);
            if (strength > bestStrength) {
                best = type;
                bestStrength = strength;
            }
        }
        return best;
    }

    private static Advice declarationAdvice(final PlayerView view, final GameType type, final Advice.Reason reason) {
        return Advice.declare(declaration(type, view.isHand()), reason, PlayRules.trumps(view.hand(), type).size());
    }

    private static Advice.Reason reasonToDeclare(final GameType type) {
        switch (type) {
            case NULL:
                return Advice.Reason.DECLARE_NULL;
            case GRAND:
                return Advice.Reason.DECLARE_GRAND;
            default:
                return Advice.Reason.DECLARE_SUIT;
        }
    }

    private static boolean reaches(final List<Card> cards, final GameType type, final boolean hand, final int bid) {
        return HandEvaluator.value(cards, declaration(type, hand)) >= bid;
    }

    private static Declaration declaration(final GameType type, final boolean hand) {
        return hand ? Declaration.hand(type) : Declaration.of(type);
    }

    /**
     * Chooses the card to play.
     *
     * @param view the view of the player on turn
     * @return the advice
     */
    public Advice advisePlay(final PlayerView view) {
        final var playable = view.playableCards();
        if (playable.size() == 1) {
            return Advice.play(playable.get(0), Advice.Reason.ONLY_CARD);
        }
        final var type = view.declaration().type();
        final var trick = view.currentTrick();
        final var situation = new PlaySituation(playable, trick, type, view.trickLeader(), view.declarer());
        if (type == GameType.NULL) {
            return NullRules.play(situation, view.openHand());
        }
        if (situation.isLead()) {
            return lead(view, playable, type);
        }
        return PlayRules.follow(situation, !declarerMayTake(view, trick, type));
    }

    private static Advice lead(final PlayerView view, final List<Card> playable, final GameType type) {
        final var trumps = PlayRules.trumps(playable, type);
        final var plain = PlayRules.plainCards(playable, type);
        final var memory = CardMemory.of(view);
        if (view.isDeclarer() && !trumps.isEmpty() && memory.opponentMayHoldTrump(view.seat())) {
            final var drawing = trumpToDraw(trumps, type, memory);
            if (drawing != null) {
                return Advice.play(drawing, Advice.Reason.DRAW_TRUMPS);
            }
            if (plain.isEmpty()) {
                return Advice.play(PlayRules.cheapest(trumps, type), Advice.Reason.DRAW_TRUMPS);
            }
        }
        final var highCard = leadHighCard(view, memory, plain);
        if (highCard != null) {
            return highCard;
        }
        final var cheapest = PlayRules.cheapest(plain.isEmpty() ? trumps : plain, type);
        final var costly = cheapest.points() >= Rank.TEN.points();
        return Advice.play(cheapest, costly ? Advice.Reason.LEAD_COSTLY : Advice.Reason.LEAD_LOW);
    }

    /** Leads an ace or else a ten that is unlikely to be lost; {@code null} if there is none. */
    private static Advice leadHighCard(final PlayerView view, final CardMemory memory, final List<Card> plain) {
        final var safe = PlayRules.select(plain, card -> !canBeTrumped(view, memory, card));
        for (final var card : safe) {
            if (card.rank() == Rank.ACE) {
                return Advice.play(card, Advice.Reason.LEAD_ACE);
            }
        }
        for (final var card : safe) {
            if (card.rank() == Rank.TEN && memory.isHighest(card)) {
                return Advice.play(card, Advice.Reason.LEAD_TEN_HIGH);
            }
        }
        return null;
    }

    /**
     * Tells whether an opponent of the leading player has shown to have no card of this suit and
     * may still hold a trump, so a high card led there could be lost.
     */
    private static boolean canBeTrumped(final PlayerView view, final CardMemory memory, final Card card) {
        if (memory.outstandingTrumps() == 0) {
            return false;
        }
        for (final var seat : Seat.values()) {
            final var opponent = view.isDeclarer() ? seat != view.seat() : seat == view.declarer();
            if (opponent && memory.isVoid(seat, card) && !memory.isTrumpVoid(seat)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The trump to draw the opponents' trumps with: the strongest if nothing can beat it, or else a
     * cheap one. An ace or ten is not risked.
     *
     * @return the trump, or {@code null} if only the ace or ten is left and could be lost
     */
    private static Card trumpToDraw(final List<Card> trumps, final GameType type, final CardMemory memory) {
        final var strongest = PlayRules.strongest(trumps, type);
        if (memory.isHighest(strongest)) {
            return strongest;
        }
        final var low = PlayRules.select(trumps, card -> card.rank() != Rank.ACE && card.rank() != Rank.TEN);
        return low.isEmpty() ? null : PlayRules.cheapest(low, type);
    }

    /**
     * Tells whether the declarer, who still has to play, may hold a card that takes the trick from
     * the partner. A card the declarer has shown not to hold is left out; unless the cards lie open,
     * the declarer may always have no card of the led suit.
     */
    private static boolean declarerMayTake(final PlayerView view, final List<Card> trick, final GameType type) {
        final var memory = CardMemory.of(view);
        final var open = view.openHand();
        final var lead = trick.get(0);
        final var best = trick.get(TrickRules.winnerIndex(trick, type));
        final var mayLackSuit = open.isEmpty() || memory.isVoid(view.declarer(), lead);
        final var possibleCards = open.isEmpty() ? memory.unseen() : open;
        for (final var card : possibleCards) {
            if (CardOrder.beats(card, best, type) && !memory.isVoid(view.declarer(), card)
                    && (mayLackSuit || CardOrder.follows(lead, card, type))) {
                return true;
            }
        }
        return false;
    }
}
