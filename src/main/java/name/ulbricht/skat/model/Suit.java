package name.ulbricht.skat.model;

/**
 * The four suits of the German-suited deck, declared from highest to lowest.
 *
 * <p>The order matters for Skat: it ranks the Unter among each other (the Unter of acorns is the
 * highest trump) and the suit games by their base value.
 */
public enum Suit {
    /** Acorns ("Eichel"). */
    ACORNS,
    /** Leaves ("Grün"). */
    LEAVES,
    /** Hearts ("Rot"). */
    HEARTS,
    /** Bells ("Schellen"). */
    BELLS
}
