package name.ulbricht.skat.ui;

import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;

/**
 * The additional announcements chosen under "Weitere Ansagen": Schneider, Schwarz and Ouvert.
 *
 * <p>Schwarz includes Schneider; Ouvert in a suit game or Grand includes Schneider and Schwarz.
 * Schneider and Schwarz can only be announced in hand games; Null ouvert is always possible.
 */
final class Announcements {

    /** Also on whenever {@link #schwarz} is on. */
    private boolean schneider;
    private boolean schwarz;
    private boolean ouvert;

    boolean isSchneider() {
        return this.schneider;
    }

    boolean isSchwarz() {
        return this.schwarz;
    }

    boolean isOuvert() {
        return this.ouvert;
    }

    boolean isAny() {
        return this.schneider || this.ouvert;
    }

    /** Switches Schneider; switching it off also switches off Schwarz, which includes it. */
    void toggleSchneider() {
        this.schneider = !this.schneider;
        if (!this.schneider) {
            this.schwarz = false;
        }
    }

    /** Switches Schwarz; switching it on also switches on Schneider. */
    void toggleSchwarz() {
        this.schwarz = !this.schwarz;
        if (this.schwarz) {
            this.schneider = true;
        }
    }

    void toggleOuvert() {
        this.ouvert = !this.ouvert;
    }

    void reset() {
        this.schneider = false;
        this.schwarz = false;
        this.ouvert = false;
    }

    /**
     * Returns the declaration of a game type with the chosen announcements.
     *
     * @param type the game type
     * @param hand whether the declarer plays hand
     * @return the declaration, or {@code null} if the announcements are not allowed for this game
     */
    Declaration declaration(final GameType type, final boolean hand) {
        final var plain = hand ? Declaration.hand(type) : Declaration.of(type);
        if (type == GameType.NULL) {
            return this.ouvert ? plain.withOuvert() : plain;
        }
        if (!isAny()) {
            return plain;
        }
        if (!hand) {
            return null;
        }
        if (this.ouvert) {
            return plain.withOuvert();
        }
        return this.schwarz ? plain.withSchwarz() : plain.withSchneider();
    }
}
