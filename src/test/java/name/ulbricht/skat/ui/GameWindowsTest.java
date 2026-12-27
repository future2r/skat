package name.ulbricht.skat.ui;

import static name.ulbricht.skat.ui.TableDriver.SEED;
import static name.ulbricht.skat.ui.TableDriver.button;
import static name.ulbricht.skat.ui.TableDriver.completeTrick;
import static name.ulbricht.skat.ui.TableDriver.deal;
import static name.ulbricht.skat.ui.TableDriver.finish;
import static name.ulbricht.skat.ui.TableDriver.humanPlays;
import static name.ulbricht.skat.ui.TableDriver.humanWonBidding;
import static name.ulbricht.skat.ui.TableDriver.label;
import static name.ulbricht.skat.ui.TableDriver.labels;
import static name.ulbricht.skat.ui.TableDriver.start;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import name.ulbricht.skat.ai.Strength;
import name.ulbricht.skat.engine.Phase;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;

/**
 * Checks the windows in front of the table: menu, "Über Skat", settings, rules and the played tricks.
 * Runs on Windows only, the target system: elsewhere the JavaFX toolkit needs a display.
 */
@EnabledOnOs(OS.WINDOWS)
class GameWindowsTest {

    private final Texts texts = new Texts();

    @Test
    void aNewGameReplacesARunningOneOnlyAfterAConfirmation() throws Exception {
        FxToolkit.run(() -> {
            final var controller = humanPlays();
            final var game = controller.game();
            controller.onMenu();
            button(controller, this.texts.get("menu.newGame")).fire();
            assertSame(game, controller.game());
            button(controller, this.texts.get("confirm.newGame.yes")).fire();
            assertNotEquals(game, controller.game());
            assertEquals(Phase.BIDDING, controller.game().phase());
        });
    }

    /** The menu opens "Über Skat" with the version, Java and JavaFX; "Schließen" goes back to the game. */
    @Test
    void theAboutWindowShowsTheVersionsAndClosesAgain() throws Exception {
        FxToolkit.run(() -> {
            final var controller = humanPlays();
            controller.onMenu();
            button(controller, this.texts.get("menu.about")).fire();
            final var shown = labels((Parent) controller.node().lookup(".about-panel"));
            final var info = AboutInfo.current();
            assertTrue(shown.contains(this.texts.get("about.version", info.version())), shown.toString());
            assertTrue(shown.contains(System.getProperty("java.version")), shown.toString());
            assertFalse(info.javaFx().isEmpty(), "JavaFX version unknown");
            assertTrue(shown.contains(info.javaFx()), shown.toString());
            assertTrue(shown.contains(info.operatingSystem()), shown.toString());
            assertFalse(shown.contains(this.texts.get("about.unknown")), shown.toString());
            button(controller, this.texts.get("button.close")).fire();
            assertNull(controller.node().lookup(".about-panel"));
        });
    }

    @Test
    void anotherDeckRenamesTheRunningGameAtOnce() throws Exception {
        FxToolkit.run(() -> {
            final var controller = humanWonBidding();
            controller.onPlayHand();
            controller.onDeclare(Declaration.hand(GameType.LEAVES));
            assertEquals("Grün-Spiel Hand", label(controller, "title"));
            controller.onSettings();
            choose(controller, this.texts.get("deck.FRENCH"));
            assertEquals("Pik-Spiel Hand", label(controller, "title"));
        });
    }

    @Test
    void theChosenStrengthIsStoredAndMarked() throws Exception {
        FxToolkit.run(() -> {
            final var settings = TableDriver.settings();
            final var controller = deal(SEED, settings);
            controller.onSettings();
            assertEquals(this.texts.get("strength.NORMAL"), choiceName(markedChoice(controller)));
            choose(controller, this.texts.get("strength.STRONG"));
            assertEquals(Strength.STRONG, settings.strength());
            assertEquals(this.texts.get("strength.STRONG"), choiceName(markedChoice(controller)));
        });
    }

