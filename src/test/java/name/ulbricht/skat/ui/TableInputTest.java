package name.ulbricht.skat.ui;

import static name.ulbricht.skat.ui.TableDriver.SEED;
import static name.ulbricht.skat.ui.TableDriver.button;
import static name.ulbricht.skat.ui.TableDriver.deal;
import static name.ulbricht.skat.ui.TableDriver.humanPlays;
import static name.ulbricht.skat.ui.TableDriver.humanWonBidding;
import static name.ulbricht.skat.ui.TableDriver.layout;
import static name.ulbricht.skat.ui.TableDriver.runComputers;
import static name.ulbricht.skat.ui.TableDriver.start;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.effect.DropShadow;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import name.ulbricht.skat.engine.Phase;

/**
 * Checks the mouse and the keyboard at the table. Runs on Windows only, the target system: elsewhere
 * the JavaFX toolkit needs a display.
 */
@EnabledOnOs(OS.WINDOWS)
class TableInputTest {

    private final Texts texts = new Texts();

    private static void mouse(final Node target, final MouseButton button, final int clickCount) {
        for (final var type : List.of(MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED)) {
            final var down = type == MouseEvent.MOUSE_PRESSED;
            Event.fireEvent(target, new MouseEvent(type, 5, 5, 5, 5, button, clickCount, false, false, false, false,
                    down && button == MouseButton.PRIMARY, false, down && button == MouseButton.SECONDARY,
                    false, false, true, null));
        }
    }

    private static void key(final Node target, final KeyCode code) {
        for (final var type : List.of(KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED)) {
            Event.fireEvent(target, new KeyEvent(type, "", "", code, false, false, false, false));
        }
    }

    /** After "Hand spielen" the button for Null lies at the same place. */
    @Test
    void theSecondClickOfADoubleClickPressesNothing() throws Exception {
        FxToolkit.run(() -> {
            final var controller = humanWonBidding();
            MainWindow.createScene(controller, TableScreen.WIDTH, TableScreen.HEIGHT);
            layout(controller.node());
            mouse(button(controller, this.texts.get("button.playHand")), MouseButton.PRIMARY, 1);
            assertEquals(Phase.DECLARATION, controller.game().phase());
            layout(controller.node());
            final var acorns = controller.node().lookup(".game-button");
            mouse(acorns, MouseButton.PRIMARY, 2);
            assertEquals(Phase.DECLARATION, controller.game().phase());
            mouse(acorns, MouseButton.PRIMARY, 1);
            assertEquals(Phase.PLAYING, controller.game().phase());
        });
    }

    @Test
    void onlyTheLeftMouseButtonPlaysACard() throws Exception {
        FxToolkit.run(() -> {
            final var controller = humanPlays();
            final var card = controller.node().lookup(".clickable");
            mouse(card, MouseButton.SECONDARY, 1);
            assertEquals(controller.humanSeat(), controller.game().actingSeat());
            mouse(card, MouseButton.PRIMARY, 1);
            assertNotEquals(controller.humanSeat(), controller.game().actingSeat());
        });
    }

    @Test
    void theKeyboardStaysInAnOpenWindow() throws Exception {
        FxToolkit.run(() -> {
            final var controller = start(SEED);
            final var scene = MainWindow.createScene(controller, TableScreen.WIDTH, TableScreen.HEIGHT);
            layout(controller.node());
            button(controller, this.texts.get("button.pass")).requestFocus();
            assertSame(button(controller, this.texts.get("button.pass")), scene.getFocusOwner());
            controller.onMenu();
            layout(controller.node());
            final var menu = controller.node().lookup(".menu-panel");
            final var reached = new HashSet<Node>();
            for (var i = 0; i < 12; i++) {
                key(scene.getFocusOwner(), KeyCode.TAB);
                assertTrue(menu.lookupAll(".button").contains(scene.getFocusOwner()), "" + scene.getFocusOwner());
                reached.add(scene.getFocusOwner());
            }
            assertEquals(menu.lookupAll(".button").size(), reached.size());
        });
    }

    /** The pressed button is gone afterwards; the next key must not reach the sound button instead. */
    @Test
    void afterAMoveWithTheKeyboardNoButtonIsChosen() throws Exception {
        FxToolkit.run(() -> {
            final var settings = TableDriver.settings();
            final var controller = deal(SEED, settings);
            final var scene = MainWindow.createScene(controller, TableScreen.WIDTH, TableScreen.HEIGHT);
            runComputers(controller);
            layout(controller.node());
            final var bid = controller.game().currentBid();
            key(scene.getFocusOwner(), KeyCode.TAB);
            final var answer = (Button) scene.getFocusOwner();
            assertTrue(answer.getStyleClass().contains("go"), "Tab starts with the panel in the middle");
            key(answer, KeyCode.SPACE);
            assertNotEquals(bid, controller.game().currentBid());
            assertFalse(scene.getFocusOwner() instanceof Button);
            key(scene.getFocusOwner(), KeyCode.SPACE);
            assertTrue(settings.isSoundOn());
        });
    }

    @Test
    void theButtonChosenWithTheKeyboardIsVisible() throws Exception {
        FxToolkit.run(() -> {
            final var controller = humanWonBidding();
            controller.onTip();
            MainWindow.createScene(controller, TableScreen.WIDTH, TableScreen.HEIGHT);
            layout(controller.node());
            assertNotNull(controller.node().lookup(".button.tip"));
            for (final var node : controller.node().lookupAll(".button")) {
                // Without a window in front no node is really focused.
                node.pseudoClassStateChanged(PseudoClass.getPseudoClass("focused"), true);
                node.applyCss();
                assertEquals(Color.web("#1a73e8"), ((DropShadow) node.getEffect()).getColor());
            }
        });
    }

    @Test
    void theKeyboardIsBlockedWhileATrickSlides() throws Exception {
        FxToolkit.run(() -> {
            final var screen = new TableScreen();
            final var pressed = new ArrayList<String>();
            final var sound = new Button("Ton an");
            sound.setOnAction(event -> pressed.add("sound"));
            final var scene = new Scene(screen.node(), TableScreen.WIDTH, TableScreen.HEIGHT);
            screen.setTopBar("Grand", List.of(), null, sound, new Button("Menü"));
            layout(scene.getRoot());
            screen.setInputBlocked(true);
            sound.requestFocus();
            key(sound, KeyCode.SPACE);
            assertEquals(List.of(), pressed);
            screen.setInputBlocked(false);
            key(sound, KeyCode.SPACE);
            assertEquals(List.of("sound"), pressed);
        });
    }
}
