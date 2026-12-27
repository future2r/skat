package name.ulbricht.skat.ui;

import java.util.List;
import java.util.Locale;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * A computer player at the table: portrait (Ludwig on the left, Richard on the right), name with
 * team label, role, an optional speech bubble and the cards. The right player is mirrored, with the
 * portrait at the edge of the table.
 */
final class OpponentView extends VBox {

    /** Which side a player is on, shown as a coloured label next to the name. */
    enum Team { NONE, DECLARER, PARTNER, OPPONENT }

    /** Size of a portrait inside the 54 pixel avatar ring. */
    private static final double PORTRAIT = 46;
    /** Card width of the backs. */
    private static final double BACK_CARD = 44;
    private static final double BACK_CARD_OVERLAP = 30;
    /** Card width of the open cards in Ouvert games. */
    static final double OPEN_CARD = 50;
    private static final double OPEN_CARD_OVERLAP = 25;

    private final boolean left;
    private final StackPane avatar;
    private final Label name = new Label();
    private final Label role = new Label();
    private final HBox nameRow = new HBox(8);
    private final VBox text = new VBox(2, this.nameRow, this.role);
    private final HBox person = new HBox(12);
    private final HBox fan = new HBox();

    OpponentView(final boolean left) {
        super(10);
        this.left = left;
        this.avatar = new StackPane(Portrait.of(left, PORTRAIT));
        this.avatar.getStyleClass().add("avatar");
        this.name.getStyleClass().add("opp-name");
        this.role.getStyleClass().add("opp-role");
        final var towardsEdge = left ? Pos.CENTER_LEFT : Pos.CENTER_RIGHT;
        this.nameRow.setAlignment(towardsEdge);
        this.text.setAlignment(towardsEdge);
        this.person.setAlignment(towardsEdge);
        this.fan.setAlignment(towardsEdge);
        getChildren().addAll(this.person, this.fan);
    }

    /** Shows who sits here, and what the player said in the bidding unless {@code bubble} is {@code null}. */
    void setPlayer(final String playerName, final String playerRole, final String bubble) {
        this.name.setText(playerName);
        this.role.setText(playerRole);
        if (bubble == null) {
            fillFromEdge(this.person, this.avatar, this.text);
        } else {
            final var bubbleLabel = new Label(bubble);
            bubbleLabel.getStyleClass().add("bubble");
            fillFromEdge(this.person, this.avatar, this.text, bubbleLabel);
        }
    }

    /** The player on turn gets a yellow ring around the portrait and a yellow name. */
    void setActive(final boolean active) {
        for (final var node : List.of(this.avatar, this.name)) {
            node.getStyleClass().remove("active");
            if (active) {
                node.getStyleClass().add("active");
            }
        }
    }

    /** Shows the side the player is on; {@link Team#NONE} shows no label. */
    void setTeam(final Team team, final String teamText) {
        if (team == Team.NONE) {
            fillFromEdge(this.nameRow, this.name);
            return;
        }
        final var badge = new Label(teamText);
        badge.getStyleClass().addAll("team-badge", team.name().toLowerCase(Locale.ROOT));
        fillFromEdge(this.nameRow, this.name, badge);
    }

    /** Shows the backs of the player's cards. */
    void setHiddenCards(final int count, final CardDeck deck) {
        this.fan.setSpacing(-BACK_CARD_OVERLAP);
        this.fan.getChildren().clear();
        for (var i = 0; i < count; i++) {
            this.fan.getChildren().add(CardView.back(BACK_CARD, deck));
        }
    }

    /** Shows the player's cards face up (Ouvert games). */
    void setOpenCards(final List<CardView> cards) {
        this.fan.setSpacing(-OPEN_CARD_OVERLAP);
        this.fan.getChildren().setAll(cards);
    }

    /** Fills a row with nodes ordered from the edge of the table towards its middle. */
    private void fillFromEdge(final HBox row, final Node... nodes) {
        row.getChildren().clear();
        for (final var node : nodes) {
            row.getChildren().add(this.left ? row.getChildren().size() : 0, node);
        }
    }
}
