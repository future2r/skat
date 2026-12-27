package name.ulbricht.skat.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;

import name.ulbricht.skat.engine.PlayerView;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Deal;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.Seat;
import name.ulbricht.skat.rules.CardOrder;

/**
 * Deals the cards a player has not seen to the other hands and the skat at random, in a way
 * that fits everything seen so far: hand sizes, open cards, and suits a player could not follow.
 * As the declarer usually holds many trumps, opponents put unseen trumps there more often.
 */
final class Sampler {

    /** One possible distribution of all cards. */
    static final class World {
        private final Map<Seat, List<Card>> hands;
        private final List<Card> skat;

        World(final Map<Seat, List<Card>> hands, final List<Card> skat) {
            this.hands = hands;
            this.skat = skat;
        }

        List<Card> hand(final Seat seat) {
            return this.hands.get(seat);
        }

        List<Card> skat() {
            return this.skat;
        }
    }

    private static final int ATTEMPTS = 30;
    private static final int DECLARER_TRUMP_WEIGHT = 3;
    /** The place of the skat in the weights, after the seats. */
    private static final int SKAT_PLACE = Seat.values().length;
    private static final int NO_PLACE = -1;

    private final Seat me;
    private final Seat declarer;
    private final GameType type;
    private final CardMemory memory;
    private final Map<Seat, List<Card>> fixed = new EnumMap<>(Seat.class);
    private final Map<Seat, Integer> capacity = new EnumMap<>(Seat.class);
    private final List<Card> knownSkat;
    private final int skatCapacity;

    Sampler(final PlayerView view) {
        this.me = view.seat();
        this.declarer = view.declarer();
        this.type = view.declaration().type();
        this.memory = CardMemory.of(view);
        this.knownSkat = view.knownSkat();
        this.skatCapacity = this.knownSkat.isEmpty() ? Deal.SKAT_SIZE : 0;
        final var open = view.openHand();
        for (final var seat : Seat.values()) {
            final var cards = new ArrayList<Card>();
            if (seat == this.me) {
                cards.addAll(view.hand());
            } else if (seat == this.declarer) {
                cards.addAll(open);
            }
            this.fixed.put(seat, cards);
            this.capacity.put(seat, view.handSize(seat) - cards.size());
        }
    }

    /** Returns a random distribution that fits all observations, or {@code null} if none was found. */
    World sample(final Random random) {
        for (var attempt = 0; attempt < ATTEMPTS; attempt++) {
            final var world = tryOnce(random);
            if (world != null) {
                return world;
            }
        }
        return null;
    }

    private World tryOnce(final Random random) {
        final var hands = new EnumMap<Seat, List<Card>>(Seat.class);
        final var free = new EnumMap<Seat, Integer>(this.capacity);
        for (final var seat : Seat.values()) {
            hands.put(seat, new ArrayList<>(this.fixed.get(seat)));
        }
        final var skat = new ArrayList<Card>(this.knownSkat);
        var skatFree = this.skatCapacity;
        final var cards = new ArrayList<Card>(this.memory.unseen());
        Collections.shuffle(cards, random);
        // Cards that fit into few places go first, so they do not end up without a place.
        cards.sort((a, b) -> Integer.compare(places(a), places(b)));
        for (final var card : cards) {
            final var place = drawPlace(weights(card, free, skatFree), random);
            if (place == NO_PLACE) {
                return null;
            }
            if (place == SKAT_PLACE) {
                skat.add(card);
                skatFree--;
            } else {
                final var seat = Seat.values()[place];
                hands.get(seat).add(card);
                free.put(seat, free.get(seat) - 1);
            }
        }
        return new World(hands, skat);
    }

    /** How likely a card goes to each seat and, at {@link #SKAT_PLACE}, to the skat; 0 where it does not fit. */
    private int[] weights(final Card card, final Map<Seat, Integer> free, final int skatFree) {
        final var weights = new int[SKAT_PLACE + 1];
        for (final var seat : Seat.values()) {
            if (seat != this.me && free.get(seat) > 0 && !this.memory.isVoid(seat, card)) {
                final var likely = seat == this.declarer && CardOrder.isTrump(card, this.type);
                weights[seat.ordinal()] = free.get(seat) * (likely ? DECLARER_TRUMP_WEIGHT : 1);
            }
        }
        weights[SKAT_PLACE] = skatFree;
        return weights;
    }

    /** Draws an index with a probability in proportion to its weight, or {@link #NO_PLACE} if all are 0. */
    private static int drawPlace(final int[] weights, final Random random) {
        final var total = IntStream.of(weights).sum();
        if (total == 0) {
            return NO_PLACE;
        }
        var pick = random.nextInt(total);
        var place = 0;
        while (pick >= weights[place]) {
            pick -= weights[place];
            place++;
        }
        return place;
    }

    /** Counts the hands and the skat a card fits into. */
    private int places(final Card card) {
        var places = this.skatCapacity > 0 ? 1 : 0;
        for (final var seat : Seat.values()) {
            if (seat != this.me && this.capacity.get(seat) > 0 && !this.memory.isVoid(seat, card)) {
                places++;
            }
        }
        return places;
    }
}
