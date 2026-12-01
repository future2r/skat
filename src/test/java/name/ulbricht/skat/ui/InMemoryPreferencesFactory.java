package name.ulbricht.skat.ui;

import java.util.prefs.Preferences;
import java.util.prefs.PreferencesFactory;

/**
 * A {@link PreferencesFactory} with in-memory preference trees, so that tests never touch the
 * real user preferences. The tests activate it with the system property
 * {@code java.util.prefs.PreferencesFactory} (see {@code test.jvm.options} in the POM).
 */
public final class InMemoryPreferencesFactory implements PreferencesFactory {

    private static Preferences userRoot = new InMemoryPreferences(null, "");
    private static Preferences systemRoot = new InMemoryPreferences(null, "");

    /** Creates the factory; called by {@link Preferences}. */
    public InMemoryPreferencesFactory() {
        // the trees are shared by all instances
    }

    @Override
    public Preferences userRoot() {
        return userRoot;
    }

    @Override
    public Preferences systemRoot() {
        return systemRoot;
    }

    /** Replaces both trees with fresh, empty ones; call before each test for isolation. */
    public static void reset() {
        userRoot = new InMemoryPreferences(null, "");
        systemRoot = new InMemoryPreferences(null, "");
    }
}
