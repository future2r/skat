package name.ulbricht.skat.ui;

import static name.ulbricht.skat.ui.TableDriver.SEED;
import static name.ulbricht.skat.ui.TableDriver.button;
import static name.ulbricht.skat.ui.TableDriver.deal;
import static name.ulbricht.skat.ui.TableDriver.finish;
import static name.ulbricht.skat.ui.TableDriver.passBidding;
import static name.ulbricht.skat.ui.TableDriver.playStep;
import static name.ulbricht.skat.ui.TableDriver.runComputers;
import static name.ulbricht.skat.ui.TableDriver.table;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import name.ulbricht.skat.engine.Phase;
import name.ulbricht.skat.sound.Sound;

/**
 * Checks which sounds a game makes. Runs on Windows only, the target system: elsewhere the JavaFX
 * toolkit needs a display.
 */
@EnabledOnOs(OS.WINDOWS)
class GameSoundTest {

    /** A deal in which a computer player plays alone if the human passes. */
    private static final long PARTNER_SEED = 5;

    private final Texts texts = new Texts();

    @Test
    void theSoundButtonSwitchesAndStoresTheSound() throws Exception {
        FxToolkit.run(() -> {
            final var settings = TableDriver.settings();
            final var controller = deal(SEED, settings);
            button(controller, this.texts.get("sound.on")).fire();
            assertFalse(settings.isSoundOn());
            assertNull(button(controller, this.texts.get("sound.on")));
            button(controller, this.texts.get("sound.off")).fire();
            assertTrue(settings.isSoundOn());
        });
    }

    @Test
    void everyStepOfAGameHasItsSounds() throws Exception {
        FxToolkit.run(() -> {
            final var heard = new ArrayList<Sound>();
            final var controller = table(PARTNER_SEED, TableDriver.settings(), heard::add);
            controller.start();
            assertEquals(List.of(), heard);
            final var game = controller.game();
            var ownTricks = 0;
            while (game.phase() != Phase.FINISHED) {
                final var phase = game.phase();
                final var computerActs = controller.isComputerTurn();
                heard.clear();
                if (phase == Phase.BIDDING && !computerActs) {
                    controller.onBid(false);
                } else {
                    playStep(controller);
                }
                assertEquals(expectedSounds(controller, phase, computerActs), heard);
                if (phase == Phase.TRICK_COMPLETE && game.actingSeat() == controller.humanSeat()) {
                    ownTricks++;
                }
            }
            assertTrue(ownTricks > 0);
        });
    }

    /** The sounds of the step just made in {@code phase}; the human is an opponent of the declarer. */
    private static List<Sound> expectedSounds(final GameController controller, final Phase phase,
            final boolean computerActed) {
        final var game = controller.game();
        final var expected = new ArrayList<Sound>();
        if (phase == Phase.TRICK_COMPLETE) {
            expected.add(Sound.COLLECT);
        } else if (phase == Phase.PLAYING) {
            expected.add(Sound.CARD);
        }
        // Only a computer player's move calls the human, not the own trick.
        if (computerActed && game.actingSeat() == controller.humanSeat()) {
            expected.add(Sound.TURN);
        }
        if (game.phase() == Phase.FINISHED) {
            expected.add(game.result().isWon() ? Sound.LOST : Sound.WON);
        }
        return expected;
    }

    @Test
    void theTuneForTheResultIsNotRepeated() throws Exception {
        FxToolkit.run(() -> {
            final var heard = new ArrayList<Sound>();
            final var controller = table(PARTNER_SEED, TableDriver.settings(), heard::add);
            controller.start();
            runComputers(controller);
            passBidding(controller);
            finish(controller);
            heard.clear();
            controller.onMenu();
            controller.closeOverlay();
            assertEquals(List.of(), heard);
        });
    }

    @Test
    void withTheSoundSwitchedOffNothingIsPlayed() throws Exception {
        FxToolkit.run(() -> {
            final var heard = new ArrayList<Sound>();
            final var settings = TableDriver.settings();
            settings.setSoundOn(false);
            final var controller = table(PARTNER_SEED, settings, heard::add);
            controller.start();
            passBidding(controller);
            finish(controller);
            assertEquals(List.of(), heard);
        });
    }
}
