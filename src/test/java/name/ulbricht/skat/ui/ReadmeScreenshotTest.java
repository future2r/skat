package name.ulbricht.skat.ui;

import java.io.File;
import java.io.IOException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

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
        FxToolkit.run(() -> shootFirstTrick(new File(System.getProperty("screenshot"))));
    }

    /** Plays the deal up to the first complete trick and saves the table at that moment. */
    private static void shootFirstTrick(final File file) throws IOException {
        final var controller = TableDriver.table(SEED, TableDriver.settings(), TableDriver.SILENT);
        final var scene = MainWindow.createScene(controller, TableScreen.WIDTH, TableScreen.HEIGHT);
        controller.start();
        TableDriver.runComputers(controller);
        TableDriver.acceptEveryBid(controller);
        final var game = controller.game();
        if (game.declarer() != controller.humanSeat()) {
            throw new IllegalStateException("Human did not win the bidding with seed " + SEED);
        }
        controller.onTakeSkat();
        final var hand = game.hand(controller.humanSeat());
        controller.onCard(hand.get(hand.size() - 1));
        controller.onCard(hand.get(hand.size() - 2));
        controller.onDiscard();
        controller.onDeclare(TableDriver.declaration(game));
        TableDriver.completeTrick(controller);
        ScreenshotTool.writePng(scene.snapshot(null), file);
    }
}
