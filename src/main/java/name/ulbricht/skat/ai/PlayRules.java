package name.ulbricht.skat.ai;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.rules.CardOrder;

/**
 * The rules of thumb for a card into a led trick of a suit game or Grand, without memory, and the
 * choice of cards by cost or strength they are built on. Used by {@link SimplePlayer} and by the
 * playouts of the strong player.
 */
final class PlayRules {

    /** Points that make a trick worth a strong card. */
    private static final int TRICK_WORTH_WINNING = 10;
    /** An Unter is kept rather than a king (4 points), but goes before a ten. */
    private static final int UNTER_COST = 5;

    private PlayRules() {
    }

    /**
     * Chooses a card for a player who does not lead.
     *
     * @param safeFromDeclarer whether the trick stays with the partner if the declarer plays last;
     *     only looked at when the partner is ahead
     */
    static Advice follow(final PlaySituation situation, final boolean safeFromDeclarer) {
        final var partnerAhead = !situation.isDeclarer() && !situation.isDeclarerAhead();
        if (partnerAhead) {
            return supportPartner(situation, situation.isLastToPlay() || safeFromDeclarer);
        }
        final var playable = situation.playable();
        final var type = situation.type();
        final var best = situation.bestCard();
        final var winners = select(playable, card -> CardOrder.beats(card, best, type));
        if (winners.isEmpty()) {
            return Advice.play(cheapest(playable, type), Advice.Reason.CANNOT_WIN);
        }
        if (situation.isLastToPlay()) {
            return Advice.play(cheapest(winners, type), Advice.Reason.WIN_CHEAPLY);
        }
        if (situation.isDeclarer() || Card.totalPoints(situation.trick()) >= TRICK_WORTH_WINNING) {
            return Advice.play(cheapest(winners, type), Advice.Reason.GO_AHEAD);
        }
        return Advice.play(cheapestBelow(playable, best, type), Advice.Reason.NOT_WORTH);
    }

    /** The partner is ahead: a safe trick gets many points, any other one little. */
    private static Advice supportPartner(final PlaySituation situation, final boolean safe) {
        final var playable = situation.playable();
        final var type = situation.type();
        if (!safe) {
            return Advice.play(cheapestBelow(playable, situation.bestCard(), type), Advice.Reason.PARTNER_AHEAD);
        }
        final var given = mostPoints(playable, type);
        final var nothingToSpare = given.points() == 0 || given.isUnter();
        return Advice.play(given, nothingToSpare ? Advice.Reason.NOTHING_TO_SMEAR : Advice.Reason.SMEAR);
    }

    /** The cheapest card that leaves the trick to {@code best}, or the cheapest at all if every card beats it. */
    private static Card cheapestBelow(final List<Card> cards, final Card best, final GameType type) {
        final var below = select(cards, card -> !CardOrder.beats(card, best, type));
        return cheapest(below.isEmpty() ? cards : below, type);
    }

    static List<Card> trumps(final List<Card> cards, final GameType type) {
        return select(cards, card -> CardOrder.isTrump(card, type));
    }

    static List<Card> plainCards(final List<Card> cards, final GameType type) {
        return select(cards, card -> !CardOrder.isTrump(card, type));
    }

    static List<Card> select(final List<Card> cards, final Predicate<Card> condition) {
        final var result = new ArrayList<Card>();
        for (final var card : cards) {
            if (condition.test(card)) {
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
        return cards.stream().max(strengthOrder(type)).orElseThrow(IllegalStateException::new);
    }

    static Card weakest(final List<Card> cards, final GameType type) {
        return cards.stream().min(strengthOrder(type)).orElseThrow(IllegalStateException::new);
    }

    private static Comparator<Card> strengthOrder(final GameType type) {
        return Comparator.comparingInt(c -> CardOrder.strength(c, type));
    }

    private static Comparator<Card> costOrder(final GameType type) {
        return Comparator.comparingInt((Card c) -> c.isUnter() ? UNTER_COST : c.points())
                .thenComparingInt(c -> CardOrder.isTrump(c, type) ? 1 : 0)
                .thenComparingInt(c -> CardOrder.strength(c, type));
    }
}
