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
    /** An Unter is kept rather than a king (4 points), but goes before a ten. */
    private static final int UNTER_COST = 5;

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
        final var accept = value > 0 && value <= max;
        if (!accept) {
            return Advice.bid(false,
                    max > maxWithSkat ? Advice.Reason.BID_TOO_HIGH_HAND : Advice.Reason.BID_TOO_HIGH, max);
        }
        final var handNeeded = value > maxWithSkat;
        return handNeeded ? Advice.bid(true, Advice.Reason.BID_REACHES_HAND, max)
                : Advice.bid(true, Advice.Reason.BID_REACHES, maxWithSkat);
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
        final var planned = plannedGame(cards, !forNull.isEmpty(), false, view.bid());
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
                if (handGame.isOuvert()) {
                    return Advice.declare(handGame, Advice.Reason.DECLARE_NULL_OUVERT, 0);
                }
                return declarationAdvice(view.hand(), handGame.type(), true, false);
            }
        }
        final var planned = plannedGame(cards, HandEvaluator.isNullCandidate(view.hand()), hand, bid);
        final var fallback = planned == null;
        return declarationAdvice(view.hand(), fallback ? HandEvaluator.bestSuitGame(cards) : planned, hand, fallback);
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

    private static Advice declarationAdvice(final List<Card> cards, final GameType type, final boolean hand,
            final boolean fallback) {
        final var declaration = declaration(type, hand);
        if (type == GameType.NULL) {
            return Advice.declare(declaration, Advice.Reason.DECLARE_NULL, 0);
        }
        final Advice.Reason reason;
        if (fallback) {
            reason = Advice.Reason.DECLARE_FALLBACK;
        } else {
            reason = type == GameType.GRAND ? Advice.Reason.DECLARE_GRAND : Advice.Reason.DECLARE_SUIT;
        }
        return Advice.declare(declaration, reason, filter(cards, type, true).size());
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
        if (type == GameType.NULL) {
            return nullRule(playable, trick, view.trickLeader(), view.seat(), view.declarer(), view.openHand());
        }
        if (trick.isEmpty()) {
            return lead(view, playable, type);
        }
        return followRule(playable, trick, type, view.trickLeader(), view.seat(), view.declarer(),
                !declarerMayTake(view, trick, type));
    }

    private static Advice lead(final PlayerView view, final List<Card> playable, final GameType type) {
        final var trumps = filter(playable, type, true);
        final var plain = filter(playable, type, false);
        final var memory = CardMemory.of(view);
        if (view.isDeclarer() && !trumps.isEmpty() && memory.opponentMayHoldTrump(view.seat())) {
            final var drawing = trumpToDraw(trumps, type, memory);
            if (drawing != null || plain.isEmpty()) {
                return Advice.play(drawing != null ? drawing : cheapest(trumps, type), Advice.Reason.DRAW_TRUMPS);
            }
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
        final var cheapest = cheapest(plain.isEmpty() ? trumps : plain, type);
        return Advice.play(cheapest, cheapest.points() < Rank.TEN.points() ? Advice.Reason.LEAD_LOW
                : Advice.Reason.LEAD_COSTLY);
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
        final var strongest = strongest(trumps, type);
        if (memory.isHighest(strongest)) {
            return strongest;
        }
        final var low = new ArrayList<Card>();
        for (final var card : trumps) {
            if (card.rank() != Rank.ACE && card.rank() != Rank.TEN) {
                low.add(card);
            }
        }
        return low.isEmpty() ? null : cheapest(low, type);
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
        for (final var card : open.isEmpty() ? memory.unseen() : open) {
            if (CardOrder.beats(card, best, type) && !memory.isVoid(view.declarer(), card)
                    && (mayLackSuit || CardOrder.follows(lead, card, type))) {
                return true;
            }
        }
        return false;
    }

    /**
     * The rules of thumb for a card into a led trick, without memory; also used by the playouts of
     * the strong player.
     *
     * @param safeFromDeclarer whether the trick stays with the partner if the declarer plays last;
     *     only looked at when the partner is ahead
     */
    static Advice followRule(final List<Card> playable, final List<Card> trick, final GameType type, final Seat leader,
            final Seat player, final Seat declarer, final boolean safeFromDeclarer) {
        final var winnerIndex = TrickRules.winnerIndex(trick, type);
        final var best = trick.get(winnerIndex);
        final var isDeclarer = player == declarer;
        final var partnerWinning = !isDeclarer && leader.after(winnerIndex) != declarer;
        final var lastToPlay = trick.size() == TrickRules.TRICK_SIZE - 1;
        if (partnerWinning) {
            if (!lastToPlay && !safeFromDeclarer) {
                return Advice.play(cheapestBelow(playable, best, type), Advice.Reason.PARTNER_AHEAD);
            }
            final var given = mostPoints(playable, type);
            return Advice.play(given, given.points() == 0 || given.isUnter() ? Advice.Reason.NOTHING_TO_SMEAR
                    : Advice.Reason.SMEAR);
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
            return Advice.play(cheapest(winners, type),
                    lastToPlay ? Advice.Reason.WIN_CHEAPLY : Advice.Reason.GO_AHEAD);
        }
        return Advice.play(cheapestBelow(playable, best, type), Advice.Reason.NOT_WORTH);
    }

    /** The cheapest card that leaves the trick to {@code best}, or the cheapest at all if every card beats it. */
    private static Card cheapestBelow(final List<Card> cards, final Card best, final GameType type) {
        final var below = new ArrayList<Card>();
        for (final var card : cards) {
            if (!CardOrder.beats(card, best, type)) {
                below.add(card);
            }
        }
        return cheapest(below.isEmpty() ? cards : below, type);
    }

    /**
     * The rules of thumb for a Null game; also used by the playouts of the strong player.
     *
     * @param openHand the declarer's cards if the player can see them (Ouvert), or an empty list
     */
    static Advice nullRule(final List<Card> playable, final List<Card> trick, final Seat leader, final Seat player,
            final Seat declarer, final List<Card> openHand) {
        final Comparator<Card> byStrength = Comparator.comparingInt(c -> CardOrder.strength(c, GameType.NULL));
        final var lowest = playable.stream().min(byStrength).orElseThrow(IllegalStateException::new);
        if (trick.isEmpty()) {
            final var forcing = playable.stream().filter(card -> forcesDeclarer(card, trick, openHand))
                    .min(byStrength);
            if (forcing.isPresent()) {
                return Advice.play(forcing.get(), Advice.Reason.NULL_OPPONENT_FORCE);
            }
            return Advice.play(lowest,
                    player == declarer ? Advice.Reason.NULL_LEAD_LOW : Advice.Reason.NULL_OPPONENT_LOW);
        }
        final var winnerIndex = TrickRules.winnerIndex(trick, GameType.NULL);
        final var best = trick.get(winnerIndex);
        if (player != declarer) {
            final var follows = CardOrder.follows(trick.get(0), lowest, GameType.NULL);
            if (follows && leader.after(winnerIndex) == declarer && !CardOrder.beats(lowest, best, GameType.NULL)) {
                return Advice.play(lowest, Advice.Reason.NULL_OPPONENT_STAY_BELOW);
            }
            final var declarerPlayed = trick.size() == 2 || leader == declarer;
            if (follows && !declarerPlayed) {
                if (openHand.isEmpty()) {
                    return Advice.play(lowest, Advice.Reason.NULL_OPPONENT_LOW);
                }
                if (forcesDeclarer(lowest, trick, openHand)) {
                    return Advice.play(lowest, Advice.Reason.NULL_OPPONENT_FORCE);
                }
            }
            return Advice.play(strongest(playable, GameType.NULL), Advice.Reason.NULL_OPPONENT_DISCARD);
        }
        Card safeHighest = null;
        for (final var card : playable) {
            if (!CardOrder.beats(card, best, GameType.NULL)
                    && (safeHighest == null || byStrength.compare(card, safeHighest) > 0)) {
                safeHighest = card;
            }
        }
        if (safeHighest != null) {
            return Advice.play(safeHighest, Advice.Reason.NULL_STAY_BELOW);
        }
        return Advice.play(lowest, Advice.Reason.NULL_CANNOT_STAY_BELOW);
    }

    /** Tells whether the declarer, whose cards lie open, has to go above the trick once {@code card} is played. */
    private static boolean forcesDeclarer(final Card card, final List<Card> trick, final List<Card> openHand) {
        final var played = new ArrayList<Card>(trick);
        played.add(card);
        final var best = played.get(TrickRules.winnerIndex(played, GameType.NULL));
        final var answers = TrickRules.playableCards(openHand, played, GameType.NULL);
        return !answers.isEmpty() && answers.stream().allMatch(answer -> CardOrder.beats(answer, best, GameType.NULL));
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

    /** The card that costs least: few points, plain before trump, weak before strong; an Unter is dearer. */
    static Card cheapest(final List<Card> cards, final GameType type) {
        return cards.stream().min(costOrder(type)).orElseThrow(IllegalStateException::new);
    }

    /** The card with the most points; an Unter only if there is nothing else. */
    private static Card mostPoints(final List<Card> cards, final GameType type) {
        return cards.stream().max(Comparator.comparingInt((Card c) -> c.isUnter() ? -1 : c.points())
                .thenComparing(costOrder(type).reversed())).orElseThrow(IllegalStateException::new);
    }

    static Card strongest(final List<Card> cards, final GameType type) {
        return cards.stream().max(Comparator.comparingInt(c -> CardOrder.strength(c, type)))
                .orElseThrow(IllegalStateException::new);
    }

    private static Comparator<Card> costOrder(final GameType type) {
        return Comparator.comparingInt((Card c) -> c.isUnter() ? UNTER_COST : c.points())
                .thenComparingInt(c -> CardOrder.isTrump(c, type) ? 1 : 0)
                .thenComparingInt(c -> CardOrder.strength(c, type));
    }
}
