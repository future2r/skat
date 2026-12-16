package name.ulbricht.skat.ui;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.TextAlignment;
import javafx.scene.transform.Scale;
import javafx.util.Duration;

/**
 * The table layout, designed 738 pixels high and
 * scaled to the window height. The middle part (trick, skat, panels and the own hand) is always
 * 1024 pixels wide; in a wider window the top bar and the hint bar grow and the computer players
 * move out to the edges, up to a 16:9 window. A narrower window shows the 1024 pixels in full.
 *
 * <p>This class only arranges nodes; what to show is decided by {@link GameController}.
 */
final class TableScreen {

    /** Width of the middle part, and the narrowest the table gets. */
    static final double WIDTH = 1024;
    /** The widest the table gets: a 16:9 window. */
    static final double MAX_WIDTH = 1312;
    static final double HEIGHT = 738;

    /** Card width in the hand. */
    static final double HAND_CARD = 86;
    /** Card width while the declarer holds twelve cards. */
    static final double SMALL_HAND_CARD = 70;
    /** Card width in the trick. */
    static final double TRICK_CARD = 100;

    private static final double TOP_BAR_HEIGHT = 46;
    /** Room kept free in the top bar, as text may come out a little wider on screen than measured. */
    private static final double TOP_BAR_RESERVE = 12;
    private static final double HINT_HEIGHT = 110;
    private static final double HAND_BOTTOM = HEIGHT - 120;
    private static final double OPPONENT_TOP = 62;
    private static final double OPPONENT_WIDTH = 330;
    private static final double SIDE_MARGIN = 24;
    private static final double TRICK_LABEL_TOP = 146;
    private static final double TRICK_LEFT_X = 352;
    private static final double TRICK_RIGHT_X = 572;
    private static final double TRICK_OWN_X = 462;
    private static final double TRICK_OWN_Y = 242;
    private static final double PANEL_TOP = 90;
    private static final double PANEL_HEIGHT = 350;
    private static final double LABEL_HEIGHT = 24;
    /** Where a card leaves a player's area: the middle of the card fans and of the own hand. */
    private static final double FAN_CENTER_Y = 159;
    private static final double LEFT_FAN_CENTER_X = 102;
    private static final double OWN_HAND_CENTER_Y = 560;
    private static final Duration ARRIVAL = Duration.millis(550);
    private static final Duration COLLECT = Duration.millis(600);

    /** The three places around the trick, one per player. */
    enum Spot { LEFT, RIGHT, OWN }

    /** Card width of a computer player's open cards in Ouvert games. */
    static final double OPEN_CARD = 50;
    private static final double OPEN_CARD_OVERLAP = 25;
    /** Size of a portrait inside the 54 pixel avatar ring. */
    private static final double PORTRAIT = 46;

    private final Map<Spot, Node> trickCards = new EnumMap<>(Spot.class);
    private final Map<Spot, HBox> fans = new EnumMap<>(Spot.class);

    private final StackPane viewport = new StackPane();
    private final Pane design = new Pane();
    private final HBox topBar = new HBox();
    private final VBox leftOpponent = new VBox(10);
    private final VBox rightOpponent = new VBox(10);
    /** The middle part of fixed width, centered on the table. */
    private final Pane middle = new Pane();
    private final Pane center = new Pane();
    private final StackPane panelLayer = new StackPane();
    private final HBox hand = new HBox(22);
    private final VBox hintBar = new VBox(6);
    private final StackPane overlayLayer = new StackPane();
    private final Rectangle clip = new Rectangle(WIDTH, HEIGHT);
    private double width = WIDTH;
    private boolean inputBlocked;
    /** The deck whose backs are shown for the hidden cards. */
    private CardDeck deck = CardDeck.ALTENBURG;
    /** Draws the top bar again, so a changed width can show more or fewer items. */
    private Runnable topBarContent = () -> { };

