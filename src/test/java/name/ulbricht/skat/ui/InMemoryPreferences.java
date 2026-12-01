package name.ulbricht.skat.ui;

import java.util.HashMap;
import java.util.Map;
import java.util.prefs.AbstractPreferences;

/**
 * A {@link java.util.prefs.Preferences} node that lives only in memory, for tests.
 */
public final class InMemoryPreferences extends AbstractPreferences {

    private final Map<String, String> store = new HashMap<>();
    private final Map<String, InMemoryPreferences> children = new HashMap<>();

    /**
     * Creates a node.
     *
     * @param parent the parent node, or {@code null} for a root node
     * @param name the name of this node
     */
    public InMemoryPreferences(final AbstractPreferences parent, final String name) {
        super(parent, name);
    }

    @Override
    protected void putSpi(final String key, final String value) {
        this.store.put(key, value);
    }

    @Override
    protected String getSpi(final String key) {
        return this.store.get(key);
    }

    @Override
    protected void removeSpi(final String key) {
        this.store.remove(key);
    }

    @Override
    protected String[] keysSpi() {
        return this.store.keySet().toArray(new String[0]);
    }

    @Override
    protected String[] childrenNamesSpi() {
        return this.children.keySet().toArray(new String[0]);
    }

    @Override
    protected AbstractPreferences childSpi(final String name) {
        return this.children.computeIfAbsent(name, n -> new InMemoryPreferences(this, n));
    }

    @Override
    protected void removeNodeSpi() {
        this.store.clear();
        this.children.clear();
        // detach from the parent, so that a later node(name) creates a fresh node
        if (parent() instanceof InMemoryPreferences) {
            ((InMemoryPreferences) parent()).children.remove(name());
        }
    }

    @Override
    protected void flushSpi() {
        // nothing to write
    }

    @Override
    protected void syncSpi() {
        // nothing to read
    }
}
