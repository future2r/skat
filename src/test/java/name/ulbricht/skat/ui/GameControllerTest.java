package name.ulbricht.skat.ui;

import static name.ulbricht.skat.TestCards.cards;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.function.Predicate;

import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import name.ulbricht.skat.ai.HandEvaluator;
import name.ulbricht.skat.ai.Strength;
import name.ulbricht.skat.engine.Game;
import name.ulbricht.skat.engine.Phase;
import name.ulbricht.skat.engine.Session;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.PlayerId;
import name.ulbricht.skat.model.Seat;
import name.ulbricht.skat.sound.Sound;

/**
 * Plays with the table like the player does, without a window and without sound. Runs on Windows
 * only, the target system: elsewhere the JavaFX toolkit needs a display.
 */
@EnabledOnOs(OS.WINDOWS)
class GameControllerTest {

    /** A deal in which the human wins the bidding. */
    private static final long SEED = 3;
    /** A deal in which a computer player plays alone if the human passes. */
    private static final long PARTNER_SEED = 5;

    private final Texts texts = new Texts();

    private static GameController start(final long seed) {
        final var controller = new GameController(seed, ScreenshotTool.settings(), ScreenshotTool.SILENT);
        controller.setAnimated(false);
        controller.start();
        ScreenshotTool.runComputers(controller);
        return controller;
    }

    /** The human says and holds everything until the bidding is won. */
    private static GameController humanWonBidding() {
        final var controller = start(SEED);
        while (controller.game().phase() == Phase.BIDDING) {
            controller.onBid(true);
            ScreenshotTool.runComputers(controller);
        }
        assertEquals(controller.humanSeat(), controller.game().declarer());
        return controller;
    }

    /** The human declares a suit game or Grand and it is the human's turn to play the first card. */
    private static GameController humanPlays() {
        final var controller = humanWonBidding();
        controller.onTakeSkat();
        controller.onTip();
        controller.onDiscard();
        controller.onDeclare(ScreenshotTool.declaration(controller.game()));
        ScreenshotTool.runComputers(controller);
        assertEquals(controller.humanSeat(), controller.game().actingSeat());
        return controller;
    }

    private static List<Card> humanHand(final GameController controller) {
        return new ArrayList<>(controller.game().hand(controller.humanSeat()));
    }

    private static String label(final GameController controller, final String styleClass) {
        return ((Label) controller.node().lookup("." + styleClass)).getText();
    }

    private static Button button(final GameController controller, final String text) {
        for (final var node : controller.node().lookupAll(".button")) {
            if (text.equals(((Button) node).getText())) {
                return (Button) node;
            }
        }
        return null;
    }

    private static int opponentPoints(final Game game) {
        var points = 0;
        for (final var seat : Seat.values()) {
            points += seat == game.declarer() ? 0 : game.trickPoints(seat);
        }
        return points;
    }

    @Test
    void aThirdCardReplacesTheFirstOfTheSelection() throws Exception {
        FxToolkit.call(() -> {
            final var controller = humanWonBidding();
            controller.onTakeSkat();
            final var discard = this.texts.get("button.discard");
            final var hand = humanHand(controller);
            assertTrue(button(controller, discard).isDisabled());
            controller.onCard(hand.get(0));
            assertTrue(button(controller, discard).isDisabled());
            controller.onCard(hand.get(1));
            controller.onCard(hand.get(2));
            assertFalse(button(controller, discard).isDisabled());
            controller.onDiscard();
            assertEquals(List.of(hand.get(1), hand.get(2)), controller.game().skat());
            return null;
        });
    }

    @Test
    void aSecondClickTakesACardOutOfTheSelection() throws Exception {
        FxToolkit.call(() -> {
            final var controller = humanWonBidding();
            controller.onTakeSkat();
            final var hand = humanHand(controller);
            controller.onCard(hand.get(0));
            controller.onCard(hand.get(1));
            controller.onCard(hand.get(0));
            assertTrue(button(controller, this.texts.get("button.discard")).isDisabled());
            controller.onCard(hand.get(2));
            controller.onDiscard();
            assertEquals(List.of(hand.get(1), hand.get(2)), controller.game().skat());
            return null;
        });
    }

    @Test
    void theTipStaysUntilTheNextMove() throws Exception {
        FxToolkit.call(() -> {
            final var controller = humanWonBidding();
            controller.onTip();
            assertTrue(label(controller, "hint-text").startsWith("Tipp:"));
            controller.onTakeSkat();
            assertFalse(label(controller, "hint-text").startsWith("Tipp:"));
            return null;
        });
    }

