package name.ulbricht.skat.engine;

import java.util.List;

import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Seat;

/**
 * A collected trick: its cards in playing order, who led and who won it.
 */
public final class CompletedTrick {

    private final List<Card> cards;
    private final Seat leader;
    private final Seat winner;

    CompletedTrick(final List<Card> cards, final Seat leader, final Seat winner) {
        this.cards = List.copyOf(cards);
        this.leader = leader;
        this.winner = winner;
    }

    /**
     * Returns the cards in playing order.
     *
     * @return an unmodifiable list of three cards
     */
    public List<Card> cards() {
        return this.cards;
    }

    /**
     * Returns the seat that led the trick.
     *
     * @return the leader
     */
    public Seat leader() {
        return this.leader;
    }

    /**
     * Returns the seat that won the trick.
     *
     * @return the winner
     */
    public Seat winner() {
        return this.winner;
    }

    /**
     * Returns the seat that played the card at a position.
     *
     * @param index the position in playing order
     * @return the seat
     */
    public Seat playerOf(final int index) {
        return this.leader.after(index);
    }

    /**
     * Returns the card points in this trick.
     *
     * @return the points
     */
    public int points() {
        return Card.totalPoints(this.cards);
    }
}