    TableScreen() {
        this.design.getStyleClass().add("table");

        this.topBar.getStyleClass().add("top-bar");

        this.leftOpponent.relocate(SIDE_MARGIN, OPPONENT_TOP);
        this.rightOpponent.setPrefWidth(OPPONENT_WIDTH);
        this.rightOpponent.setAlignment(Pos.TOP_RIGHT);

        this.center.setPrefSize(WIDTH, HEIGHT);
        this.center.setPickOnBounds(false);

        this.panelLayer.setPrefSize(WIDTH, PANEL_HEIGHT);
        this.panelLayer.relocate(0, PANEL_TOP);
        this.panelLayer.setPickOnBounds(false);

        final double handHeight = 230;
        this.hand.setAlignment(Pos.BOTTOM_CENTER);
        this.hand.setPrefSize(WIDTH, handHeight);
        this.hand.relocate(0, HAND_BOTTOM - handHeight);
        this.hand.setPickOnBounds(false);

        this.hintBar.getStyleClass().add("hint-bar");
        this.hintBar.relocate(0, HEIGHT - HINT_HEIGHT);

        this.overlayLayer.getStyleClass().add("shield");
        this.overlayLayer.setVisible(false);

        this.middle.setPrefSize(WIDTH, HEIGHT);
        this.middle.setPickOnBounds(false);
        this.middle.getChildren().addAll(this.center, this.hand, this.panelLayer);
        this.design.getChildren().addAll(this.topBar, this.leftOpponent, this.rightOpponent, this.middle, this.hintBar,
                this.overlayLayer);
        this.design.setClip(this.clip);
        setWidth(WIDTH);

        final var scale = new Scale(1, 1, 0, 0);
        this.design.getTransforms().add(scale);
        final var scaled = new Group(this.design);
        this.viewport.getStyleClass().add("viewport");
        this.viewport.getChildren().add(scaled);
        this.viewport.widthProperty().addListener((obs, old, value) -> rescale(scale));
        this.viewport.heightProperty().addListener((obs, old, value) -> rescale(scale));

        this.viewport.addEventFilter(MouseEvent.ANY, TableScreen::ignoreDoubleClick);
        this.viewport.addEventFilter(KeyEvent.ANY, event -> {
            if (this.inputBlocked) {
                event.consume();
            }
        });
        this.viewport.sceneProperty().addListener((obs, old, scene) -> {
            if (scene != null) {
                scene.focusOwnerProperty().addListener((owner, before, focused) -> keepFocusInOverlay(focused));
            }
        });
    }

    /**
     * Only the first click of a double click counts: after it another button may lie under the
     * mouse, which the second click must not press.
     */
    private static void ignoreDoubleClick(final MouseEvent event) {
        final var type = event.getEventType();
        final var click = type == MouseEvent.MOUSE_PRESSED || type == MouseEvent.MOUSE_RELEASED
                || type == MouseEvent.MOUSE_CLICKED;
        if (click && event.getClickCount() > 1) {
            event.consume();
        }
    }

    /**
     * Keeps the keyboard inside a window in front of the table: when the focus would move to the
     * table behind it, the first button of the window gets it instead.
     */
    private void keepFocusInOverlay(final Node focused) {
        if (!this.overlayLayer.isVisible() || focused == null || isInOverlay(focused)) {
            return;
        }
        for (final var node : this.overlayLayer.lookupAll(".button")) {
            if (node.isFocusTraversable() && !node.isDisabled()) {
                node.requestFocus();
                return;
            }
        }
    }

    private boolean isInOverlay(final Node node) {
        for (var current = node; current != null; current = current.getParent()) {
            if (current == this.overlayLayer) {
                return true;
            }
        }
        return false;
    }

    Parent node() {
        return this.viewport;
    }

    /** While blocked, the table takes no clicks and keys, e.g. while a trick slides to its winner. */
    void setInputBlocked(final boolean blocked) {
        this.inputBlocked = blocked;
        this.design.setMouseTransparent(blocked);
    }

    /** Sets the deck whose backs are shown from the next drawing on. */
    void setDeck(final CardDeck deck) {
        this.deck = deck;
    }

    /** Scales the table to the window height and lets it grow in width as far as the window allows. */
    private void rescale(final Scale scale) {
        final var factor = Math.min(this.viewport.getWidth() / WIDTH, this.viewport.getHeight() / HEIGHT);
        if (factor > 0) {
            scale.setX(factor);
            scale.setY(factor);
            setWidth(Math.min(MAX_WIDTH, Math.max(WIDTH, this.viewport.getWidth() / factor)));
        }
    }

    private void setWidth(final double newWidth) {
        this.width = newWidth;
        this.design.setPrefSize(this.width, HEIGHT);
        this.design.setMinSize(this.width, HEIGHT);
        this.design.setMaxSize(this.width, HEIGHT);
        this.clip.setWidth(this.width);
        this.topBar.setPrefSize(this.width, TOP_BAR_HEIGHT);
        this.rightOpponent.relocate(this.width - SIDE_MARGIN - OPPONENT_WIDTH, OPPONENT_TOP);
        this.middle.relocate(middleOffset(), 0);
        this.hintBar.setPrefSize(this.width, HINT_HEIGHT);
        this.overlayLayer.setPrefSize(this.width, HEIGHT);
        this.topBarContent.run();
    }

