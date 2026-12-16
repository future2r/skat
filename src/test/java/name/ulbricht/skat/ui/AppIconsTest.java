package name.ulbricht.skat.ui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

class AppIconsTest {

    private static final int[] WINDOW_SIZES = {16, 20, 24, 32, 40, 48, 64, 128, 256};
    private static final int[] ICO_SIZES = {16, 20, 24, 32, 40, 48, 64, 256};
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};

    /** The main window gets the icon in every size (checked without the JavaFX toolkit, so headless). */
    @Test
    void windowsGetAllSizes() throws IOException {
        final var urls = AppIcons.urls();
        assertEquals(WINDOW_SIZES.length, urls.size());
        for (var i = 0; i < WINDOW_SIZES.length; i++) {
            final var image = ImageIO.read(urls.get(i));
            assertNotNull(image, "Not a PNG: " + urls.get(i));
            assertEquals(WINDOW_SIZES[i], image.getWidth(), "Width of " + urls.get(i));
            assertEquals(WINDOW_SIZES[i], image.getHeight(), "Height of " + urls.get(i));
        }
    }

    /** Skat.exe gets this icon from Launch4j; every entry is a PNG of the size its entry says. */
    @Test
    void windowsIconContainsAllSizes() throws IOException {
        final var ico = ByteBuffer.wrap(Files.readAllBytes(Path.of("src/packaging/windows/skat.ico")))
                .order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(0, ico.getShort(0), "Reserved");
        assertEquals(1, ico.getShort(2), "Type icon");
        final int count = ico.getShort(4);
        final var sizes = new int[count];
        for (var i = 0; i < count; i++) {
            final var entry = 6 + 16 * i;
            final var width = Byte.toUnsignedInt(ico.get(entry));
            final var height = Byte.toUnsignedInt(ico.get(entry + 1));
            sizes[i] = width == 0 ? 256 : width;
            assertEquals(width, height, "Square entry " + i);
            final var length = ico.getInt(entry + 8);
            final var offset = ico.getInt(entry + 12);
            final var png = Arrays.copyOfRange(ico.array(), offset, offset + length);
            assertArrayEquals(PNG_SIGNATURE, Arrays.copyOf(png, PNG_SIGNATURE.length), "PNG entry " + i);
            final var image = ImageIO.read(new ByteArrayInputStream(png));
            assertEquals(sizes[i], image.getWidth(), "Width of entry " + i);
            assertEquals(sizes[i], image.getHeight(), "Height of entry " + i);
        }
        assertArrayEquals(ICO_SIZES, sizes);
    }
}
