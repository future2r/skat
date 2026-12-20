package name.ulbricht.skat.ui;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * The facts shown in the window "Über Skat": the program version and the Java, JavaFX and operating system it
 * runs on. A value that is not known is an empty string.
 *
 * <p>The version comes from {@value #VERSION_RESOURCE}, into which Maven writes the project version while
 * copying the resources. This works the same in the tests, {@code exec:exec} and the JAR of
 * the Windows package, on the class path as well as on the module path.
 */
final class AboutInfo {

    /** The resource with the key {@code version}, filled in by Maven resource filtering. */
    static final String VERSION_RESOURCE = "/name/ulbricht/skat/version.properties";

    private final String version;
    private final String java;
    private final String javaFx;
    private final String operatingSystem;

    private AboutInfo(final String version, final String java, final String javaFx, final String operatingSystem) {
        this.version = version;
        this.java = java;
        this.javaFx = javaFx;
        this.operatingSystem = operatingSystem;
    }

    /** The facts of the running program; the JavaFX version is only known once the toolkit runs. */
    static AboutInfo current() {
        return of(readVersion(), System.getProperties());
    }

    /** The facts from a version and the given system properties. */
    static AboutInfo of(final String version, final Properties system) {
        final var osName = system.getProperty("os.name", "").trim();
        final var osVersion = system.getProperty("os.version", "").trim();
        final var osArch = system.getProperty("os.arch", "").trim();
        var os = (osName + " " + osVersion).trim();
        if (!os.isEmpty() && !osArch.isEmpty()) {
            os += " (" + osArch + ")";
        }
        return new AboutInfo(clean(version), system.getProperty("java.version", "").trim(),
                system.getProperty("javafx.runtime.version", "").trim(), os);
    }

    /** Reads the version from {@value #VERSION_RESOURCE}; empty if the resource is missing or unfiltered. */
    static String readVersion() {
        try (var in = AboutInfo.class.getResourceAsStream(VERSION_RESOURCE)) {
            return readVersion(in);
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Reads the key {@code version} from properties; empty if {@code in} is {@code null} or unfiltered. */
    static String readVersion(final InputStream in) throws IOException {
        if (in == null) {
            return "";
        }
        final var properties = new Properties();
        properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        return clean(properties.getProperty("version", ""));
    }

    /** An unreplaced Maven placeholder like {@code ${project.version}} counts as unknown. */
    private static String clean(final String value) {
        final var trimmed = value.trim();
        return trimmed.contains("${") ? "" : trimmed;
    }

    /** The program version, e.g. "1.0.0". */
    String version() {
        return this.version;
    }

    /** The Java version, e.g. "11.0.20.1". */
    String java() {
        return this.java;
    }

    /** The JavaFX version, e.g. "11.0.2". */
    String javaFx() {
        return this.javaFx;
    }

    /** Name, version and architecture of the operating system, e.g. "Windows 7 6.1 (x86)". */
    String operatingSystem() {
        return this.operatingSystem;
    }
}
