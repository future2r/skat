package name.ulbricht.skat.ui;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javafx.scene.Node;
import javafx.scene.input.MouseButton;

import name.ulbricht.skat.ai.Advice;
import name.ulbricht.skat.engine.Game;
import name.ulbricht.skat.engine.Phase;
import name.ulbricht.skat.engine.Session;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.PlayerId;
import name.ulbricht.skat.model.Seat;
import name.ulbricht.skat.rules.GameResult;

/**
 * Draws the state of a game into the {@link TableScreen}: top bar, opponents, trick and hand.
 */
final class TableRenderer {

    private final GameController controller;
    private final TableScreen screen;
    private final Texts texts;
    private final Describe describe;
    private final Session session;
    private final Settings settings;

    TableRenderer(final GameController controller, final TableScreen screen, final Texts texts,
            final Describe describe, final Session session, final Settings settings) {
        this.controller = controller;
        this.screen = screen;
        this.texts = texts;
        this.describe = describe;
        this.session = session;
        this.settings = settings;
    }

    /**
     * Draws everything except the panel in the middle and the hint bar.
     *
     * @param game the game to show
     * @param tip the tip to mark in the hand, or {@code null}
     * @param selection the cards chosen to put away
     * @param bubbles what the computer players said in the bidding
     * @param arriving the player whose card flies into the trick, or {@code null}
     */
    void render(final Game game, final Advice tip, final List<Card> selection, final Map<PlayerId, String> bubbles,
            final PlayerId arriving) {
        renderTopBar(game);
        renderOpponents(game, bubbles);
        renderCenter(game, selection, arriving);
        renderHand(game, tip, selection);
    }

    private void renderTopBar(final Game game) {
        final var items = new ArrayList<String>();
        final String title;
        String points = null;
        switch (game.phase()) {
            case BIDDING:
                title = this.texts.get("top.bidding");
                items.add(this.texts.get("top.dealer", this.texts.player(this.session.dealer())));
                items.add(this.texts.get("top.yourSeat", this.texts.seat(this.controller.humanSeat())));
                break;
            case PASSED_IN:
                title = this.texts.get("top.passedIn");
                break;
            case SKAT_DECISION:
            case DISCARD:
            case DECLARATION:
                title = this.texts.get("top.declaring");
                items.add(teamLine(game));
                items.add(this.texts.get("top.bid", game.bid()));
                if (game.phase() == Phase.DECLARATION && game.declarer() == this.controller.humanSeat()
                        && !game.isHand()) {
                    points = this.texts.get("points.skat", Card.totalPoints(game.skat()));
                }
                break;
            default:
                // Ordered by importance: if the top bar is too narrow, the bid is left out first.
                title = this.describe.gameName(game.declaration());
                items.add(teamLine(game));
                if (game.phase() != Phase.FINISHED) {
                    items.add(this.texts.get("top.trick", game.tricks().size() + 1));
                }
                items.add(this.texts.get("top.bid", game.bid()));
                points = pointsBadge(game);
                break;
        }
        final var sound = Controls.button(this.texts.get(this.settings.isSoundOn() ? "sound.on" : "sound.off"),
                event -> this.controller.onToggleSound(), "top-button");
        final var menu = Controls.button(this.texts.get("menu.button"), event -> this.controller.onMenu(),
                "top-button");
        this.screen.setTopBar(title, items, points, sound, menu);
    }

    /** Returns who plays with whom, e.g. "Du spielst allein" or "Du und Ludwig gegen Richard". */
    private String teamLine(final Game game) {
        final var declarer = this.session.playerAt(game.declarer());
        if (declarer == PlayerId.HUMAN) {
            return this.texts.get("team.youAlone");
        }
        return this.texts.get("team.withPartner", this.texts.player(Hints.partnerOfHuman(declarer)),
                this.texts.player(declarer));
    }

    private String pointsBadge(final Game game) {
        final var human = this.controller.humanSeat();
        final var declarer = game.declarer();
        final var declarerPoints = knownDeclarerPoints(game);
        var opponentPoints = 0;
        for (final var seat : Seat.values()) {
            if (seat != declarer) {
                opponentPoints += game.trickPoints(seat);
            }
        }
        if (human == declarer) {
            return this.texts.get("points.declarer", declarerPoints, opponentPoints);
        }
        return this.texts.get("points.opponents", opponentPoints, this.texts.player(this.session.playerAt(declarer)),
                declarerPoints);
    }

