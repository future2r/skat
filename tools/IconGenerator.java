import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.NoninvertibleTransformException;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

import javax.imageio.ImageIO;

/// Generates the application icon of Skat: two fanned cards of the German deck (hearts behind,
/// acorns in front) with soft shadows on a green table with rounded corners.
///
/// Run from the project root with JDK 27: `java tools/IconGenerator.java`. It overwrites the window
/// icons `src/main/resources/name/ulbricht/skat/icons/app-<size>.png` and the Windows icon
/// `src/packaging/windows/skat.ico`, which Launch4j puts into `Skat.exe`. Skat is packaged with
/// Launch4j for Windows only, not with jpackage, so the Linux PNG and the macOS ICNS of the other
/// projects are not needed here. Every size is drawn separately with Java2D; commit the output.
public final class IconGenerator {

    private static final Path WINDOW_ICONS = Path.of("src/main/resources/name/ulbricht/skat/icons");
    private static final Path WINDOWS_ICON = Path.of("src/packaging/windows/skat.ico");

    private static final int[] WINDOW_SIZES = {16, 20, 24, 32, 40, 48, 64, 128, 256};
    private static final int[] ICO_SIZES = {16, 20, 24, 32, 40, 48, 64, 256};

    /// The motif is designed on a 256 × 256 grid and scaled to each size.
    private static final double DESIGN_SIZE = 256;
    private static final double TABLE_ARC = 56;
    private static final Color TABLE = new Color(0x1e6b3c);

    private static final double CARD_WIDTH = 110;
    private static final double CARD_HEIGHT = 160;
    private static final double CARD_ARC = 22;
    private static final double CARD_STROKE = 4;
    private static final Color CARD_EDGE = new Color(0x9a9a9a);

    /// The suit symbols are designed on a 24 × 24 grid and drawn 84 units wide on the card.
    private static final double SYMBOL_DESIGN_SIZE = 24;
    private static final double SYMBOL_SIZE = 84;

    private static final double SHADOW_RADIUS = 10;
    private static final double SHADOW_OFFSET = 3;
    private static final double SHADOW_OPACITY = 0.45;

    private static final int ICO_HEADER = 6;
    private static final int ICO_ENTRY = 16;
    private static final int ICO_MAX_BYTE_SIZE = 255;

    private IconGenerator() {
    }

    /// Writes all icon files.
    ///
    /// @param args not used
    /// @throws IOException if a file cannot be written
    public static void main(final String[] args) throws IOException {
        Files.createDirectories(WINDOW_ICONS);
        for (final var size : WINDOW_SIZES) {
            writePng(WINDOW_ICONS.resolve("app-" + size + ".png"), size);
        }
        writeIco(WINDOWS_ICON, ICO_SIZES);
        System.out.println("Wrote " + WINDOW_ICONS + " and " + WINDOWS_ICON);
    }

    /// Draws the motif at one size onto a transparent image of `size` × `size` pixels.
    ///
    /// @param g the graphics of the image
    /// @param size the edge length in pixels
    private static void draw(final Graphics2D g, final int size) {
        final var scale = size / DESIGN_SIZE;
        final var design = AffineTransform.getScaleInstance(scale, scale);
        final var table = new RoundRectangle2D.Double(0, 0, DESIGN_SIZE, DESIGN_SIZE, TABLE_ARC, TABLE_ARC);
        g.setColor(TABLE);
        g.fill(design.createTransformedShape(table));
        drawCard(g, size, design, heart(), 34, 50, -14);
        drawCard(g, size, design, acorn(), 112, 50, 12);
        // The table's rounded outline also clips the corner of the hearts card.
        g.setComposite(AlphaComposite.DstIn);
        g.setColor(Color.BLACK);
        g.fill(design.createTransformedShape(table));
        g.setComposite(AlphaComposite.SrcOver);
    }

