package name.ulbricht.skat.ui;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import name.ulbricht.skat.engine.Phase;
import name.ulbricht.skat.sound.SoundPlayer;

/**
 * Renders the picture at the top of {@code README.md} without opening a window:
 * {@code mvnw test -Dtest=ReadmeScreenshotTest -Dscreenshot=docs/screenshot.png}.
 */
@EnabledIfSystemProperty(named = "screenshot", matches = ".+")
class ReadmeScreenshotTest {

    /** The deal of the picture: the human wins the bidding and plays a suit game. */
    private static final long SEED = 3;

    @Test
    void renderReadmeScreenshot() throws Exception {
        final var file = new File(System.getProperty("screenshot")).getAbsoluteFile();
        final var dir = file.getParentFile();
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("Cannot create " + dir);
        }
        final var done = new CompletableFuture<Void>();
        Platform.startup(() -> {
            try {
                shootFirstTrick(file);
                done.complete(null);
            } catch (final Throwable t) {
                done.completeExceptionally(t);
            }
        });
        done.get(60, TimeUnit.SECONDS);
    }

    /** Plays the deal up to the first complete trick and saves the table at that moment. */
    private static void shootFirstTrick(final File file) throws IOException {
        final var controller = new GameController(SEED, ScreenshotTool.settings(), SoundPlayer.silent());
        controller.setAnimated(false);
        final var scene = MainWindow.createScene(controller, TableScreen.WIDTH, TableScreen.HEIGHT);
        controller.start();
        ScreenshotTool.runComputers(controller);
        while (controller.game().phase() == Phase.BIDDING) {
            controller.onBid(true);
            ScreenshotTool.runComputers(controller);
        }
        final var game = controller.game();
        if (game.declarer() != controller.humanSeat()) {
            throw new IllegalStateException("Human did not win the bidding with seed " + SEED);
        }
        controller.onTakeSkat();
        final var hand = game.hand(controller.humanSeat());
        controller.onCard(hand.get(hand.size() - 1));
        controller.onCard(hand.get(hand.size() - 2));
        controller.onDiscard();
        controller.onDeclare(ScreenshotTool.declaration(game));
        while (game.phase() != Phase.TRICK_COMPLETE) {
            if (controller.isComputerTurn()) {
                controller.computerStep();
            } else {
                controller.onCard(game.playableCards().get(0));
            }
        }
        ScreenshotTool.writePng(scene.snapshot(null), file);
    }
}