    /** The skat only counts once the player may know it: as declarer after taking it up, or at the end. */
    private int knownDeclarerPoints(final Game game) {
        if (game.phase() == Phase.FINISHED) {
            return game.result().declarerPoints();
        }
        final var declarer = game.declarer();
        final var skatKnown = this.controller.humanSeat() == declarer && !game.isHand();
        final var skatPoints = skatKnown ? Card.totalPoints(game.skat()) : 0;
        return game.trickPoints(declarer) + skatPoints;
    }

    private void renderOpponents(final Game game, final Map<PlayerId, String> bubbles) {
        for (final var player : List.of(PlayerId.LEFT, PlayerId.RIGHT)) {
            final var seat = this.session.seatOf(player);
            final var cards = game.hand(seat).size();
            final var role = cards > 0 ? this.texts.get("role.withCards", this.texts.seat(seat), cards)
                    : this.texts.seat(seat);
            final var bubble = game.phase() == Phase.BIDDING ? bubbles.get(player) : null;
            final var team = team(game, player);
            final var view = this.screen.opponent(spot(player));
            view.setPlayer(this.texts.player(player), role, bubble);
            view.setActive(game.actingSeat() == seat);
            view.setTeam(team, teamText(team));
            if (isOpenHand(game, seat)) {
                view.setOpenCards(openCards(game, seat));
            } else {
                view.setHiddenCards(cards, this.settings.deck());
            }
        }
    }

    private List<CardView> openCards(final Game game, final Seat seat) {
        final var open = new ArrayList<CardView>();
        for (final var group : HandGrouping.group(game.hand(seat), game.declaration().type())) {
            for (final var card : group.cards()) {
                open.add(cardView(card, OpponentView.OPEN_CARD));
            }
        }
        return open;
    }

    /** In Ouvert games the declarer's cards lie face up once play has started. */
    private static boolean isOpenHand(final Game game, final Seat seat) {
        final var declaration = game.declaration();
        return declaration != null && declaration.isOuvert() && seat == game.declarer()
                && (game.phase() == Phase.PLAYING || game.phase() == Phase.TRICK_COMPLETE);
    }

    /** Returns the side of a computer player as seen by the human player. */
    private OpponentView.Team team(final Game game, final PlayerId player) {
        if (game.declarer() == null) {
            return OpponentView.Team.NONE;
        }
        final var declarer = this.session.playerAt(game.declarer());
        if (declarer == PlayerId.HUMAN) {
            return OpponentView.Team.OPPONENT;
        }
        return player == declarer ? OpponentView.Team.DECLARER : OpponentView.Team.PARTNER;
    }

    private String teamText(final OpponentView.Team team) {
        switch (team) {
            case DECLARER:
                return this.texts.get("team.declarer");
            case PARTNER:
                return this.texts.get("team.partner");
            case OPPONENT:
                return this.texts.get("team.opponent");
            default:
                return null;
        }
    }

    private void renderCenter(final Game game, final List<Card> selection, final PlayerId arriving) {
        this.screen.clearCenter();
        switch (game.phase()) {
            case BIDDING:
            case SKAT_DECISION:
                this.screen.setSkatBacks(this.texts.get("table.skat"));
                break;
            case DISCARD:
                if (isHumanDiscarding(game)) {
                    this.screen.setDiscardSlots(this.texts.get("table.discardSlots"), selectedView(selection, 0),
                            selectedView(selection, 1));
                }
                break;
            case PLAYING:
            case TRICK_COMPLETE:
                renderTrick(game, arriving);
                break;
            default:
                break;
        }
    }

    private Node selectedView(final List<Card> selection, final int index) {
        return index < selection.size() ? cardView(selection.get(index), TableScreen.TRICK_CARD) : null;
    }

