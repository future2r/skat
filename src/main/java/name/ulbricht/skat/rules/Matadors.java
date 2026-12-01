package name.ulbricht.skat.rules;

import java.util.Collection;

import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.GameType;

/**
 * The matadors ("Spitzen") of a declarer: the unbroken run of top trumps the declarer holds
 * ("mit") or lacks ("ohne"), counted over hand and skat.
 */
public final class Matadors {

    private final boolean with;
    private final int count;

    private Matadors(final boolean with, final int count) {
        this.with = with;
        this.count = count;
    }

    /**
     * Counts the matadors.
     *
     * @param declarerCards the declarer's twelve cards (hand plus skat)
     * @param type a suit game or Grand
     * @return the matadors
     * @throws IllegalArgumentException for Null games, which have no matadors
     */
    public static Matadors of(final Collection<Card> declarerCards, final GameType type) {
        if (!type.hasTrump()) {
            throw new IllegalArgumentException("Null games have no matadors");
        }
        final var trumps = CardOrder.trumpsDescending(type);
        final var with = declarerCards.contains(trumps.get(0));
        var count = 0;
        for (final var trump : trumps) {
            if (declarerCards.contains(trump) != with) {
                break;
            }
            count++;
        }
        return new Matadors(with, count);
    }

    /**
     * Tells whether the declarer holds the highest trump.
     *
     * @return {@code true} for "mit", {@code false} for "ohne"
     */
    public boolean isWith() {
        return this.with;
    }

    /**
     * Returns the length of the run of held or missing top trumps.
     *
     * @return the number of matadors (at least 1)
     */
    public int count() {
        return this.count;
    }

    @Override
    public String toString() {
        return (this.with ? "with " : "without ") + this.count;
    }
}
