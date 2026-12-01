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
        for (final var trick : view.tricks()) {
            memory.noteVoids(trick.cards(), trick.leader());
        }
        memory.noteVoids(view.currentTrick(), view.trickLeader());
        return memory;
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
     * Tells whether an opponent of {@code player} may still hold a trump: some trump is unseen and
     * not every opponent has shown to have none. In a hand game unseen trumps may also lie in the
     * skat, so only the opponents' voids settle it.
     */
    boolean opponentMayHoldTrump(final Seat player, final Seat declarer) {
        if (unseenTrumps() == 0) {
            return false;
        }
        for (final var seat : Seat.values()) {
            final var opponent = player == declarer ? seat != player : seat == declarer;
            if (opponent && !this.trumpVoids.contains(seat)) {
                return true;
            }
        }
        return false;
    }

    /** Counts the unseen trumps. */
    int unseenTrumps() {
        var count = 0;
        for (final var card : this.unseen) {
            if (CardOrder.isTrump(card, this.type)) {
                count++;
            }
        }
        return count;
    }

    /** Tells whether no unseen card of the same group beats {@code card}. */
    boolean isHighest(final Card card) {
        for (final var other : this.unseen) {
            if (CardOrder.follows(card, other, this.type) && CardOrder.beats(other, card, this.type)) {
                return false;
            }
        }
        return true;
    }
}
