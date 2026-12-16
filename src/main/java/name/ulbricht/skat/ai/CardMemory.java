package name.ulbricht.skat.ai;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import name.ulbricht.skat.engine.PlayerView;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.Seat;
import name.ulbricht.skat.model.Suit;
import name.ulbricht.skat.rules.CardOrder;

/**
 * What a careful player remembers during the play: which cards are still unseen, and who could
 * not follow a suit or trump. Built from a {@link PlayerView} only.
 */
final class CardMemory {

    private final GameType type;
    private final List<Card> unseen = new ArrayList<>();
    /** The unseen cards and the declarer's open cards: everything the others may still play. */
    private final List<Card> outstanding = new ArrayList<>();
    private final Map<Seat, Set<Suit>> suitVoids = new EnumMap<>(Seat.class);
    private final Set<Seat> trumpVoids = EnumSet.noneOf(Seat.class);

    private CardMemory(final GameType type) {
        this.type = type;
        for (final var seat : Seat.values()) {
            this.suitVoids.put(seat, EnumSet.noneOf(Suit.class));
        }
    }

    /** Remembers everything the player of the view has seen so far. */
    static CardMemory of(final PlayerView view) {
        final var memory = new CardMemory(view.declaration().type());
        final var seen = new HashSet<Card>(view.hand());
        seen.addAll(view.playedCards());
        seen.addAll(view.knownSkat());
        seen.addAll(view.openHand());
        for (final var card : Card.all()) {
            if (!seen.contains(card)) {
                memory.unseen.add(card);
            }
        }
        memory.outstanding.addAll(memory.unseen);
        memory.outstanding.addAll(view.openHand());
        if (!view.openHand().isEmpty()) {
            memory.noteOpenHand(view.declarer(), view.openHand());
        }
        for (final var trick : view.tricks()) {
            memory.noteVoids(trick.cards(), trick.leader());
        }
        memory.noteVoids(view.currentTrick(), view.trickLeader());
        return memory;
    }

    /** Open cards show at once which suits the declarer does not hold. */
    private void noteOpenHand(final Seat declarer, final List<Card> openHand) {
        final var suits = this.suitVoids.get(declarer);
        suits.addAll(EnumSet.allOf(Suit.class));
        this.trumpVoids.add(declarer);
        for (final var card : openHand) {
            if (CardOrder.isTrump(card, this.type)) {
                this.trumpVoids.remove(declarer);
            } else {
                suits.remove(card.suit());
            }
        }
    }

    private void noteVoids(final List<Card> trick, final Seat leader) {
        if (trick.isEmpty()) {
            return;
        }
        final var lead = trick.get(0);
        var seat = leader;
        for (var i = 1; i < trick.size(); i++) {
            seat = seat.next();
            if (!CardOrder.follows(lead, trick.get(i), this.type)) {
                if (CardOrder.isTrump(lead, this.type)) {
                    this.trumpVoids.add(seat);
                } else {
                    this.suitVoids.get(seat).add(lead.suit());
                }
            }
        }
    }

    /** The cards this player has not seen: in the other hands or in an unknown skat. */
    List<Card> unseen() {
        return this.unseen;
    }

    /** Tells whether a seat has shown that it holds no card of the group of {@code card}. */
    boolean isVoid(final Seat seat, final Card card) {
        if (CardOrder.isTrump(card, this.type)) {
            return this.trumpVoids.contains(seat);
        }
        return this.suitVoids.get(seat).contains(card.suit());
    }

    /** Tells whether a seat has shown that it holds no trump. */
    boolean isTrumpVoid(final Seat seat) {
        return this.trumpVoids.contains(seat);
    }

    /**
     * Tells whether an opponent of the declarer may still hold a trump: some trump is outstanding and
     * not every opponent has shown to have none. In a hand game unseen trumps may also lie in the
     * skat, so only the opponents' voids settle it.
     */
    boolean opponentMayHoldTrump(final Seat declarer) {
        if (outstandingTrumps() == 0) {
            return false;
        }
        for (final var seat : Seat.values()) {
            if (seat != declarer && !this.trumpVoids.contains(seat)) {
                return true;
            }
        }
        return false;
    }

    /** Counts the trumps that are unseen or in the declarer's open hand. */
    int outstandingTrumps() {
        var count = 0;
        for (final var card : this.outstanding) {
            if (CardOrder.isTrump(card, this.type)) {
                count++;
            }
        }
        return count;
    }

    /** Tells whether no card of the same group that is still to come beats {@code card}. */
    boolean isHighest(final Card card) {
        for (final var other : this.outstanding) {
            if (CardOrder.follows(card, other, this.type) && CardOrder.beats(other, card, this.type)) {
                return false;
            }
        }
        return true;
    }
}
