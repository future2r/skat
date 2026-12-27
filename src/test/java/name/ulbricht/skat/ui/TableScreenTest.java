package name.ulbricht.skat.ui;

import static name.ulbricht.skat.TestCards.cards;
import static name.ulbricht.skat.ui.TableDriver.layout;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import name.ulbricht.skat.model.GameType;

/**
 * Checks the layout of the table and that no text is cut short. Runs on Windows only, the target
 * system: elsewhere the JavaFX toolkit needs a display.
 */
@EnabledOnOs(OS.WINDOWS)
class TableScreenTest {

    private final Texts texts = new Texts();

    /** One trump and three plain suits need the most room: a long label above a single card. */
    @Test
    void theLabelOfASingleTrumpIsNotCut() throws Exception {
        FxToolkit.run(() -> {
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
            layout(scene.getRoot());
            for (final var node : screen.node().lookupAll(".group-label")) {
                final var shown = ((Text) node.lookup(".text")).getText();
                assertEquals(((Label) node).getText(), shown.replace('\n', ' '));
            }
        });
    }

    /** If the top bar is too narrow, the bid is left out first, then the trick; nothing is cut short. */
    @Test
    void aNarrowTopBarLeavesOutTheLastItemsFirst() throws Exception {
        FxToolkit.run(() -> {
            final var items = List.of("Du und Ludwig gegen Richard", "Stich 10 von 10", "Gereizt: 120");
            final var title = "Schellen-Spiel Hand Schneider angesagt";
            final var wide = shownInTopBar(TableScreen.MAX_WIDTH, title, items);
            final var narrow = shownInTopBar(TableScreen.WIDTH, title, items);
            assertTrue(narrow.size() < wide.size(), narrow + " / " + wide);
            assertEquals(items.subList(0, narrow.size()), narrow);
            assertEquals(items.subList(0, wide.size()), wide);
        });
    }

    private static List<String> shownInTopBar(final double width, final String title, final List<String> items) {
        final var screen = new TableScreen();
        final var scene = new Scene(screen.node(), width, TableScreen.HEIGHT);
        scene.getStylesheets().add(MainWindow.class.getResource("skat.css").toExternalForm());
        screen.setTopBar(title, items, "Ihr beide: 100 · Richard: 20", new Button("Ton an"), new Button("Menü"));
        layout(scene.getRoot());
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

    /** The table keeps its height, grows in width up to 16:9 and shrinks as a whole in a narrow window. */
    @Test
    void theTableFollowsTheWindowSize() throws Exception {
        FxToolkit.run(() -> {
            assertTable(TableScreen.WIDTH / 2, TableScreen.HEIGHT, 0.5, TableScreen.WIDTH);
            assertTable(1200, TableScreen.HEIGHT, 1, 1200);
            assertTable(4000, TableScreen.HEIGHT * 2, 2, TableScreen.MAX_WIDTH);
        });
    }

    private static void assertTable(final double windowWidth, final double windowHeight, final double scale,
            final double tableWidth) {
        final var screen = new TableScreen();
        final var scene = new Scene(screen.node(), windowWidth, windowHeight);
        layout(scene.getRoot());
        final var table = (Region) screen.node().lookup(".table");
        assertEquals(scale, table.getTransforms().get(0).getMxx(), 0.001);
        assertEquals(tableWidth, table.getPrefWidth(), 0.001);
    }

    @Test
    void theTipFrameIsYellowEvenOnAGameBelowTheBid() throws Exception {
        FxToolkit.run(() -> {
            final var button = new Button();
            button.getStyleClass().addAll("game-button", "weak", "tip");
            final var scene = new Scene(new StackPane(button));
            scene.getStylesheets().add(MainWindow.class.getResource("skat.css").toExternalForm());
            button.applyCss();
            assertEquals(Color.web("#ffc400"), button.getBorder().getStrokes().get(0).getTopStroke());
        });
    }
}