    @Test
    void theOwnCardCanBeTakenBackUntilTheNextPlayerHasPlayed() throws Exception {
        FxToolkit.call(() -> {
            final var controller = humanPlays();
            final var before = Set.copyOf(humanHand(controller));
            final var takeBack = this.texts.get("button.takeBack");
            controller.onCard(controller.game().playableCards().get(0));
            assertNotEquals(before, Set.copyOf(humanHand(controller)));
            button(controller, takeBack).fire();
            assertEquals(before, Set.copyOf(humanHand(controller)));
            assertEquals(controller.humanSeat(), controller.game().actingSeat());

            controller.onCard(controller.game().playableCards().get(0));
            assertTrue(controller.isComputerTurn());
            controller.computerStep();
            assertNull(button(controller, takeBack));
            return null;
        });
    }

    @Test
    void aNewGameReplacesARunningOneOnlyAfterAConfirmation() throws Exception {
        FxToolkit.call(() -> {
            final var controller = humanPlays();
            final var game = controller.game();
            controller.onMenu();
            button(controller, this.texts.get("menu.newGame")).fire();
            assertSame(game, controller.game());
            button(controller, this.texts.get("confirm.newGame.yes")).fire();
            assertNotEquals(game, controller.game());
            assertEquals(Phase.BIDDING, controller.game().phase());
            return null;
        });
    }

    @Test
    void announcementsBelongToTheDeclaredHandGame() throws Exception {
        FxToolkit.call(() -> {
            final var controller = humanWonBidding();
            controller.onPlayHand();
            controller.onMoreAnnouncements();
            button(controller, this.texts.get("declare.schneider")).fire();
            ((Button) controller.node().lookup(".game-button")).fire();
            assertEquals(new Declaration(GameType.ACORNS, true, true, false, false), controller.game().declaration());
            return null;
        });
    }

    @Test
    void aCardClickedDuringTheBiddingChangesNothing() throws Exception {
        FxToolkit.call(() -> {
            final var controller = start(SEED);
            final var hand = humanHand(controller);
            controller.onCard(hand.get(0));
            assertEquals(hand, humanHand(controller));
            assertEquals(Phase.BIDDING, controller.game().phase());
            return null;
        });
    }

    /** One trump and three plain suits need the most room: a long label above a single card. */
    @Test
    void theLabelOfASingleTrumpIsNotCut() throws Exception {
        FxToolkit.call(() -> {
            final var screen = new TableScreen();
            final var scene = new Scene(screen.node(), TableScreen.WIDTH, TableScreen.HEIGHT);
            scene.getStylesheets().add(MainWindow.class.getResource("skat.css").toExternalForm());
            final var describe = new Describe(this.texts);
            final var labels = new ArrayList<String>();
            final var views = new ArrayList<List<CardView>>();
            for (final var group : HandGrouping.group(cards("bU aA aK aO lA lK lO hA hK hO"), GameType.BELLS)) {
                labels.add(describe.groupLabel(group, GameType.BELLS));
                final var row = new ArrayList<CardView>();
                for (final var card : group.cards()) {
                    row.add(new CardView(card, TableScreen.HAND_CARD, this.texts, CardDeck.CLEAR));
                }
                views.add(row);
            }
            screen.setHand(labels, views);
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            for (final var node : screen.node().lookupAll(".group-label")) {
                final var shown = ((Text) node.lookup(".text")).getText();
                assertEquals(((Label) node).getText(), shown.replace('\n', ' '));
            }
            return null;
        });
    }

    @Test
    void thePartnersOfTheHumanAreShownWhenAComputerPlaysAlone() throws Exception {
        FxToolkit.call(() -> {
            final var controller = start(SEED);
            for (var attempt = 0; attempt < 20 && controller.game().declarer() == null; attempt++) {
                if (controller.game().phase() == Phase.PASSED_IN) {
                    controller.onNextGame();
                    ScreenshotTool.runComputers(controller);
                }
                while (controller.game().phase() == Phase.BIDDING) {
                    controller.onBid(false);
                    ScreenshotTool.runComputers(controller);
                }
            }
            ScreenshotTool.runComputers(controller);
            final var badges = new ArrayList<String>();
            for (final var node : controller.node().lookupAll(".team-badge")) {
                badges.add(((Label) node).getText());
            }
            assertEquals(Set.of(this.texts.get("team.declarer"), this.texts.get("team.partner")), Set.copyOf(badges));
            assertTrue(label(controller, "pill").startsWith("Ihr beide: 0 · "));
            return null;
        });
    }

