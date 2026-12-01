package name.ulbricht.skat.ui;

import java.util.HashMap;
import java.util.Map;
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
    private final Map<String, String> memory = new HashMap<>();

    /**
     * Creates settings stored in {@code node}.
     *
     * @param node the preferences node, or {@code null} for settings that live only in memory
     */
    Settings(final Preferences node) {
        this.node = node;
    }

    /** Settings of the current user, in the preferences node {@value #NODE}. */
    static Settings forUser() {
        return new Settings(Preferences.userRoot().node(NODE));
    }

    /** Settings that live only in memory, e.g. for screenshots. */
    static Settings inMemory() {
        return new Settings(null);
    }

    boolean isSoundOn() {
        return Boolean.parseBoolean(get(SOUND, "true"));
    }

    void setSoundOn(final boolean on) {
        put(SOUND, String.valueOf(on));
    }

    /** The computer players' strength; "Normal" unless chosen otherwise. */
    Strength strength() {
        final var name = get(STRENGTH, Strength.NORMAL.name());
        for (final var strength : Strength.values()) {
            if (strength.name().equals(name)) {
                return strength;
            }
        }
        return Strength.NORMAL;
    }

    void setStrength(final Strength strength) {
        put(STRENGTH, strength.name());
    }

    /** The card deck; the Altenburg deck unless chosen otherwise. */
    CardDeck deck() {
        final var name = get(DECK, CardDeck.ALTENBURG.name());
        for (final var deck : CardDeck.values()) {
            if (deck.name().equals(name)) {
                return deck;
            }
        }
        return CardDeck.ALTENBURG;
    }

    void setDeck(final CardDeck deck) {
        put(DECK, deck.name());
    }

    /** Writes the settings to the backing store; returns {@code false} if that was not possible. */
    boolean save() {
        if (this.node == null) {
            return false;
        }
        try {
            this.node.flush();
            return true;
        } catch (final BackingStoreException e) {
            return false;
        }
    }

    private String get(final String key, final String defaultValue) {
        return this.node != null ? this.node.get(key, defaultValue) : this.memory.getOrDefault(key, defaultValue);
    }

    private void put(final String key, final String value) {
        if (this.node == null) {
            this.memory.put(key, value);
        } else {
            this.node.put(key, value);
            save();
        }
    }
}
