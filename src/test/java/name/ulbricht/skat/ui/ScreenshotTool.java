package name.ulbricht.skat.ui;

import static name.ulbricht.skat.ui.TableDriver.SILENT;
import static name.ulbricht.skat.ui.TableDriver.acceptEveryBid;
import static name.ulbricht.skat.ui.TableDriver.completeTrick;
import static name.ulbricht.skat.ui.TableDriver.declaration;
import static name.ulbricht.skat.ui.TableDriver.finish;
import static name.ulbricht.skat.ui.TableDriver.passBidding;
import static name.ulbricht.skat.ui.TableDriver.runComputers;
import static name.ulbricht.skat.ui.TableDriver.settings;
import static name.ulbricht.skat.ui.TableDriver.table;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.CountDownLatch;

import javax.imageio.ImageIO;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.image.Image;

import name.ulbricht.skat.engine.Phase;

/**
 * Plays one game off-screen and saves a screenshot of every phase to {@code target/screenshots}.
 * No window is opened. Run manually with the test class path; not part of the unit tests.
 */
public final class ScreenshotTool {

    private static final File OUTPUT = new File("target/screenshots");

    private ScreenshotTool() {
    }

    public static void main(final String[] args) throws InterruptedException {
        final var seed = args.length > 0 ? Long.parseLong(args[0]) : 3;
        final var mode = args.length > 1 ? args[1] : "";
        final var done = new CountDownLatch(1);
        Platform.startup(() -> {
            try {
                if ("partner".equals(mode)) {
                    runAsPartner(seed);
                } else if ("ouvert".equals(mode)) {
                    runOuvert(seed);
                } else {
                    run(seed);
                }
            } catch (final IOException e) {
                throw new IllegalStateException(e);
            } finally {
                done.countDown();
            }
        });
        done.await();
        Platform.exit();
    }

    private static void run(final long seed) throws IOException {
        final var controller = table(seed, settings(), SILENT);
        final var scene = MainWindow.createScene(controller, TableScreen.WIDTH, TableScreen.HEIGHT);
        controller.start();

        runComputers(controller);
        shootBidding(controller, scene);
        acceptEveryBid(controller);
        if (controller.game().declarer() != controller.humanSeat()) {
            throw new IllegalStateException("Human did not win the bidding with seed " + seed);
        }
        shootSkatAndDeclaration(controller, scene);
        controller.onDeclare(declaration(controller.game()));
        runComputers(controller);
        shootPlaying(controller, scene);
        completeTrick(controller);
        save(scene, "6-trick");
        controller.onCollect();
        shootWindows(controller, scene);
        finish(controller);
        shootResult(controller, scene);
    }

    private static void shootBidding(final GameController controller, final Scene scene) throws IOException {
        save(scene, "1-bidding");
        if (controller.game().phase() == Phase.BIDDING) {
            controller.onTip();
            save(scene, "1b-tip-bidding");
            controller.onWhy();
            save(scene, "1c-why-bidding");
            controller.closeOverlay();
        }
    }

    private static void shootSkatAndDeclaration(final GameController controller, final Scene scene)
            throws IOException {
        save(scene, "2-skat");
        controller.onTakeSkat();
        final var hand = controller.game().hand(controller.humanSeat());
        controller.onCard(hand.get(hand.size() - 1));
        controller.onCard(hand.get(hand.size() - 2));
        save(scene, "3-discard");
        controller.onTip();
        save(scene, "3b-tip-discard");
        controller.onDiscard();
        save(scene, "4-declaration");
        controller.onTip();
        save(scene, "4a-tip-declaration");
        controller.onMoreAnnouncements();
        save(scene, "4b-more-announcements");
    }