    /** Where the middle part starts on the table. */
    private double middleOffset() {
        return Math.round((this.width - WIDTH) / 2);
    }

    /**
     * Shows a window-like panel in front of the darkened table, which blocks clicks and keys on the
     * table, or removes it when {@code content} is {@code null}.
     */
    void setOverlay(final Node content, final Pos position) {
        if (content == null) {
            this.overlayLayer.getChildren().clear();
            this.overlayLayer.setVisible(false);
            // The buttons were drawn again, so the one pressed last is gone. Without this JavaFX would choose
            // the first button of the table, the sound. The Tab key goes on with the panel in the middle.
            this.middle.requestFocus();
            return;
        }
        StackPane.setAlignment(content, position);
        StackPane.setMargin(content, position == Pos.TOP_RIGHT ? new Insets(TOP_BAR_HEIGHT + 6, 12, 0, 0) : null);
        this.overlayLayer.getChildren().setAll(content);
        this.overlayLayer.setVisible(true);
        // No button of the window looks chosen until the player uses the keyboard.
        this.overlayLayer.requestFocus();
    }

    /**
     * Shows the top bar: a bold title, further items, an optional points badge and buttons on the right.
     * The items are ordered by importance; if the bar is too narrow, the last ones are left out
     * instead of cutting every text short.
     */
    void setTopBar(final String title, final List<String> items, final String points, final Node... buttons) {
        this.topBarContent = () -> fillTopBar(title, items, points, buttons);
        this.topBarContent.run();
    }

    private void fillTopBar(final String title, final List<String> items, final String points, final Node... buttons) {
        this.topBar.getChildren().clear();
        final var titleLabel = new Label(title);
        titleLabel.getStyleClass().add("title");
        titleLabel.setMinWidth(Region.USE_PREF_SIZE);
        this.topBar.getChildren().add(titleLabel);
        final var itemLabels = new ArrayList<Label>();
        for (final var item : items) {
            final var label = new Label(item);
            label.setMinWidth(Region.USE_PREF_SIZE);
            itemLabels.add(label);
            this.topBar.getChildren().add(label);
        }
        final var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        this.topBar.getChildren().add(spacer);
        if (points != null) {
            final var pill = new Label(points);
            pill.getStyleClass().add("pill");
            pill.setMinWidth(Region.USE_PREF_SIZE);
            this.topBar.getChildren().add(pill);
        }
        for (final var button : buttons) {
            if (button instanceof Region) {
                ((Region) button).setMinWidth(Region.USE_PREF_SIZE);
            }
        }
        this.topBar.getChildren().addAll(buttons);
        this.topBar.applyCss();
        while (!itemLabels.isEmpty() && contentWidth(this.topBar) > this.topBar.getPrefWidth() - TOP_BAR_RESERVE) {
            this.topBar.getChildren().remove(itemLabels.remove(itemLabels.size() - 1));
        }
    }

    /** The width the children of a row need, without stretching. */
    private static double contentWidth(final HBox row) {
        var width = row.snappedLeftInset() + row.snappedRightInset();
        for (final var child : row.getChildren()) {
            width += child.prefWidth(-1);
        }
        return width + row.getSpacing() * Math.max(0, row.getChildren().size() - 1);
    }

    /** Which side a player is on, shown as a coloured label next to the name. */
    enum Team { NONE, DECLARER, PARTNER, OPPONENT }

    /**
     * Shows a computer player: portrait (Ludwig on the left, Richard on the right), name with team
     * label, role, an optional speech bubble and the backs of the cards. The player on turn gets a
     * yellow ring around the portrait and a yellow name.
     */
    void setOpponent(final boolean left, final String name, final String role, final int cards, final String bubble,
            final boolean active,
            final Team team, final String teamText) {
        final var box = left ? this.leftOpponent : this.rightOpponent;
        box.getChildren().clear();

        final var avatar = new StackPane(Portrait.of(left, PORTRAIT));
        avatar.getStyleClass().add("avatar");
        final var nameLabel = new Label(name);
        nameLabel.getStyleClass().add("opp-name");
        if (active) {
            avatar.getStyleClass().add("active");
            nameLabel.getStyleClass().add("active");
        }
        final var roleLabel = new Label(role);
        roleLabel.getStyleClass().add("opp-role");
        final var nameRow = new HBox(8, nameLabel);
        nameRow.setAlignment(left ? Pos.CENTER_LEFT : Pos.CENTER_RIGHT);
        if (team != Team.NONE) {
            final var badge = new Label(teamText);
            badge.getStyleClass().addAll("team-badge", team.name().toLowerCase(Locale.ROOT));
            nameRow.getChildren().add(left ? 1 : 0, badge);
        }
        final var text = new VBox(2, nameRow, roleLabel);
        text.setAlignment(left ? Pos.CENTER_LEFT : Pos.CENTER_RIGHT);

        final var who = new HBox(12);
        who.setAlignment(left ? Pos.CENTER_LEFT : Pos.CENTER_RIGHT);
        if (left) {
            who.getChildren().addAll(avatar, text);
        } else {
            who.getChildren().addAll(text, avatar);
        }
        if (bubble != null) {
            final var bubbleLabel = new Label(bubble);
            bubbleLabel.getStyleClass().add("bubble");
            who.getChildren().add(left ? who.getChildren().size() : 0, bubbleLabel);
        }

        final var fan = new HBox(-30);
        fan.setAlignment(left ? Pos.CENTER_LEFT : Pos.CENTER_RIGHT);
        for (var i = 0; i < cards; i++) {
            fan.getChildren().add(CardView.back(44, this.deck));
        }
        this.fans.put(left ? Spot.LEFT : Spot.RIGHT, fan);
        box.getChildren().addAll(who, fan);
    }