    /** Shows the trick; the labels carry the playing order ("1. Ludwig") once a card lies there. */
    private void renderTrick(final Game game, final PlayerId arriving) {
        final var cards = new EnumMap<PlayerId, Node>(PlayerId.class);
        final var order = new EnumMap<PlayerId, Integer>(PlayerId.class);
        var seat = game.trickLeader();
        for (final var card : game.currentTrick()) {
            final var player = this.session.playerAt(seat);
            final var view = cardView(card, TableScreen.TRICK_CARD);
            view.setRotate(trickTilt(player, game.tricks().size()));
            cards.put(player, view);
            order.put(player, order.size() + 1);
            seat = seat.next();
        }
        final var humanToPlay = isHumanPlaying(game);
        final var emptyText = this.texts.get(humanToPlay ? "table.ownTurn" : "table.ownCard");
        for (final var player : PlayerId.values()) {
            final var position = order.get(player);
            final var label = position == null
                    ? this.texts.player(player)
                    : this.texts.get("table.trickOrder", position, this.texts.player(player));
            this.screen.setTrickSpot(spot(player), label, cards.get(player), emptyText, humanToPlay);
        }
        if (arriving != null && cards.containsKey(arriving)) {
            this.screen.animateArrival(spot(arriving));
        }
    }

    /**
     * A card in the trick lies slightly askew, as if just put down: each player a little to their
     * own side, varying from trick to trick, but never so much that the card is hard to read.
     */
    private static double trickTilt(final PlayerId player, final int trickNumber) {
        final var variation = ((trickNumber * 7 + player.ordinal() * 3) % 5 - 2) * 1.5;
        switch (player) {
            case LEFT:
                return -5 + variation;
            case RIGHT:
                return 5 + variation;
            default:
                return variation;
        }
    }

    /** Returns the place of a player at the table. */
    static TableScreen.Spot spot(final PlayerId player) {
        switch (player) {
            case LEFT:
                return TableScreen.Spot.LEFT;
            case RIGHT:
                return TableScreen.Spot.RIGHT;
            default:
                return TableScreen.Spot.OWN;
        }
    }

    private void renderHand(final Game game, final Advice tip, final List<Card> selection) {
        final List<Card> hand = game.phase() == Phase.FINISHED ? List.of() : game.hand(this.controller.humanSeat());
        final var type = game.declaration() == null ? null : game.declaration().type();
        final var cardWidth = hand.size() > GameResult.TRICKS ? TableScreen.SMALL_HAND_CARD : TableScreen.HAND_CARD;
        final var labels = new ArrayList<String>();
        final var groups = new ArrayList<List<CardView>>();
        for (final var group : HandGrouping.group(hand, type)) {
            labels.add(this.describe.groupLabel(group, type));
            final var views = new ArrayList<CardView>();
            for (final var card : group.cards()) {
                views.add(cardView(card, cardWidth));
            }
            groups.add(views);
        }
        if (isHumanPlaying(game)) {
            groups.forEach(views -> showPlayable(views, game.playableCards(), tip));
        } else if (isHumanDiscarding(game)) {
            groups.forEach(views -> showSelection(views, selection));
        }
        this.screen.setHand(labels, groups);
    }

    /** Lets the player click the playable cards and marks the one the tip suggests. */
    private void showPlayable(final List<CardView> views, final List<Card> playable, final Advice tip) {
        for (final var view : views) {
            if (!playable.contains(view.card())) {
                view.setState(CardView.State.DIMMED);
                continue;
            }
            final var suggested = tip != null && tip.cards().equals(List.of(view.card()));
            view.setState(suggested ? CardView.State.TIP : CardView.State.PLAYABLE);
            makeClickable(view);
        }
    }

    /** Lets the player click every card to choose it for the skat and marks the chosen ones. */
    private void showSelection(final List<CardView> views, final List<Card> selection) {
        for (final var view : views) {
            view.setState(selection.contains(view.card()) ? CardView.State.SELECTED : CardView.State.NORMAL);
            makeClickable(view);
        }
    }

    private boolean isHumanPlaying(final Game game) {
        return game.phase() == Phase.PLAYING && game.actingSeat() == this.controller.humanSeat();
    }

    private boolean isHumanDiscarding(final Game game) {
        return game.phase() == Phase.DISCARD && game.declarer() == this.controller.humanSeat();
    }

    private CardView cardView(final Card card, final double width) {
        return new CardView(card, width, this.texts, this.settings.deck());
    }

    private void makeClickable(final CardView view) {
        view.getStyleClass().add("clickable");
        view.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY) {
                this.controller.onCard(view.card());
            }
        });
    }
}
