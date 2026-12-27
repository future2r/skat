package name.ulbricht.skat.model;

/**
 * The game announced by the declarer: game type plus the optional announcements.
 *
 * <p>The constructor enforces the official combinations:
 * <ul>
 *   <li>Schneider and Schwarz can only be announced in hand games, never in Null.</li>
 *   <li>Announcing Schwarz includes announcing Schneider.</li>
 *   <li>Ouvert suit and Grand games are always hand games with Schwarz announced.</li>
 * </ul>
 */
public final class Declaration {

    private final GameType type;
    private final boolean hand;
    private final boolean schneiderAnnounced;
    private final boolean schwarzAnnounced;
    private final boolean ouvert;

    /**
     * Creates a declaration and validates the combination of announcements.
     *
     * @param type the game type
     * @param hand whether the game is played without taking up the skat
     * @param schneiderAnnounced whether Schneider is announced
     * @param schwarzAnnounced whether Schwarz is announced
     * @param ouvert whether the declarer plays with open cards
     * @throws IllegalArgumentException if the combination is not allowed
     */
    public Declaration(final GameType type, final boolean hand, final boolean schneiderAnnounced,
            final boolean schwarzAnnounced, final boolean ouvert) {
        if (type == null) {
            throw new IllegalArgumentException("Game type is required");
        }
        if (type == GameType.NULL && (schneiderAnnounced || schwarzAnnounced)) {
            throw new IllegalArgumentException("Null games have no Schneider or Schwarz announcements");
        }
        if ((schneiderAnnounced || schwarzAnnounced) && !hand) {
            throw new IllegalArgumentException("Announcements require a hand game");
        }
        if (schwarzAnnounced && !schneiderAnnounced) {
            throw new IllegalArgumentException("Announcing Schwarz includes announcing Schneider");
        }
        if (ouvert && type != GameType.NULL && !schwarzAnnounced) {
            throw new IllegalArgumentException("Ouvert suit and Grand games require Schwarz announced");
        }
        this.type = type;
        this.hand = hand;
        this.schneiderAnnounced = schneiderAnnounced;
        this.schwarzAnnounced = schwarzAnnounced;
        this.ouvert = ouvert;
    }

    /**
     * Creates a plain declaration after taking up the skat.
     *
     * @param type the game type
     * @return a declaration without any announcement
     */
    public static Declaration of(final GameType type) {
        return new Declaration(type, false, false, false, false);
    }

    /**
     * Creates a hand declaration without further announcements.
     *
     * @param type the game type
     * @return a hand declaration
     */
    public static Declaration hand(final GameType type) {
        return new Declaration(type, true, false, false, false);
    }

    /**
     * Returns this hand game with Schneider announced.
     *
     * @return the declaration with the announcement
     * @throws IllegalArgumentException if this is no hand game or a Null game
     */
    public Declaration withSchneider() {
        return new Declaration(this.type, this.hand, true, this.schwarzAnnounced, this.ouvert);
    }

    /**
     * Returns this hand game with Schwarz and therefore also Schneider announced.
     *
     * @return the declaration with the announcement
     * @throws IllegalArgumentException if this is no hand game or a Null game
     */
    public Declaration withSchwarz() {
        return new Declaration(this.type, this.hand, true, true, this.ouvert);
    }

    /**
     * Returns this game with open cards; in a suit game or Grand this includes announcing Schneider and Schwarz.
     *
     * @return the declaration with the announcement
     * @throws IllegalArgumentException if this is a suit game or Grand, but no hand game
     */
    public Declaration withOuvert() {
        final var allTricks = this.type != GameType.NULL;
        return new Declaration(this.type, this.hand, allTricks, allTricks, true);
    }

    /**
     * Returns the game type.
     *
     * @return the game type
     */
    public GameType type() {
        return this.type;
    }

    /**
     * Tells whether the game is played without taking up the skat.
     *
     * @return {@code true} for hand games
     */
    public boolean isHand() {
        return this.hand;
    }

    /**
     * Tells whether Schneider was announced.
     *
     * @return {@code true} if announced
     */
    public boolean isSchneiderAnnounced() {
        return this.schneiderAnnounced;
    }

    /**
     * Tells whether Schwarz was announced.
     *
     * @return {@code true} if announced
     */
    public boolean isSchwarzAnnounced() {
        return this.schwarzAnnounced;
    }

    /**
     * Tells whether the declarer plays with open cards.
     *
     * @return {@code true} for ouvert games
     */
    public boolean isOuvert() {
        return this.ouvert;
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Declaration)) {
            return false;
        }
        final var that = (Declaration) other;
        return this.type == that.type && this.hand == that.hand && this.schneiderAnnounced == that.schneiderAnnounced
                && this.schwarzAnnounced == that.schwarzAnnounced && this.ouvert == that.ouvert;
    }

    @Override
    public int hashCode() {
        var result = this.type.hashCode();
        result = 31 * result + Boolean.hashCode(this.hand);
        result = 31 * result + Boolean.hashCode(this.schneiderAnnounced);
        result = 31 * result + Boolean.hashCode(this.schwarzAnnounced);
        return 31 * result + Boolean.hashCode(this.ouvert);
    }

    @Override
    public String toString() {
        return this.type + (this.hand ? " hand" : "") + (this.schneiderAnnounced ? " schneider" : "")
                + (this.schwarzAnnounced ? " schwarz" : "") + (this.ouvert ? " ouvert" : "");
    }
}
