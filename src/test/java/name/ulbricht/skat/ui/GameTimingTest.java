package name.ulbricht.skat.ui;

import static name.ulbricht.skat.ui.TableDriver.SEED;
import static name.ulbricht.skat.ui.TableDriver.completeTrick;
import static name.ulbricht.skat.ui.TableDriver.humanPlays;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.Callable;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import name.ulbricht.skat.engine.Phase;

/**
 * Checks what happens on its own after a while, and what waits: computer players, the complete trick
 * and its animation. Runs on Windows only, the target system: elsewhere the JavaFX toolkit needs a
 * display.
 */
@EnabledOnOs(OS.WINDOWS)
class GameTimingTest {

    @Test
    void theComputerPlayersWaitWhileAWindowIsOpen() throws Exception {
        final var controller = FxToolkit.call(() -> {
            final var started = new GameController(SEED, TableDriver.settings(), TableDriver.SILENT);
            started.start();
            assertTrue(started.isComputerTurn());
            started.onMenu();
            return started;
        });
        final var acting = FxToolkit.call(() -> controller.game().actingSeat());
        Thread.sleep(1500);
        assertEquals(acting, FxToolkit.call(() -> controller.game().actingSeat()));
        FxToolkit.run(controller::closeOverlay);
        await(() -> controller.game().actingSeat() != acting);
    }

    @Test
    void aCompleteTrickIsCollectedWithoutAClick() throws Exception {
        final var controller = FxToolkit.call(() -> {
            final var playing = humanPlays();
            completeTrick(playing);
            return playing;
        });
        await(() -> controller.game().tricks().size() == 1);
    }

    /** The sliding trick belongs to the old game and must not touch a new one. */
    @Test
    void aNewGameWhileATrickSlidesStaysUntouched() throws Exception {
        final var controller = FxToolkit.call(() -> {
            final var playing = humanPlays();
            completeTrick(playing);
            playing.setAnimated(true);
            playing.onCollect();
            playing.onCollect();
            assertEquals(Phase.TRICK_COMPLETE, playing.game().phase());
            assertTrue(playing.game().tricks().isEmpty());
            assertTrue(playing.node().lookup(".table").isMouseTransparent());
            playing.onNextGame();
            return playing;
        });
        final var game = FxToolkit.call(controller::game);
        await(() -> !controller.node().lookup(".table").isMouseTransparent());
        FxToolkit.run(() -> {
            assertSame(game, controller.game());
            assertEquals(Phase.BIDDING, game.phase());
            assertTrue(game.tricks().isEmpty());
            controller.onMenu();
        });
    }

    /** Waits until {@code condition}, checked on the JavaFX thread, holds. */
    private static void await(final Callable<Boolean> condition) throws Exception {
        final var end = System.nanoTime() + 10_000_000_000L;
        while (!FxToolkit.call(condition)) {
            assertTrue(System.nanoTime() < end, "Waited too long");
            Thread.sleep(50);
        }
    }
}