    /** Shows a computer player's cards face up instead of their backs (Ouvert games). */
    void showOpenCards(final boolean left, final List<? extends Node> cards) {
        final var fan = this.fans.get(left ? Spot.LEFT : Spot.RIGHT);
        fan.setSpacing(-OPEN_CARD_OVERLAP);
        fan.getChildren().setAll(cards);
    }

    /** Removes everything from the middle of the table. */
    void clearCenter() {
        this.center.getChildren().clear();
        this.trickCards.clear();
    }

    /**
     * Places one player's part of the trick: the label (name, with the playing order once a card
     * lies there) and the card. The own place shows a dashed slot while it is empty; the slot
     * turns yellow when it is the player's turn.
     */
    void setTrickSpot(final Spot spot, final String label, final Node card, final String emptyText,
            final boolean active) {
        final var title = new Label(label);
        title.getStyleClass().add("table-label");
        title.setMaxWidth(Double.MAX_VALUE);
        title.setAlignment(Pos.CENTER);
        var content = card;
        if (card != null) {
            this.trickCards.put(spot, card);
        } else if (spot == Spot.OWN) {
            final var slot = slot(emptyText);
            if (active) {
                slot.getStyleClass().add("active");
            }
            content = slot;
        }
        final var box = new VBox(4);
        box.setPrefWidth(TRICK_CARD);
        box.setAlignment(Pos.TOP_CENTER);
        if (spot == Spot.OWN) {
            box.getChildren().add(content);
            box.getChildren().add(title);
            box.relocate(TRICK_OWN_X, TRICK_OWN_Y);
        } else {
            box.getChildren().add(title);
            if (content != null) {
                box.getChildren().add(content);
            }
            box.relocate(spot == Spot.LEFT ? TRICK_LEFT_X : TRICK_RIGHT_X, TRICK_LABEL_TOP);
        }
        this.center.getChildren().add(box);
    }

    /** Lets the card of a spot fly in from the player who played it. */
    void animateArrival(final Spot spot) {
        final var card = this.trickCards.get(spot);
        if (card == null) {
            return;
        }
        final var from = playerCenter(spot);
        final var to = trickCenter(spot);
        final var move = new TranslateTransition(ARRIVAL, card);
        move.setFromX(from.getX() - to.getX());
        move.setFromY(from.getY() - to.getY());
        move.setToX(0);
        move.setToY(0);
        move.setInterpolator(Interpolator.EASE_OUT);
        final var grow = new ScaleTransition(ARRIVAL, card);
        grow.setFromX(0.6);
        grow.setFromY(0.6);
        grow.setToX(1);
        grow.setToY(1);
        new ParallelTransition(move, grow).play();
    }

    /** Lets all trick cards slide to the winner and fade out, then runs {@code done}. */
    void animateCollect(final Spot winner, final Runnable done) {
        final var all = new ParallelTransition();
        final var target = playerCenter(winner);
        for (final var entry : this.trickCards.entrySet()) {
            final var card = entry.getValue();
            final var from = trickCenter(entry.getKey());
            final var move = new TranslateTransition(COLLECT, card);
            move.setToX(target.getX() - from.getX());
            move.setToY(target.getY() - from.getY());
            move.setInterpolator(Interpolator.EASE_IN);
            final var shrink = new ScaleTransition(COLLECT, card);
            shrink.setToX(0.5);
            shrink.setToY(0.5);
            final var fade = new FadeTransition(COLLECT, card);
            fade.setToValue(0.2);
            all.getChildren().addAll(move, shrink, fade);
        }
        all.setOnFinished(event -> done.run());
        all.play();
    }

