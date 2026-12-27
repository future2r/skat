package name.ulbricht.skat.ui;

import static name.ulbricht.skat.ui.TableDriver.SEED;
import static name.ulbricht.skat.ui.TableDriver.acceptEveryBid;
import static name.ulbricht.skat.ui.TableDriver.button;
import static name.ulbricht.skat.ui.TableDriver.finish;
import static name.ulbricht.skat.ui.TableDriver.humanHand;
import static name.ulbricht.skat.ui.TableDriver.humanPlays;
import static name.ulbricht.skat.ui.TableDriver.humanWonBidding;
import static name.ulbricht.skat.ui.TableDriver.label;
import static name.ulbricht.skat.ui.TableDriver.labels;
import static name.ulbricht.skat.ui.TableDriver.passBidding;
import static name.ulbricht.skat.ui.TableDriver.runComputers;
import static name.ulbricht.skat.ui.TableDriver.start;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import name.ulbricht.skat.ai.HandEvaluator;
import name.ulbricht.skat.engine.Game;
import name.ulbricht.skat.engine.Phase;
import name.ulbricht.skat.engine.Session;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.PlayerId;
import name.ulbricht.skat.model.Seat;

/**
 * Plays with the table like the player does: bidding, skat, announcement, tricks and the end of a
 * game. Runs on Windows only, the target system: elsewhere the JavaFX toolkit needs a display.
 */
@EnabledOnOs(OS.WINDOWS)
class GameControllerTest {

    private final Texts texts = new Texts();

    @Test
    void aThirdCardReplacesTheFirstOfTheSelection() throws Exception {
        FxToolkit.run(() -> {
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
        });
    }

    @Test
    void aSecondClickTakesACardOutOfTheSelection() throws Exception {
        FxToolkit.run(() -> {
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
        });
    }

    @Test
    void theTipStaysUntilTheNextMove() throws Exception {
        FxToolkit.run(() -> {
            final var controller = humanWonBidding();
            controller.onTip();
            assertTrue(label(controller, "hint-text").startsWith("Tipp:"));
            controller.onTakeSkat();
            assertFalse(label(controller, "hint-text").startsWith("Tipp:"));
        });
    }

    @Test
    void theOwnCardCanBeTakenBackUntilTheNextPlayerHasPlayed() throws Exception {
        FxToolkit.run(() -> {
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
        });
    }

    @Test
    void announcementsBelongToTheDeclaredHandGame() throws Exception {
        FxToolkit.run(() -> {
            final var controller = humanWonBidding();
            controller.onPlayHand();
            controller.onMoreAnnouncements();
            button(controller, this.texts.get("declare.schneider")).fire();
            ((Button) controller.node().lookup(".game-button")).fire();
            assertEquals(Declaration.hand(GameType.ACORNS).withSchneider(), controller.game().declaration());
        });
    }

    @Test
    void aCardClickedDuringTheBiddingChangesNothing() throws Exception {
        FxToolkit.run(() -> {
            final var controller = start(SEED);
            final var hand = humanHand(controller);
            controller.onCard(hand.get(0));
            assertEquals(hand, humanHand(controller));
            assertEquals(Phase.BIDDING, controller.game().phase());
        });
    }

    /** The human gets a hand for Null ouvert; the button marked by the tip declares exactly that. */
    @Test
    void theTipForNullOuvertMarksTheButtonThatDeclaresIt() throws Exception {
        FxToolkit.run(() -> {
            final var controller = start(seedOf(HandEvaluator::isSafeNull));
            acceptEveryBid(controller);
            assertEquals(controller.humanSeat(), controller.game().declarer());
            controller.onPlayHand();
            controller.onTip();
            ((Button) controller.node().lookup(".game-button.tip")).fire();
            assertEquals(Declaration.hand(GameType.NULL).withOuvert(), controller.game().declaration());
        });
    }

