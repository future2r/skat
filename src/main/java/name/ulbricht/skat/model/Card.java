package name.ulbricht.skat.model;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * One of the 32 cards of a Skat deck.
 *
 * <p>Instances are cached and obtained via {@link #of(Suit, Rank)}, so two cards are equal
 * exactly when they are the same instance.
 */
public final class Card {

    private static final Map<Suit, Map<Rank, Card>> CACHE = new EnumMap<>(Suit.class);
    private static final List<Card> ALL;

    static {
        final var all = new ArrayList<Card>();
        for (final var suit : Suit.values()) {
            final var bySuit = new EnumMap<Rank, Card>(Rank.class);
            for (final var rank : Rank.values()) {
                final var card = new Card(suit, rank);
                bySuit.put(rank, card);
                all.add(card);
            }
            CACHE.put(suit, bySuit);
        }
        ALL = List.copyOf(all);
    }

    private final Suit suit;
    private final Rank rank;

    private Card(final Suit suit, final Rank rank) {
        this.suit = suit;
        this.rank = rank;
    }

    /**
     * Returns the card with the given suit and rank.
     *
     * @param suit the suit
     * @param rank the rank
     * @return the cached card instance
     */
    public static Card of(final Suit suit, final Rank rank) {
        return CACHE.get(suit).get(rank);
    }

    /**
     * Returns all 32 cards, grouped by suit in declaration order.
     *
     * @return an unmodifiable list of all cards
     */
    public static List<Card> all() {
        return ALL;
    }

    /**
     * Returns the suit printed on the card.
     *
     * @return the suit
     */
    public Suit suit() {
        return this.suit;
    }

    /**
     * Returns the rank of the card.
     *
     * @return the rank
     */
    public Rank rank() {
        return this.rank;
    }

    /**
     * Returns the card points ("Augen").
     *
     * @return the points (0 to 11)
     */
    public int points() {
        return this.rank.points();
    }

    /**
     * Tells whether this card is an Unter.
     *
     * @return {@code true} for the four Unter
     */
    public boolean isUnter() {
        return this.rank == Rank.UNTER;
    }

    /**
     * Sums the card points of the given cards.
     *
     * @param cards the cards to count
     * @return the total points
     */
    public static int totalPoints(final Iterable<Card> cards) {
        var sum = 0;
        for (final var card : cards) {
            sum += card.points();
        }
        return sum;
    }

    @Override
    public String toString() {
        return this.suit + "_" + this.rank;
    }
}