    /** The human plays a card and a computer player follows, if the human is on turn. */
    private static void shootPlaying(final GameController controller, final Scene scene) throws IOException {
        save(scene, "5-playing");
        if (!controller.isComputerTurn() && controller.game().phase() == Phase.PLAYING) {
            controller.onTip();
            save(scene, "5a-tip-playing");
            controller.onToggleSound();
            save(scene, "5d-sound-off");
            controller.onToggleSound();
            controller.onCard(controller.game().playableCards().get(0));
            save(scene, "5b-order");
            controller.computerStep();
            save(scene, "5c-order");
        }
    }

    private static void shootWindows(final GameController controller, final Scene scene) throws IOException {
        controller.onLastTrick();
        save(scene, "6b-last-trick");
        controller.closeOverlay();
        controller.onMenu();
        save(scene, "6c-menu");
        controller.onRules();
        save(scene, "6d-rules");
        controller.onSettings();
        save(scene, "6e-settings");
        controller.onAbout();
        save(scene, "6f-about");
        controller.closeOverlay();
    }

    private static void shootResult(final GameController controller, final Scene scene) throws IOException {
        save(scene, "7-result");
        controller.onToggleSound();
        save(scene, "7c-result-sound-off");
        controller.onToggleSound();
        controller.onAllTricks();
        save(scene, "7b-all-tricks");
    }

    /**
     * The human passes; shows the table while a computer plays alone and the human is its opponent.
     * Rendered in a 16:9 window to check the wide layout.
     */
    private static void runAsPartner(final long seed) throws IOException {
        final var controller = table(seed, settings(), SILENT);
        final var scene = MainWindow.createScene(controller, TableScreen.MAX_WIDTH, TableScreen.HEIGHT);
        controller.start();
        for (var attempt = 0; attempt < 20; attempt++) {
            runComputers(controller);
            passBidding(controller);
            if (controller.game().phase() != Phase.PASSED_IN) {
                break;
            }
            controller.onNextGame();
        }
        runComputers(controller);
        save(scene, "8-partner");
        if (controller.game().phase() == Phase.PLAYING) {
            controller.onCard(controller.game().playableCards().get(0));
            runComputers(controller);
            save(scene, "9-partner-trick");
            controller.onToggleSound();
            save(scene, "9b-partner-sound-off");
            controller.onToggleSound();
            controller.onMenu();
            save(scene, "9c-partner-menu");
            controller.closeOverlay();
        }
    }

    /**
     * Looks for a deal, starting at {@code seed}, where the human passes and a computer player
     * announces Null ouvert, and shows the table with the open cards.
     */
    private static void runOuvert(final long seed) throws IOException {
        for (var candidate = seed; candidate < seed + 20_000; candidate++) {
            final var controller = table(candidate, settings(), SILENT);
            final var scene = MainWindow.createScene(controller, TableScreen.WIDTH, TableScreen.HEIGHT);
            controller.start();
            runComputers(controller);
            passBidding(controller);
            final var declared = controller.game().declaration();
            if (declared != null && declared.isOuvert()) {
                System.out.println("Null ouvert with seed " + candidate);
                save(scene, "10-ouvert");
                return;
            }
        }
        throw new IllegalStateException("No Null ouvert found");
    }

    private static void save(final Scene scene, final String name) throws IOException {
        writePng(scene.snapshot(null), new File(OUTPUT, name + ".png"));
    }

    /** Writes an image as PNG and creates the folder of {@code file} if needed. */
    static void writePng(final Image image, final File file) throws IOException {
        final var folder = file.getAbsoluteFile().getParentFile();
        if (!folder.isDirectory() && !folder.mkdirs()) {
            throw new IOException("Cannot create " + folder);
        }
        final var width = (int) image.getWidth();
        final var height = (int) image.getHeight();
        final var buffered = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        final var reader = image.getPixelReader();
        for (var y = 0; y < height; y++) {
            for (var x = 0; x < width; x++) {
                buffered.setRGB(x, y, reader.getArgb(x, y));
            }
        }
        ImageIO.write(buffered, "png", file);
    }
}
