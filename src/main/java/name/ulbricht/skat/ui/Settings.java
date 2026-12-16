package name.ulbricht.skat.ui;

import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import name.ulbricht.skat.ai.Strength;

/**
 * The player's settings, kept with {@link Preferences} (on Windows in the registry of the current
 * user) so they survive a restart. If they cannot be written, the choices only last until the
 * program ends.
 */
final class Settings {

    /** The preferences node of the current user. */
    static final String NODE = "name/ulbricht/skat";

    private static final String SOUND = "sound";
    private static final String STRENGTH = "strength";
    private static final String DECK = "deck";

    private final Preferences node;
    private boolean soundOn;
    private Strength strength;
    private CardDeck deck;

    /** Reads the settings stored in {@code node}; later changes are stored there as well. */
    Settings(final Preferences node) {
        this.node = node;
        this.soundOn = !"false".equals(node.get(SOUND, "true"));
        this.strength = read(STRENGTH, Strength.values(), Strength.NORMAL);
        this.deck = read(DECK, CardDeck.values(), CardDeck.ALTENBURG);
    }

    /** Settings of the current user, in the preferences node {@value #NODE}. */
    static Settings forUser() {
        return new Settings(Preferences.userRoot().node(NODE));
    }

    /** Tells whether the sound is on; it is unless switched off. */
    boolean isSoundOn() {
        return this.soundOn;
    }

    void setSoundOn(final boolean on) {
        this.soundOn = on;
        write(SOUND, String.valueOf(on));
    }

    /** The computer players' strength; "Normal" unless chosen otherwise. */
    Strength strength() {
        return this.strength;
    }

    void setStrength(final Strength newStrength) {
        this.strength = newStrength;
        write(STRENGTH, newStrength.name());
    }

    /** The card deck; the Altenburg deck unless chosen otherwise. */
    CardDeck deck() {
        return this.deck;
    }

    void setDeck(final CardDeck newDeck) {
        this.deck = newDeck;
        write(DECK, newDeck.name());
    }

    /** Reads the stored constant; a missing or unknown one counts as {@code fallback}. */
    private <E extends Enum<E>> E read(final String key, final E[] constants, final E fallback) {
        final var name = this.node.get(key, fallback.name());
        for (final var constant : constants) {
            if (constant.name().equals(name)) {
                return constant;
            }
        }
        return fallback;
    }

    private void write(final String key, final String value) {
        this.node.put(key, value);
        try {
            this.node.flush();
        } catch (final BackingStoreException e) {
            // The choice then lasts until the program ends.
        }
    }
}