    /** Where a player's cards are, in the coordinates of the middle part like the trick. */
    private Point2D playerCenter(final Spot spot) {
        switch (spot) {
            case LEFT:
                return new Point2D(LEFT_FAN_CENTER_X - middleOffset(), FAN_CENTER_Y);
            case RIGHT:
                return new Point2D(this.width - LEFT_FAN_CENTER_X - middleOffset(), FAN_CENTER_Y);
            default:
                return new Point2D(WIDTH / 2, OWN_HAND_CENTER_Y);
        }
    }

    private static Point2D trickCenter(final Spot spot) {
        final var halfWidth = TRICK_CARD / 2;
        final var halfHeight = TRICK_CARD * 1.5 / 2;
        switch (spot) {
            case LEFT:
                return new Point2D(TRICK_LEFT_X + halfWidth, TRICK_LABEL_TOP + LABEL_HEIGHT + halfHeight);
            case RIGHT:
                return new Point2D(TRICK_RIGHT_X + halfWidth, TRICK_LABEL_TOP + LABEL_HEIGHT + halfHeight);
            default:
                return new Point2D(TRICK_OWN_X + halfWidth, TRICK_OWN_Y + halfHeight);
        }
    }

    /** Shows the two covered skat cards at the top of the table. */
    void setSkatBacks(final String label) {
        final var title = new Label(label);
        title.getStyleClass().add("table-label");
        final var cards = new HBox(8, CardView.back(54, this.deck), CardView.back(54, this.deck));
        final var skat = new VBox(4, title, cards);
        skat.setAlignment(Pos.CENTER);
        skat.relocate(WIDTH / 2 - 58, OPPONENT_TOP);
        this.center.getChildren().add(skat);
    }

    /** Shows the two skat places while the declarer chooses cards to put away. */
    void setDiscardSlots(final String label, final Node first, final Node second) {
        final var title = new Label(label);
        title.getStyleClass().add("table-label");
        final var slots = new HBox(40, first != null ? first : slot("1"), second != null ? second : slot("2"));
        final var box = new VBox(6, title, slots);
        box.setAlignment(Pos.CENTER);
        box.setPrefWidth(2 * TRICK_CARD + 40);
        box.relocate((WIDTH - box.getPrefWidth()) / 2, TRICK_LABEL_TOP);
        this.center.getChildren().add(box);
    }

    /** Shows a panel in the middle of the table, or none. */
    void setPanel(final Node panel) {
        this.panelLayer.getChildren().clear();
        if (panel != null) {
            this.panelLayer.getChildren().add(panel);
        }
    }

    /** Shows the player's cards as labelled groups. */
    void setHand(final List<String> labels, final List<List<CardView>> groups) {
        this.hand.getChildren().clear();
        for (var i = 0; i < groups.size(); i++) {
            final var label = new Label(labels.get(i));
            label.getStyleClass().add("group-label");
            // A long label above a single card takes two lines if the hand needs the whole width.
            label.setWrapText(true);
            label.setTextAlignment(TextAlignment.CENTER);
            label.setMinHeight(Region.USE_PREF_SIZE);
            final var cards = new HBox(6);
            cards.getChildren().addAll(groups.get(i));
            final var group = new VBox(26, label, cards);
            group.setAlignment(Pos.BOTTOM_CENTER);
            this.hand.getChildren().add(group);
        }
    }

    /** Shows the hint sentence and the buttons that make sense right now. */
    void setHint(final String text, final List<Button> buttons) {
        this.hintBar.getChildren().clear();
        final var icon = new Label("i");
        icon.getStyleClass().add("hint-icon");
        final var sentence = new Label(text);
        sentence.getStyleClass().add("hint-text");
        sentence.setWrapText(true);
        sentence.setMinHeight(Region.USE_PREF_SIZE);
        HBox.setHgrow(sentence, Priority.ALWAYS);
        sentence.setMaxWidth(Double.MAX_VALUE);
        final var line = new HBox(10, icon, sentence);
        line.setAlignment(Pos.CENTER_LEFT);
        final var row = new HBox(10);
        row.getChildren().addAll(buttons);
        this.hintBar.getChildren().addAll(line, row);
    }

    private static StackPane slot(final String text) {
        final var label = new Label(text);
        label.setWrapText(true);
        final var slot = new StackPane(label);
        slot.getStyleClass().add("slot");
        slot.setPrefSize(TRICK_CARD, TRICK_CARD * 1.5);
        slot.setMinSize(TRICK_CARD, TRICK_CARD * 1.5);
        slot.setPadding(new Insets(6));
        return slot;
    }
}