    @Test
    void theBiddingHelpNamesTheValuesWithAndWithoutTheSkat() throws Exception {
        FxToolkit.run(() -> {
            assertBiddingHelp("bid.help.weak", hand -> HandEvaluator.maxBidWithHand(hand) == 0);
            assertBiddingHelp("bid.help.reach", hand -> HandEvaluator.maxBid(hand) == 22
                    && HandEvaluator.maxBidWithHand(hand) == 22, 22);
            assertBiddingHelp("bid.help.reachHand", hand -> HandEvaluator.maxBid(hand) == 22
                    && HandEvaluator.maxBidWithHand(hand) == 33, 33, 22);
            assertBiddingHelp("bid.help.onlyHand", hand -> HandEvaluator.maxBid(hand) == 0
                    && HandEvaluator.maxBidWithHand(hand) == 59, 59);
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

    @Test
    void thePartnersOfTheHumanAreShownWhenAComputerPlaysAlone() throws Exception {
        FxToolkit.run(() -> {
            final var controller = start(SEED);
            for (var attempt = 0; attempt < 20 && controller.game().declarer() == null; attempt++) {
                if (controller.game().phase() == Phase.PASSED_IN) {
                    controller.onNextGame();
                    runComputers(controller);
                }
                passBidding(controller);
            }
            runComputers(controller);
            final var badges = new ArrayList<String>();
            for (final var node : controller.node().lookupAll(".team-badge")) {
                badges.add(((Label) node).getText());
            }
            assertEquals(Set.of(this.texts.get("team.declarer"), this.texts.get("team.partner")), Set.copyOf(badges));
            assertTrue(label(controller, "pill").startsWith("Ihr beide: 0 · "));
        });
    }

    @Test
    void aComputerPlayersCardsLieOpenInNullOuvert() throws Exception {
        FxToolkit.run(() -> {
            final var controller = nullOuvertOfAComputerPlayer();
            final var game = controller.game();
            final var open = game.hand(game.declarer()).size();
            assertTrue(open >= 9);
            assertEquals(open, openCards(controller.node()));
        });
    }

    /** Looks for a deal in which the human passes and a computer player announces Null ouvert. */
    private static GameController nullOuvertOfAComputerPlayer() {
        for (long seed = 0; seed < 100_000; seed++) {
            final var session = new Session(seed, PlayerId.RIGHT);
            final var game = session.startGame();
            if (HandEvaluator.isSafeNull(game.hand(session.seatOf(PlayerId.LEFT)))) {
                final var controller = start(seed);
                passBidding(controller);
                final var declaration = controller.game().declaration();
                if (declaration != null && declaration.isOuvert()) {
                    return controller;
                }
            }
        }
        throw new AssertionError("No Null ouvert");
    }

    private static int openCards(final Parent parent) {
        var count = 0;
        for (final var node : parent.getChildrenUnmodifiable()) {
            if (node instanceof CardView) {
                count += ((CardView) node).getPrefWidth() == OpponentView.OPEN_CARD ? 1 : 0;
            } else if (node instanceof Parent) {
                count += openCards((Parent) node);
            }
        }
        return count;
    }

    /** Cards that were never played in a lost Null count for nobody. */
    @Test
    void aNullLostEarlyShowsOnlyThePointsOfThePlayedTricks() throws Exception {
        FxToolkit.run(() -> {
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
        });
    }

    private static int opponentPoints(final Game game) {
        var points = 0;
        for (final var seat : Seat.values()) {
            points += seat == game.declarer() ? 0 : game.trickPoints(seat);
        }
        return points;
    }

    /** The partners win when the computer player that plays alone loses, and the other way round. */
    @Test
    void theResultIsShownFromTheHumansSide() throws Exception {
        FxToolkit.run(() -> {
            final var seen = new HashSet<Boolean>();
            for (long seed = 0; seed < 200 && seen.size() < 2; seed++) {
                final var controller = start(seed);
                passBidding(controller);
                if (controller.game().phase() == Phase.PASSED_IN) {
                    continue;
                }
                finish(controller);
                final var declarerWon = controller.game().result().isWon();
                seen.add(declarerWon);
                final var shown = labels(controller.node());
                assertEquals(declarerWon, shown.contains(this.texts.get("result.lost")));
                assertEquals(!declarerWon, shown.contains(this.texts.get("result.won")));
            }
            assertEquals(Set.of(true, false), seen);
        });
    }
}