    /** Presses the choice in the settings, a strength or a deck, that shows {@code name}. */
    private static void choose(final GameController controller, final String name) {
        for (final var node : controller.node().lookupAll(".strength-choice")) {
            final var choice = (Button) node;
            if (labels((Parent) choice.getGraphic()).contains(name)) {
                choice.fire();
            }
        }
    }

    /** The first marked choice in the settings; the strengths come before the decks. */
    private static Button markedChoice(final GameController controller) {
        return (Button) controller.node().lookup(".strength-choice.on");
    }

    private static String choiceName(final Button choice) {
        return ((Label) choice.getGraphic().lookup(".label")).getText();
    }

    /** The settings show samples of all decks; the cards on the table must not be decoded again. */
    @Test
    void openingTheSettingsKeepsTheDecodedCards() throws Exception {
        FxToolkit.run(() -> {
            final var controller = start(SEED);
            final var before = handImages(controller);
            controller.onSettings();
            controller.closeOverlay();
            final var after = handImages(controller);
            assertEquals(before.size(), after.size());
            for (var i = 0; i < before.size(); i++) {
                assertSame(before.get(i), after.get(i));
            }
        });
    }

    private static List<Image> handImages(final GameController controller) {
        final var images = new ArrayList<Image>();
        for (final var view : controller.node().lookupAll(".image-view")) {
            images.add(((ImageView) view).getImage());
        }
        assertFalse(images.isEmpty());
        return images;
    }

    @Test
    void whyOpensTheChapterOfTheSituation() throws Exception {
        FxToolkit.run(() -> {
            assertEquals(this.texts.get("rules.title.BIDDING"), openChapter(start(SEED)));
            final var controller = humanWonBidding();
            assertEquals(this.texts.get("rules.title.SKAT"), openChapter(controller));
            controller.onPlayHand();
            assertEquals(this.texts.get("rules.title.VALUE"), openChapter(controller));
            controller.onDeclare(Declaration.hand(GameType.LEAVES));
            assertEquals(this.texts.get("rules.title.FOLLOW"), openChapter(controller));
        });
    }

    private static String openChapter(final GameController controller) {
        controller.onWhy();
        final var chapter = ((Button) controller.node().lookup(".rules-chapter.on")).getText();
        controller.closeOverlay();
        return chapter;
    }

    @Test
    void afterTheGameAllTricksAndTheChapterOnWinningCanBeOpened() throws Exception {
        FxToolkit.run(() -> {
            final var controller = humanPlays();
            finish(controller);
            final var won = controller.game().result().isWon();
            assertTrue(labels(controller.node()).contains(this.texts.get(won ? "result.won" : "result.lost")));
            assertEquals(this.texts.get("rules.title.WINNING"), openChapter(controller));
            button(controller, this.texts.get("button.allTricks")).fire();
            final var shown = labels(controller.node());
            for (var i = 0; i < 10; i++) {
                final var number = (i + 1) + ". Stich für ";
                final var own = controller.game().tricks().get(i).winner() == controller.humanSeat();
                assertEquals(own, shown.contains(number + "dich"));
                assertTrue(shown.stream().anyMatch(text -> text.startsWith(number)));
            }
            assertTrue(shown.contains(this.texts.get("allTricks.skat", Card.totalPoints(controller.game().skat()))));
        });
    }

    @Test
    void theLastTrickCanBeLookedAtAgain() throws Exception {
        FxToolkit.run(() -> {
            final var controller = humanPlays();
            assertNull(button(controller, this.texts.get("button.lastTrick")));
            completeTrick(controller);
            controller.onCollect();
            button(controller, this.texts.get("button.lastTrick")).fire();
            final var trick = controller.game().tricks().get(0);
            final var sum = new Describe(this.texts).trickSum(trick.cards());
            final var own = trick.winner() == controller.humanSeat();
            assertTrue(labels(controller.node()).stream().anyMatch(text -> text.startsWith("Du ") == own
                    && text.endsWith("den Stich bekommen: " + sum + ".")));
        });
    }
}
