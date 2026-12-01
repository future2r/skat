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
    private static final int TRICK_WORTH_WINNING = 10;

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
        final var accept = value > 0 && value <= max;
        if (!accept) {
            return Advice.bid(false, Advice.Reason.BID_TOO_HIGH, max);
        }
        // Above the value with the skat, the bid only holds if the game is played hand.
        final var handNeeded = value > HandEvaluator.maxBid(view.hand());
        return Advice.bid(true, handNeeded ? Advice.Reason.BID_REACHES_HAND : Advice.Reason.BID_REACHES, max);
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
        var type = HandEvaluator.preferredGame(cards);
        if (type == null) {
            type = HandEvaluator.bestSuitGame(cards);
        }
        final var candidates = new ArrayList<Card>(cards);
        if (type == GameType.NULL) {
            final var nullType = type;
            candidates.sort(Comparator.comparingInt((Card c) -> CardOrder.strength(c, nullType)).reversed());
            final var chosen = new ArrayList<Card>(candidates.subList(0, 2));
            return Advice.discard(chosen, Advice.Reason.DISCARD_NULL, Card.totalPoints(chosen), null);
        }
        final var game = type;
        candidates.sort(Comparator.comparingInt((Card c) -> discardScore(c, cards, game)).reversed());
        final var chosen = new ArrayList<Card>(candidates.subList(0, 2));
        final var given = suitGivenUp(cards, chosen, game);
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
                if (handGame.isOuvert()) {
                    return Advice.declare(handGame, Advice.Reason.DECLARE_NULL_OUVERT, 0);
                }
                return declarationAdvice(cards, handGame.type(), true, false);
            }
        }
        final var preferred = HandEvaluator.preferredGame(cards);
        if (preferred != null && reaches(cards, preferred, hand, bid)) {
            return declarationAdvice(cards, preferred, hand, false);
        }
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
        if (best == null) {
            return declarationAdvice(cards, HandEvaluator.bestSuitGame(cards), hand, true);
        }
        return declarationAdvice(cards, best, hand, false);
    }

    private static Advice declarationAdvice(final List<Card> cards, final GameType type, final boolean hand,
            final boolean fallback) {
        final var declaration = hand ? Declaration.hand(type) : Declaration.of(type);
        if (type == GameType.NULL) {
            return Advice.declare(declaration, Advice.Reason.DECLARE_NULL, 0);
        }
        var trumps = 0;
        for (final var card : cards) {
            if (CardOrder.isTrump(card, type)) {
                trumps++;
            }
        }
        final Advice.Reason reason;
        if (fallback) {
            reason = Advice.Reason.DECLARE_FALLBACK;
        } else {
            reason = type == GameType.GRAND ? Advice.Reason.DECLARE_GRAND : Advice.Reason.DECLARE_SUIT;
        }
        return Advice.declare(declaration, reason, trumps);
    }

    private static boolean reaches(final List<Card> cards, final GameType type, final boolean hand, final int bid) {
        final var declaration = hand ? Declaration.hand(type) : Declaration.of(type);
        return HandEvaluator.value(cards, declaration) >= bid;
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
        if (type == GameType.NULL) {
            return playNull(view, playable, trick, type);
        }
        if (trick.isEmpty()) {
            return lead(view, playable, type);
        }
        return follow(view, playable, trick, type);
    }

    private static Advice lead(final PlayerView view, final List<Card> playable, final GameType type) {
        final var trumps = filter(playable, type, true);
        final var plain = filter(playable, type, false);
        final var memory = CardMemory.of(view);
        if (view.isDeclarer() && !trumps.isEmpty() && memory.opponentMayHoldTrump(view.seat(), view.declarer())) {
            return Advice.play(strongest(trumps, type), Advice.Reason.DRAW_TRUMPS);
        }
        for (final var card : plain) {
            if (card.rank() == Rank.ACE && !canBeTrumped(view, memory, card)) {
                return Advice.play(card, Advice.Reason.LEAD_ACE);
            }
        }
        for (final var card : plain) {
            if (card.rank() == Rank.TEN && memory.isHighest(card) && !canBeTrumped(view, memory, card)) {
                return Advice.play(card, Advice.Reason.LEAD_TEN_HIGH);
            }
        }
        return Advice.play(cheapest(plain.isEmpty() ? trumps : plain, type), Advice.Reason.LEAD_LOW);
    }

    /**
     * Tells whether an opponent of the leading player has shown to have no card of this suit and
     * may still hold a trump, so a high card led there could be lost.
     */
    private static boolean canBeTrumped(final PlayerView view, final CardMemory memory, final Card card) {
        if (memory.unseenTrumps() == 0) {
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

    private static Advice follow(final PlayerView view, final List<Card> playable, final List<Card> trick,
            final GameType type) {
        return followRule(playable, trick, type, view.trickLeader(), view.seat(), view.declarer());
    }

    /**
     * The rules of thumb for a card into a led trick, without memory; also used by the playouts of
     * the strong player.
     */
    static Advice followRule(final List<Card> playable, final List<Card> trick, final GameType type, final Seat leader,
            final Seat player,
            final Seat declarer) {
        if (playable.size() == 1) {
            return Advice.play(playable.get(0), Advice.Reason.ONLY_CARD);
        }
        final var winnerIndex = TrickRules.winnerIndex(trick, type);
        final var best = trick.get(winnerIndex);
        final var isDeclarer = player == declarer;
        final var partnerWinning = !isDeclarer && leader.after(winnerIndex) != declarer;
        final var lastToPlay = trick.size() == TrickRules.TRICK_SIZE - 1;
        if (partnerWinning) {
            final var safe = lastToPlay || CardOrder.isTrump(best, type) || best.rank() == Rank.ACE;
            return safe ? Advice.play(mostPoints(playable, type), Advice.Reason.SMEAR)
                    : Advice.play(cheapest(playable, type), Advice.Reason.PARTNER_AHEAD);
        }
        final var winners = new ArrayList<Card>();
        for (final var card : playable) {
            if (CardOrder.beats(card, best, type)) {
                winners.add(card);
            }
        }
        if (winners.isEmpty()) {
            return Advice.play(cheapest(playable, type), Advice.Reason.CANNOT_WIN);
        }
        final var worthIt = lastToPlay || isDeclarer || Card.totalPoints(trick) >= TRICK_WORTH_WINNING;
        if (worthIt) {
            return Advice.play(cheapest(winners, type), Advice.Reason.WIN_CHEAPLY);
        }
        return Advice.play(cheapest(playable, type), Advice.Reason.NOT_WORTH);
    }

    private static Advice playNull(final PlayerView view, final List<Card> playable, final List<Card> trick,
            final GameType type) {
        return nullRule(playable, trick, type, view.isDeclarer());
    }

    /** The rules of thumb for a Null game; also used by the playouts of the strong player. */
    static Advice nullRule(final List<Card> playable, final List<Card> trick, final GameType type,
            final boolean isDeclarer) {
        final Comparator<Card> byStrength = Comparator.comparingInt(c -> CardOrder.strength(c, type));
        final var lowest = playable.stream().min(byStrength).orElseThrow(IllegalStateException::new);
        if (!isDeclarer) {
            return Advice.play(lowest, Advice.Reason.NULL_OPPONENT_LOW);
        }
        if (trick.isEmpty()) {
            return Advice.play(lowest, Advice.Reason.NULL_LEAD_LOW);
        }
        final var best = trick.get(TrickRules.winnerIndex(trick, type));
        Card safeHighest = null;
        for (final var card : playable) {
            if (!CardOrder.beats(card, best, type)
                    && (safeHighest == null || byStrength.compare(card, safeHighest) > 0)) {
                safeHighest = card;
            }
        }
        if (safeHighest != null) {
            return Advice.play(safeHighest, Advice.Reason.NULL_STAY_BELOW);
        }
        return Advice.play(lowest, Advice.Reason.NULL_CANNOT_STAY_BELOW);
    }

    static List<Card> filter(final List<Card> cards, final GameType type, final boolean trump) {
        final var result = new ArrayList<Card>();
        for (final var card : cards) {
            if (CardOrder.isTrump(card, type) == trump) {
                result.add(card);
            }
        }
        return result;
    }

    /** The card that costs least: few points, plain before trump, weak before strong. */
    static Card cheapest(final List<Card> cards, final GameType type) {
        return cards.stream().min(costOrder(type)).orElseThrow(IllegalStateException::new);
    }

    private static Card mostPoints(final List<Card> cards, final GameType type) {
        return cards.stream().max(Comparator.comparingInt(Card::points)
                .thenComparing(costOrder(type).reversed())).orElseThrow(IllegalStateException::new);
    }

    static Card strongest(final List<Card> cards, final GameType type) {
        return cards.stream().max(Comparator.comparingInt(c -> CardOrder.strength(c, type)))
                .orElseThrow(IllegalStateException::new);
    }

    private static Comparator<Card> costOrder(final GameType type) {
        return Comparator.comparingInt(Card::points)
                .thenComparingInt(c -> CardOrder.isTrump(c, type) ? 1 : 0)
                .thenComparingInt(c -> CardOrder.strength(c, type));
    }
}