    /// A card with its top-left corner at (x, y), turned by `angle` degrees around the middle of
    /// its bottom edge, with a drop shadow.
    private static void drawCard(final Graphics2D g, final int size, final AffineTransform design,
            final Symbol symbol, final double x, final double y, final double angle) {
        final var card = new AffineTransform(design);
        card.translate(x, y);
        card.rotate(Math.toRadians(angle), CARD_WIDTH / 2, CARD_HEIGHT);
        final var paper = new RoundRectangle2D.Double(0, 0, CARD_WIDTH, CARD_HEIGHT, CARD_ARC, CARD_ARC);
        final var stroke = new BasicStroke((float) CARD_STROKE);

        final var shadow = new AffineTransform(design);
        shadow.translate(0, SHADOW_OFFSET);
        shadow.concatenate(withoutDesign(card, design));
        final var silhouette = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        final var s = antialiased(silhouette.createGraphics());
        s.setColor(Color.BLACK);
        s.fill(shadow.createTransformedShape(paper));
        s.fill(shadow.createTransformedShape(stroke.createStrokedShape(paper)));
        s.dispose();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) SHADOW_OPACITY));
        g.drawImage(blur(silhouette, SHADOW_RADIUS * size / DESIGN_SIZE), 0, 0, null);
        g.setComposite(AlphaComposite.SrcOver);

        g.setColor(Color.WHITE);
        g.fill(card.createTransformedShape(paper));
        g.setColor(CARD_EDGE);
        g.fill(card.createTransformedShape(stroke.createStrokedShape(paper)));
        final var offset = (CARD_WIDTH - SYMBOL_SIZE) / 2;
        final var symbolTransform = new AffineTransform(card);
        symbolTransform.translate(offset, (CARD_HEIGHT - SYMBOL_SIZE) / 2);
        symbolTransform.scale(SYMBOL_SIZE / SYMBOL_DESIGN_SIZE, SYMBOL_SIZE / SYMBOL_DESIGN_SIZE);
        symbol.draw(g, symbolTransform);
    }

    /// The card's own transform without the design scale, so the shadow offset can go in between.
    private static AffineTransform withoutDesign(final AffineTransform card, final AffineTransform design) {
        try {
            final var result = design.createInverse();
            result.concatenate(card);
            return result;
        } catch (final NoninvertibleTransformException e) {
            throw new IllegalStateException(e);
        }
    }

    /// The heart: one red shape.
    private static Symbol heart() {
        final var path = new Path2D.Double();
        path.moveTo(12, 21.5);
        path.curveTo(5, 16, 2, 12.5, 2, 8.5);
        path.curveTo(2, 5.4, 4.4, 3, 7.3, 3);
        path.curveTo(9.3, 3, 11, 4.1, 12, 5.8);
        path.curveTo(13, 4.1, 14.7, 3, 16.7, 3);
        path.curveTo(19.6, 3, 22, 5.4, 22, 8.5);
        path.curveTo(22, 12.5, 19, 16, 12, 21.5);
        path.closePath();
        return (g, transform) -> fill(g, transform, path, new Color(0xd0021b));
    }

    /// The acorn: a stalk, the light nut and the dark cup.
    private static Symbol acorn() {
        final var cup = new Path2D.Double();
        cup.moveTo(4.5, 11.5);
        cup.curveTo(4.5, 6.5, 8, 4, 12, 4);
        cup.curveTo(16, 4, 19.5, 6.5, 19.5, 11.5);
        cup.closePath();
        final var dark = new Color(0x5b3a1a);
        return (g, transform) -> {
            final var stalk = new BasicStroke(2, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER);
            fill(g, transform, stalk.createStrokedShape(new Line2D.Double(12, 4, 12, 1)), dark);
            fill(g, transform, new Ellipse2D.Double(12 - 6, 14.5 - 7.5, 12, 15), new Color(0xc98b3c));
            fill(g, transform, cup, dark);
        };
    }

    private static void fill(final Graphics2D g, final AffineTransform transform, final Shape shape,
            final Color color) {
        g.setColor(color);
        g.fill(transform.createTransformedShape(shape));
    }

    /// Blurs an image with a Gaussian kernel of the given radius (sigma = radius / 3).
    private static BufferedImage blur(final BufferedImage image, final double radius) {
        final var reach = (int) Math.ceil(radius);
        if (reach < 1) {
            return image;
        }
        final var sigma = radius / 3;
        final var kernel = new double[2 * reach + 1];
        var sum = 0.0;
        for (var i = -reach; i <= reach; i++) {
            kernel[i + reach] = Math.exp(-(i * i) / (2 * sigma * sigma));
            sum += kernel[i + reach];
        }
        for (var i = 0; i < kernel.length; i++) {
            kernel[i] /= sum;
        }
        final var width = image.getWidth();
        final var height = image.getHeight();
        final var alpha = new double[width * height];
        for (var y = 0; y < height; y++) {
            for (var x = 0; x < width; x++) {
                alpha[y * width + x] = image.getRGB(x, y) >>> 24;
            }
        }
        final var horizontal = new double[alpha.length];
        for (var y = 0; y < height; y++) {
            for (var x = 0; x < width; x++) {
                var value = 0.0;
                for (var i = -reach; i <= reach; i++) {
                    final var sx = x + i;
                    if (sx >= 0 && sx < width) {
                        value += kernel[i + reach] * alpha[y * width + sx];
                    }
                }
                horizontal[y * width + x] = value;
            }
        }
        final var result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (var y = 0; y < height; y++) {
            for (var x = 0; x < width; x++) {
                var value = 0.0;
                for (var i = -reach; i <= reach; i++) {
                    final var sy = y + i;
                    if (sy >= 0 && sy < height) {
                        value += kernel[i + reach] * horizontal[sy * width + x];
                    }
                }
                result.setRGB(x, y, (int) Math.min(255, Math.round(value)) << 24);
            }
        }
        return result;
    }

    private static Graphics2D antialiased(final Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g;
    }

    /// Draws the icon at one size and returns it as PNG data.
    private static byte[] png(final int size) throws IOException {
        final var image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        final var g = antialiased(image.createGraphics());
        try {
            draw(g, size);
        } finally {
            g.dispose();
        }
        final var bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        return bytes.toByteArray();
    }

    /// Writes the icon at one size as a PNG file.
    private static void writePng(final Path file, final int size) throws IOException {
        Files.write(file, png(size));
    }

    /// Writes a Windows icon file whose entries are PNG images (supported since Windows Vista):
    /// header, one directory entry per image, then the PNG data.
    private static void writeIco(final Path file, final int[] sizes) throws IOException {
        final var pngs = new ArrayList<byte[]>();
        for (final var size : sizes) {
            pngs.add(png(size));
        }
        final var directory = ByteBuffer.allocate(ICO_HEADER + ICO_ENTRY * sizes.length)
                .order(ByteOrder.LITTLE_ENDIAN);
        directory.putShort((short) 0).putShort((short) 1).putShort((short) sizes.length);
        var offset = ICO_HEADER + ICO_ENTRY * sizes.length;
        for (var i = 0; i < sizes.length; i++) {
            final var dimension = (byte) (sizes[i] > ICO_MAX_BYTE_SIZE ? 0 : sizes[i]);
            directory.put(dimension).put(dimension).put((byte) 0).put((byte) 0);
            directory.putShort((short) 1).putShort((short) 32);
            directory.putInt(pngs.get(i).length).putInt(offset);
            offset += pngs.get(i).length;
        }
        Files.createDirectories(file.getParent());
        try (var out = Files.newOutputStream(file)) {
            out.write(directory.array());
            for (final var png : pngs) {
                out.write(png);
            }
        }
    }

    /// A suit symbol, drawn in its 24 × 24 design grid through a transform.
    @FunctionalInterface
    private interface Symbol {

        void draw(Graphics2D g, AffineTransform transform);
    }
}
