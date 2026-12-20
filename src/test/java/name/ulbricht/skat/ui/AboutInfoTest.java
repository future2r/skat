package name.ulbricht.skat.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

class AboutInfoTest {

    private static Properties system(final String... keysAndValues) {
        final var properties = new Properties();
        for (var i = 0; i < keysAndValues.length; i += 2) {
            properties.setProperty(keysAndValues[i], keysAndValues[i + 1]);
        }
        return properties;
    }

    private static String version(final String content) throws IOException {
        return AboutInfo.readVersion(new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)));
    }

    /** Maven has filled in the version of the POM, so the window never shows the placeholder. */
    @Test
    void theVersionIsTheOneOfThePom() throws IOException {
        final var pom = Files.readString(Path.of("pom.xml"));
        final var matcher = Pattern.compile("<artifactId>skat</artifactId>\\s*<version>([^<]+)</version>")
                .matcher(pom);
        assertTrue(matcher.find(), "No project version in the POM");
        assertEquals(matcher.group(1), AboutInfo.readVersion());
    }

    @Test
    void aMissingOrUnfilteredVersionIsUnknown() throws IOException {
        assertEquals("", AboutInfo.readVersion(null));
        assertEquals("", version("version=${project.version}\n"));
        assertEquals("", version("other=1\n"));
        assertEquals("2.1.0", version("# comment\nversion = 2.1.0 \n"));
    }

    @Test
    void theSystemIsDescribedByItsProperties() {
        final var info = AboutInfo.of("1.0.0", system("java.version", "11.0.20.1", "javafx.runtime.version",
                "11.0.2+1", "os.name", "Windows 7", "os.version", "6.1", "os.arch", "x86"));
        assertEquals("1.0.0", info.version());
        assertEquals("11.0.20.1", info.java());
        assertEquals("11.0.2+1", info.javaFx());
        assertEquals("Windows 7 6.1 (x86)", info.operatingSystem());
    }

    @Test
    void missingPropertiesAreEmpty() {
        final var info = AboutInfo.of("${project.version}", system("os.arch", "amd64"));
        assertEquals("", info.version());
        assertEquals("", info.java());
        assertEquals("", info.javaFx());
        assertEquals("", info.operatingSystem());
        assertEquals("Linux", AboutInfo.of("", system("os.name", "Linux")).operatingSystem());
    }
}