    /** The sliding trick belongs to the old game and must not touch a new one. */
    @Test
    void aNewGameWhileATrickSlidesStaysUntouched() throws Exception {
        final var controller = FxToolkit.call(() -> {
            final var playing = humanPlays();
            while (playing.game().phase() == Phase.PLAYING) {
                if (playing.isComputerTurn()) {
                    playing.computerStep();
                } else {
                    playing.onCard(playing.game().playableCards().get(0));
                }
            }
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
        FxToolkit.call(() -> {
            assertSame(game, controller.game());
            assertEquals(Phase.BIDDING, game.phase());
            assertTrue(game.tricks().isEmpty());
            controller.onMenu();
            return null;
        });
    }

    /** The menu opens "Über Skat" with the version, Java and JavaFX; "Schließen" goes back to the game. */
    @Test
    void theAboutWindowShowsTheVersionsAndClosesAgain() throws Exception {
        FxToolkit.call(() -> {
            final var controller = humanPlays();
            controller.onMenu();
            button(controller, this.texts.get("menu.about")).fire();
            final var texts = new HashSet<String>();
            for (final var node : controller.node().lookup(".about-panel").lookupAll(".label")) {
                texts.add(((Label) node).getText());
            }
            final var info = AboutInfo.current();
            assertTrue(texts.contains(this.texts.get("about.version", info.version())), texts.toString());
            assertTrue(texts.contains(System.getProperty("java.version")), texts.toString());
            assertFalse(info.javaFx().isEmpty(), "JavaFX version unknown");
            assertTrue(texts.contains(info.javaFx()), texts.toString());
            assertTrue(texts.contains(info.operatingSystem()), texts.toString());
            assertFalse(texts.contains(this.texts.get("about.unknown")), texts.toString());
            button(controller, this.texts.get("button.close")).fire();
            assertNull(controller.node().lookup(".about-panel"));
            return null;
        });
    }

    @Test
    void anotherDeckRenamesTheRunningGameAtOnce() throws Exception {
        FxToolkit.call(() -> {
            final var controller = humanWonBidding();
            controller.onPlayHand();
            controller.onDeclare(Declaration.hand(GameType.LEAVES));
            assertEquals("Grün-Spiel Hand", label(controller, "title"));
            controller.onSettings();
            for (final var node : controller.node().lookupAll(".strength-choice")) {
                for (final var text : ((Button) node).getGraphic().lookupAll(".label")) {
                    if (this.texts.get("deck.FRENCH").equals(((Label) text).getText())) {
                        ((Button) node).fire();
                    }
                }
            }
            assertEquals("Pik-Spiel Hand", label(controller, "title"));
            return null;
        });
    }

    @Test
    void whyOpensTheChapterOfTheSituation() throws Exception {
        FxToolkit.call(() -> {
            assertEquals(this.texts.get("rules.title.BIDDING"), openChapter(start(SEED)));
            final var controller = humanWonBidding();
            assertEquals(this.texts.get("rules.title.SKAT"), openChapter(controller));
            controller.onPlayHand();
            assertEquals(this.texts.get("rules.title.VALUE"), openChapter(controller));
            controller.onDeclare(Declaration.hand(GameType.LEAVES));
            assertEquals(this.texts.get("rules.title.FOLLOW"), openChapter(controller));
            return null;
        });
    }

    private static String openChapter(final GameController controller) {
        controller.onWhy();
        final var chapter = ((Button) controller.node().lookup(".rules-chapter.on")).getText();
        controller.closeOverlay();
        return chapter;
    }

    /** Waits until {@code condition}, checked on the JavaFX thread, holds. */
    private static void await(final Callable<Boolean> condition) throws Exception {
        final var end = System.nanoTime() + 10_000_000_000L;
        while (!FxToolkit.call(condition)) {
            assertTrue(System.nanoTime() < end, "Waited too long");
            Thread.sleep(50);
        }
    }

    @Test
    void theComputerPlayersWaitWhileAWindowIsOpen() throws Exception {
        final var controller = FxToolkit.call(() -> {
            final var started = new GameController(SEED, ScreenshotTool.settings(), ScreenshotTool.SILENT);
            started.start();
            assertTrue(started.isComputerTurn());
            started.onMenu();
            return started;
        });
        final var acting = FxToolkit.call(() -> controller.game().actingSeat());
        Thread.sleep(1500);
        assertEquals(acting, FxToolkit.call(() -> controller.game().actingSeat()));
        FxToolkit.call(() -> {
            controller.closeOverlay();
            return null;
        });
        await(() -> controller.game().actingSeat() != acting);
    }

    @Test
    void aCompleteTrickIsCollectedWithoutAClick() throws Exception {
        final var controller = FxToolkit.call(() -> {
            final var playing = humanPlays();
            while (playing.game().phase() == Phase.PLAYING) {
                if (playing.isComputerTurn()) {
                    playing.computerStep();
                } else {
                    playing.onCard(playing.game().playableCards().get(0));
                }
            }
            return playing;
        });
        await(() -> controller.game().tricks().size() == 1);
    }

    /** The human gets a hand for Null ouvert; the button marked by the tip declares exactly that. */
    @Test
    void theTipForNullOuvertMarksTheButtonThatDeclaresIt() throws Exception {
        FxToolkit.call(() -> {
            final var controller = start(seedOf(HandEvaluator::isSafeNull));
            while (controller.game().phase() == Phase.BIDDING) {
                controller.onBid(true);
                ScreenshotTool.runComputers(controller);
            }
            assertEquals(controller.humanSeat(), controller.game().declarer());
            controller.onPlayHand();
            controller.onTip();
            ((Button) controller.node().lookup(".game-button.tip")).fire();
            assertEquals(new Declaration(GameType.NULL, true, false, false, true), controller.game().declaration());
            return null;
        });
    }

    @Test
    void theBiddingHelpNamesTheValuesWithAndWithoutTheSkat() throws Exception {
        FxToolkit.call(() -> {
            assertBiddingHelp("bid.help.weak", hand -> HandEvaluator.maxBidWithHand(hand) == 0);
            assertBiddingHelp("bid.help.reach", hand -> HandEvaluator.maxBid(hand) == 22
                    && HandEvaluator.maxBidWithHand(hand) == 22, 22);
            assertBiddingHelp("bid.help.reachHand", hand -> HandEvaluator.maxBid(hand) == 22
                    && HandEvaluator.maxBidWithHand(hand) == 33, 33, 22);
            assertBiddingHelp("bid.help.onlyHand", hand -> HandEvaluator.maxBid(hand) == 0
                    && HandEvaluator.maxBidWithHand(hand) == 59, 59);
            return null;
        });
    }

    private void assertBiddingHelp(final String key, final Predicate<List<Card>> hand, final Object... values) {
        final var controller = start(seedOf(hand));
        final var helpBox = (Parent) controller.node().lookup(".help-box");
        assertEquals(this.texts.get(key, values), ((Label) helpBox.getChildrenUnmodifiable().get(1)).getText());
    }

    /** Looks for a first deal whose hand for the human fits {@code condition}, with the human asked to bid. */
    private static long seedOf(final Predicate<List<Card>> condition) {
        for (long seed = 0; seed < 100_000; seed++) {
            final var session = new Session(seed, PlayerId.RIGHT);
            final var game = session.startGame();
            if (condition.test(game.hand(session.seatOf(PlayerId.HUMAN)))) {
                final var controller = start(seed);
                if (controller.game().actingSeat() == controller.humanSeat()) {
                    return seed;
                }
            }
        }
        throw new AssertionError("No such deal");
    }

    /** If the top bar is too narrow, the bid is left out first, then the trick; nothing is cut short. */
    @Test
    void aNarrowTopBarLeavesOutTheLastItemsFirst() throws Exception {
        FxToolkit.call(() -> {
            final var items = List.of("Du und Ludwig gegen Richard", "Stich 10 von 10", "Gereizt: 120");
            final var title = "Schellen-Spiel Hand Schneider angesagt";
            final var wide = shownInTopBar(TableScreen.MAX_WIDTH, title, items);
            final var narrow = shownInTopBar(TableScreen.WIDTH, title, items);
            assertTrue(narrow.size() < wide.size(), narrow + " / " + wide);
            assertEquals(items.subList(0, narrow.size()), narrow);
            assertEquals(items.subList(0, wide.size()), wide);
            return null;
        });
    }

    private static List<String> shownInTopBar(final double width, final String title, final List<String> items) {
        final var screen = new TableScreen();
        final var scene = new Scene(screen.node(), width, TableScreen.HEIGHT);
        scene.getStylesheets().add(MainWindow.class.getResource("skat.css").toExternalForm());
        screen.setTopBar(title, items, "Ihr beide: 100 · Richard: 20", new Button("Ton an"), new Button("Menü"));
        scene.getRoot().applyCss();
        scene.getRoot().layout();
        final var shown = new ArrayList<String>();
        for (final var node : ((Parent) screen.node().lookup(".top-bar")).getChildrenUnmodifiable()) {
            if (node instanceof Label) {
                final var label = (Label) node;
                assertTrue(label.getWidth() >= label.prefWidth(-1) - 0.5, "Cut: " + label.getText());
                if (items.contains(label.getText())) {
                    shown.add(label.getText());
                }
            }
        }
        return shown;
    }

    /** Cards that were never played in a lost Null count for nobody. */
    @Test
    void aNullLostEarlyShowsOnlyThePointsOfThePlayedTricks() throws Exception {
        FxToolkit.call(() -> {
            final var controller = humanWonBidding();
            final var game = controller.game();
            controller.onTakeSkat();
            controller.onTip();
            controller.onDiscard();
            controller.onDeclare(Declaration.of(GameType.NULL));
            finish(controller);
            assertTrue(game.tricks().size() < 10, "The Null game was not lost early");
            assertEquals(this.texts.get("points.declarer", game.result().declarerPoints(), opponentPoints(game)),
                    label(controller, "pill"));
            return null;
        });
    }

    /** The settings show samples of all decks; the cards on the table must not be decoded again. */
    @Test
    void openingTheSettingsKeepsTheDecodedCards() throws Exception {
        FxToolkit.call(() -> {
            final var controller = start(SEED);
            final var before = handImages(controller);
            controller.onSettings();
            controller.closeOverlay();
            final var after = handImages(controller);
            assertEquals(before.size(), after.size());
            for (var i = 0; i < before.size(); i++) {
                assertSame(before.get(i), after.get(i));
            }
            return null;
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

    private static GameController start(final long seed, final Settings settings) {
        final var controller = new GameController(seed, settings, ScreenshotTool.SILENT);
        controller.setAnimated(false);
        controller.start();
        return controller;
    }

    @Test
    void theSoundButtonSwitchesAndStoresTheSound() throws Exception {
        FxToolkit.call(() -> {
            final var settings = ScreenshotTool.settings();
            final var controller = start(SEED, settings);
            button(controller, this.texts.get("sound.on")).fire();
            assertFalse(settings.isSoundOn());
            assertNull(button(controller, this.texts.get("sound.on")));
            button(controller, this.texts.get("sound.off")).fire();
            assertTrue(settings.isSoundOn());
            return null;
        });
    }

    /** "Your turn" sounds only after a computer player's move, the tune for the result exactly once. */
    @Test
    void everyStepOfAGameHasItsSounds() throws Exception {
        FxToolkit.call(() -> {
            final var heard = new ArrayList<Sound>();
            final var controller = new GameController(PARTNER_SEED, ScreenshotTool.settings(), heard::add);
            controller.setAnimated(false);
            controller.start();
            assertEquals(List.of(), heard);
            final var game = controller.game();
            var ownTricks = 0;
            while (game.phase() != Phase.FINISHED) {
                heard.clear();
                final var expected = new ArrayList<Sound>();
                final var playing = game.phase() == Phase.PLAYING;
                if (game.phase() == Phase.TRICK_COMPLETE) {
                    controller.onCollect();
                    expected.add(Sound.COLLECT);
                    ownTricks += game.actingSeat() == controller.humanSeat() ? 1 : 0;
                } else if (controller.isComputerTurn()) {
                    controller.computerStep();
                    if (playing) {
                        expected.add(Sound.CARD);
                    }
                    if (game.actingSeat() == controller.humanSeat()) {
                        expected.add(Sound.TURN);
                    }
                } else if (game.phase() == Phase.BIDDING) {
                    controller.onBid(false);
                } else {
                    controller.onCard(game.playableCards().get(0));
                    expected.add(Sound.CARD);
                }
                if (game.phase() == Phase.FINISHED) {
                    // The human is an opponent of the declarer.
                    expected.add(game.result().isWon() ? Sound.LOST : Sound.WON);
                }
                assertEquals(expected, heard);
            }
            assertTrue(ownTricks > 0);
            heard.clear();
            controller.onMenu();
            controller.closeOverlay();
            assertEquals(List.of(), heard);
            return null;
        });
    }

    @Test
    void withTheSoundSwitchedOffNothingIsPlayed() throws Exception {
        FxToolkit.call(() -> {
            final var heard = new ArrayList<Sound>();
            final var settings = ScreenshotTool.settings();
            settings.setSoundOn(false);
            final var controller = new GameController(PARTNER_SEED, settings, heard::add);
            controller.setAnimated(false);
            controller.start();
            while (controller.game().phase() == Phase.BIDDING) {
                controller.onBid(false);
                ScreenshotTool.runComputers(controller);
            }
            finish(controller);
            assertEquals(List.of(), heard);
            return null;
        });
    }

    @Test
    void theTipFrameIsYellowEvenOnAGameBelowTheBid() throws Exception {
        FxToolkit.call(() -> {
            final var button = new Button();
            button.getStyleClass().addAll("game-button", "weak", "tip");
            final var scene = new Scene(new StackPane(button));
            scene.getStylesheets().add(MainWindow.class.getResource("skat.css").toExternalForm());
            button.applyCss();
            assertEquals(Color.web("#ffc400"), button.getBorder().getStrokes().get(0).getTopStroke());
            return null;
        });
    }

    @Test
    void theChosenStrengthIsStoredAndMarked() throws Exception {
        FxToolkit.call(() -> {
            final var settings = ScreenshotTool.settings();
            final var controller = start(SEED, settings);
            controller.onSettings();
            assertEquals(this.texts.get("strength.NORMAL"), choiceName(markedChoice(controller)));
            for (final var node : controller.node().lookupAll(".strength-choice")) {
                if (this.texts.get("strength.STRONG").equals(choiceName((Button) node))) {
                    ((Button) node).fire();
                }
            }
            assertEquals(Strength.STRONG, settings.strength());
            assertEquals(this.texts.get("strength.STRONG"), choiceName(markedChoice(controller)));
            return null;
        });
    }

    /** The first marked choice in the settings; the strengths come before the decks. */
    private static Button markedChoice(final GameController controller) {
        return (Button) controller.node().lookup(".strength-choice.on");
    }

    private static String choiceName(final Button choice) {
        return ((Label) choice.getGraphic().lookup(".label")).getText();
    }

    /** Plays the running game to its end; the human always plays the first allowed card. */
    private static void finish(final GameController controller) {
        final var game = controller.game();
        while (game.phase() != Phase.FINISHED) {
            if (game.phase() == Phase.TRICK_COMPLETE) {
                controller.onCollect();
            } else if (controller.isComputerTurn()) {
                controller.computerStep();
            } else {
                controller.onCard(game.playableCards().get(0));
            }
        }
    }

    private static Set<String> labels(final GameController controller) {
        final var shown = new HashSet<String>();
        for (final var node : controller.node().lookupAll(".label")) {
            shown.add(((Label) node).getText());
        }
        return shown;
    }

    /** The partners win when the computer player that plays alone loses, and the other way round. */
    @Test
    void theResultIsShownFromTheHumansSide() throws Exception {
        FxToolkit.call(() -> {
            final var seen = new HashSet<Boolean>();
            for (long seed = 0; seed < 200 && seen.size() < 2; seed++) {
                final var controller = start(seed);
                while (controller.game().phase() == Phase.BIDDING) {
                    controller.onBid(false);
                    ScreenshotTool.runComputers(controller);
                }
                if (controller.game().phase() == Phase.PASSED_IN) {
                    continue;
                }
                finish(controller);
                final var declarerWon = controller.game().result().isWon();
                seen.add(declarerWon);
                final var shown = labels(controller);
                assertEquals(declarerWon, shown.contains(this.texts.get("result.lost")));
                assertEquals(!declarerWon, shown.contains(this.texts.get("result.won")));
            }
            assertEquals(Set.of(true, false), seen);
            return null;
        });
    }

    @Test
    void afterTheGameAllTricksAndTheChapterOnWinningCanBeOpened() throws Exception {
        FxToolkit.call(() -> {
            final var controller = humanPlays();
            finish(controller);
            final var won = controller.game().result().isWon();
            assertTrue(labels(controller).contains(this.texts.get(won ? "result.won" : "result.lost")));
            assertEquals(this.texts.get("rules.title.WINNING"), openChapter(controller));
            button(controller, this.texts.get("button.allTricks")).fire();
            final var shown = labels(controller);
            for (var i = 0; i < 10; i++) {
                final var number = (i + 1) + ". Stich für ";
                final var own = controller.game().tricks().get(i).winner() == controller.humanSeat();
                assertEquals(own, shown.contains(number + "dich"));
                assertTrue(shown.stream().anyMatch(text -> text.startsWith(number)));
            }
            assertTrue(shown.contains(this.texts.get("allTricks.skat", Card.totalPoints(controller.game().skat()))));
            return null;
        });
    }

    @Test
    void theLastTrickCanBeLookedAtAgain() throws Exception {
        FxToolkit.call(() -> {
            final var controller = humanPlays();
            assertNull(button(controller, this.texts.get("button.lastTrick")));
            while (controller.game().tricks().isEmpty()) {
                if (controller.game().phase() == Phase.TRICK_COMPLETE) {
                    controller.onCollect();
                } else if (controller.isComputerTurn()) {
                    controller.computerStep();
                } else {
                    controller.onCard(controller.game().playableCards().get(0));
                }
            }
            button(controller, this.texts.get("button.lastTrick")).fire();
            final var trick = controller.game().tricks().get(0);
            final var sum = new Describe(this.texts).trickSum(trick.cards());
            final var own = trick.winner() == controller.humanSeat();
            assertTrue(labels(controller).stream().anyMatch(text -> text.endsWith("den Stich bekommen: " + sum + ".")
                    && text.startsWith("Du ") == own));
            return null;
        });
    }

    @Test
    void aComputerPlayersCardsLieOpenInNullOuvert() throws Exception {
        FxToolkit.call(() -> {
            for (long seed = 0; seed < 100_000; seed++) {
                final var session = new Session(seed, PlayerId.RIGHT);
                final var game = session.startGame();
                if (!HandEvaluator.isSafeNull(game.hand(session.seatOf(PlayerId.LEFT)))) {
                    continue;
                }
                final var controller = start(seed);
                while (controller.game().phase() == Phase.BIDDING) {
                    controller.onBid(false);
                    ScreenshotTool.runComputers(controller);
                }
                final var declaration = controller.game().declaration();
                if (declaration != null && declaration.isOuvert()) {
                    final var open = controller.game().hand(controller.game().declarer()).size();
                    assertTrue(open >= 9);
                    assertEquals(open, openCards(controller.node()));
                    return null;
                }
            }
            throw new AssertionError("No Null ouvert");
        });
    }

    private static int openCards(final Parent parent) {
        var count = 0;
        for (final var node : parent.getChildrenUnmodifiable()) {
            if (node instanceof CardView) {
                count += ((CardView) node).getPrefWidth() == TableScreen.OPEN_CARD ? 1 : 0;
            } else if (node instanceof Parent) {
                count += openCards((Parent) node);
            }
        }
        return count;
    }

    /** The table keeps its height, grows in width up to 16:9 and shrinks as a whole in a narrow window. */
    @Test
    void theTableFollowsTheWindowSize() throws Exception {
        FxToolkit.call(() -> {
            assertTable(TableScreen.WIDTH / 2, TableScreen.HEIGHT, 0.5, TableScreen.WIDTH);
            assertTable(1200, TableScreen.HEIGHT, 1, 1200);
            assertTable(4000, TableScreen.HEIGHT * 2, 2, TableScreen.MAX_WIDTH);
            return null;
        });
    }

    private static void assertTable(final double windowWidth, final double windowHeight, final double scale,
            final double tableWidth) {
        final var screen = new TableScreen();
        final var scene = new Scene(screen.node(), windowWidth, windowHeight);
        scene.getRoot().applyCss();
        scene.getRoot().layout();
        final var table = (Region) screen.node().lookup(".table");
        assertEquals(scale, table.getTransforms().get(0).getMxx(), 0.001);
        assertEquals(tableWidth, table.getPrefWidth(), 0.001);
    }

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

    private static void layout(final GameController controller) {
        controller.node().applyCss();
        controller.node().layout();
    }

    /** After "Hand spielen" the button for Null lies at the same place. */
    @Test
    void theSecondClickOfADoubleClickPressesNothing() throws Exception {
        FxToolkit.call(() -> {
            final var controller = humanWonBidding();
            MainWindow.createScene(controller, TableScreen.WIDTH, TableScreen.HEIGHT);
            layout(controller);
            mouse(button(controller, this.texts.get("button.playHand")), MouseButton.PRIMARY, 1);
            assertEquals(Phase.DECLARATION, controller.game().phase());
            layout(controller);
            final var acorns = controller.node().lookup(".game-button");
            mouse(acorns, MouseButton.PRIMARY, 2);
            assertEquals(Phase.DECLARATION, controller.game().phase());
            mouse(acorns, MouseButton.PRIMARY, 1);
            assertEquals(Phase.PLAYING, controller.game().phase());
            return null;
        });
    }

    @Test
    void onlyTheLeftMouseButtonPlaysACard() throws Exception {
        FxToolkit.call(() -> {
            final var controller = humanPlays();
            final var card = controller.node().lookup(".clickable");
            mouse(card, MouseButton.SECONDARY, 1);
            assertEquals(controller.humanSeat(), controller.game().actingSeat());
            mouse(card, MouseButton.PRIMARY, 1);
            assertNotEquals(controller.humanSeat(), controller.game().actingSeat());
            return null;
        });
    }

    @Test
    void theKeyboardStaysInAnOpenWindow() throws Exception {
        FxToolkit.call(() -> {
            final var controller = start(SEED);
            final var scene = MainWindow.createScene(controller, TableScreen.WIDTH, TableScreen.HEIGHT);
            layout(controller);
            button(controller, this.texts.get("button.pass")).requestFocus();
            assertSame(button(controller, this.texts.get("button.pass")), scene.getFocusOwner());
            controller.onMenu();
            layout(controller);
            final var menu = controller.node().lookup(".menu-panel");
            final var reached = new HashSet<Node>();
            for (var i = 0; i < 12; i++) {
                key(scene.getFocusOwner(), KeyCode.TAB);
                assertTrue(menu.lookupAll(".button").contains(scene.getFocusOwner()), "" + scene.getFocusOwner());
                reached.add(scene.getFocusOwner());
            }
            assertEquals(menu.lookupAll(".button").size(), reached.size());
            return null;
        });
    }

    /** The pressed button is gone afterwards; the next key must not reach the sound button instead. */
    @Test
    void afterAMoveWithTheKeyboardNoButtonIsChosen() throws Exception {
        FxToolkit.call(() -> {
            final var settings = ScreenshotTool.settings();
            final var controller = start(SEED, settings);
            final var scene = MainWindow.createScene(controller, TableScreen.WIDTH, TableScreen.HEIGHT);
            ScreenshotTool.runComputers(controller);
            layout(controller);
            final var bid = controller.game().currentBid();
            key(scene.getFocusOwner(), KeyCode.TAB);
            final var answer = (Button) scene.getFocusOwner();
            assertTrue(answer.getStyleClass().contains("go"), "Tab starts with the panel in the middle");
            key(answer, KeyCode.SPACE);
            assertNotEquals(bid, controller.game().currentBid());
            assertFalse(scene.getFocusOwner() instanceof Button);
            key(scene.getFocusOwner(), KeyCode.SPACE);
            assertTrue(settings.isSoundOn());
            return null;
        });
    }

    @Test
    void theButtonChosenWithTheKeyboardIsVisible() throws Exception {
        FxToolkit.call(() -> {
            final var controller = humanWonBidding();
            controller.onTip();
            MainWindow.createScene(controller, TableScreen.WIDTH, TableScreen.HEIGHT);
            layout(controller);
            assertNotNull(controller.node().lookup(".button.tip"));
            for (final var node : controller.node().lookupAll(".button")) {
                // Without a window in front no node is really focused.
                node.pseudoClassStateChanged(PseudoClass.getPseudoClass("focused"), true);
                node.applyCss();
                assertEquals(Color.web("#1a73e8"), ((DropShadow) node.getEffect()).getColor());
            }
            return null;
        });
    }

    @Test
    void theKeyboardIsBlockedWhileATrickSlides() throws Exception {
        FxToolkit.call(() -> {
            final var screen = new TableScreen();
            final var pressed = new ArrayList<String>();
            final var sound = new Button("Ton an");
            sound.setOnAction(event -> pressed.add("sound"));
            final var scene = new Scene(screen.node(), TableScreen.WIDTH, TableScreen.HEIGHT);
            screen.setTopBar("Grand", List.of(), null, sound, new Button("Menü"));
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            screen.setInputBlocked(true);
            sound.requestFocus();
            key(sound, KeyCode.SPACE);
            assertEquals(List.of(), pressed);
            screen.setInputBlocked(false);
            key(sound, KeyCode.SPACE);
            assertEquals(List.of("sound"), pressed);
            return null;
        });
    }
}
