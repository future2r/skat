package name.ulbricht.skat.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import name.ulbricht.skat.ai.Strength;

class SettingsTest {

    private Preferences node;

    @BeforeEach
    void resetPreferences() {
        InMemoryPreferencesFactory.reset();
        this.node = new InMemoryPreferencesFactory().userRoot().node(Settings.NODE);
    }

    @Test
    void testsUseTheInMemoryPreferences() {
        assertInstanceOf(InMemoryPreferences.class, Preferences.userRoot());
    }

    @Test
    void soundIsOnByDefaultAndTheChoiceSurvivesARestart() {
        final var settings = new Settings(this.node);
        assertTrue(settings.isSoundOn());
        settings.setSoundOn(false);
        assertFalse(new Settings(this.node).isSoundOn());
        assertEquals("false", this.node.get("sound", null));
    }

    @Test
    void altenburgDeckIsTheDefaultAndTheChoiceSurvivesARestart() {
        assertEquals(CardDeck.ALTENBURG, new Settings(this.node).deck());
        new Settings(this.node).setDeck(CardDeck.FRENCH);
        assertEquals(CardDeck.FRENCH, new Settings(this.node).deck());
    }

    @Test
    void normalStrengthIsTheDefaultAndUnknownValuesFallBackToIt() {
        assertEquals(Strength.NORMAL, new Settings(this.node).strength());
        new Settings(this.node).setStrength(Strength.STRONG);
        assertEquals(Strength.STRONG, new Settings(this.node).strength());
        this.node.put("strength", "UNKNOWN");
        assertEquals(Strength.NORMAL, new Settings(this.node).strength());
    }

    @Test
    void unknownSoundAndDeckValuesFallBackToTheDefaults() {
        this.node.put("sound", "UNKNOWN");
        this.node.put("deck", "UNKNOWN");
        assertTrue(new Settings(this.node).isSoundOn());
        assertEquals(CardDeck.ALTENBURG, new Settings(this.node).deck());
    }

    @Test
    void userSettingsUseTheSkatNode() {
        assertInstanceOf(InMemoryPreferences.class, Preferences.userRoot());
        Settings.forUser().setDeck(CardDeck.CLEAR);
        assertEquals("CLEAR", Preferences.userRoot().node("name/ulbricht/skat").get("deck", null));
    }

    /** The Windows registry ignores a value it cannot write, so it never comes back from the node. */
    @Test
    void choicesThatCannotBeStoredLastUntilTheProgramEnds() {
        final var settings = new Settings(new InMemoryPreferences(null, "") {
            @Override
            protected void putSpi(final String key, final String value) {
                // not writable
            }

            @Override
            public void flush() throws BackingStoreException {
                throw new BackingStoreException("Not writable");
            }
        });
        settings.setSoundOn(false);
        settings.setStrength(Strength.STRONG);
        settings.setDeck(CardDeck.FRENCH);
        assertFalse(settings.isSoundOn());
        assertEquals(Strength.STRONG, settings.strength());
        assertEquals(CardDeck.FRENCH, settings.deck());
    }
}
