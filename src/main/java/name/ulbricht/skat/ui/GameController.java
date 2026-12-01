package name.ulbricht.skat.ui;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import name.ulbricht.skat.ai.Advice;
import name.ulbricht.skat.ai.ComputerMove;
import name.ulbricht.skat.ai.ComputerPlayer;
import name.ulbricht.skat.ai.HandEvaluator;
import name.ulbricht.skat.ai.SimplePlayer;
import name.ulbricht.skat.ai.Strength;
import name.ulbricht.skat.engine.Game;
import name.ulbricht.skat.engine.Phase;
import name.ulbricht.skat.engine.PlayerView;
import name.ulbricht.skat.engine.Session;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.PlayerId;
import name.ulbricht.skat.model.Rank;
import name.ulbricht.skat.model.Seat;
import name.ulbricht.skat.model.Suit;
import name.ulbricht.skat.rules.GameResult;
import name.ulbricht.skat.sound.Sound;
import name.ulbricht.skat.sound.SoundPlayer;

/**
 * Runs the session on screen: renders the current state of the game into the {@link TableScreen},
 * reacts to the player's clicks, and lets the computer players act one after another with a
 * short pause so the player can follow.
 */
final class GameController {

    private static final Duration BID_DELAY = Duration.millis(900);
    private static final Duration PLAY_DELAY = Duration.millis(1000);
    private static final Duration DECIDE_DELAY = Duration.millis(1400);
    /** Pause after the player's own card, so there is time to take it back. */
    private static final Duration TAKE_BACK_DELAY = Duration.millis(2500);
    /** How long a complete trick stays on the table before it is collected. */
    private static final Duration TRICK_DELAY = Duration.millis(2000);
    private static final int ALL_TRICKS_COLUMNS = 3;
    /** Card width in the window with all tricks. */
    private static final double SMALL_CARD = 46;
    /** Card width of the samples in the settings. */
    private static final double SAMPLE_CARD = 48;
    private static final int TOTAL_POINTS = 120;

    private final Texts texts = new Texts();
    private final Describe describe = new Describe(this.texts);
    private final TableScreen screen = new TableScreen();
    private final Session session;
    private final Settings settings;
    private final SoundPlayer sounds;
    /** Draws the seeds for the computer players, which are created anew when the strength changes. */
    private final Random seeds;
    private ComputerPlayer computer;
    /** Gives the human player tips with the rules of thumb of the "Normal" strength. */
    private final SimplePlayer advisor = new SimplePlayer();
    private final RulesView rules;
    /** The tip the player asked for; the next move clears it. */
    private Advice tip;
    /** Set once the sound for the end of the game has been played. */
    private boolean resultSounded;
    private final Map<PlayerId, String> bubbles = new EnumMap<>(PlayerId.class);
    private final List<Card> discardSelection = new ArrayList<>();
    private final PauseTransition computerTimer = new PauseTransition();
    /** Collects a complete trick after a short look at it. */
    private final PauseTransition collectTimer = new PauseTransition();
    private PlayerId lastSayer;
    /** The player whose card has just been played and should fly into the trick. */
    private PlayerId justPlayed;
    /** True while the trick slides to its winner; clicks are ignored meanwhile. */
    private boolean collecting;
    private boolean animated = true;
    private final Announcements announcements = new Announcements();
    private boolean showAnnouncements;
    /** A window-like panel in front of the table (menu, last trick, ...); the game waits meanwhile. */
    private Node overlay;
    private Pos overlayPosition = Pos.CENTER;

    GameController(final long seed, final Settings settings, final SoundPlayer sounds) {
        this.session = new Session(seed, PlayerId.RIGHT);
        this.seeds = new Random(seed);
        this.settings = settings;
        this.sounds = sounds;
        this.computer = settings.strength().create(seed);
        this.rules = new RulesView(this.texts, closeButton());
        useDeck(settings.deck());
        this.computerTimer.setOnFinished(event -> computerStep());
        this.collectTimer.setOnFinished(event -> onCollect());
    }

    Parent node() {
        return this.screen.node();
    }

    /** Deals the first game. */
    void start() {
        newGame();
    }

    /** Switches the card animations on or off; off is used for screenshots. */
    void setAnimated(final boolean animated) {
        this.animated = animated;
    }

    Game game() {
        return this.session.game();
    }

    Seat humanSeat() {
        return this.session.seatOf(PlayerId.HUMAN);
    }

    /** Tells whether a computer player has to act next. */
    boolean isComputerTurn() {
        final var acting = game().actingSeat();
        return acting != null && this.session.playerAt(acting) != PlayerId.HUMAN;
    }

    // ----------------------------------------------------------------------------------------
    // Flow

    private void newGame() {
        if (this.session.isGameRunning()) {
            this.session.abandonGame();
        }
        this.overlay = null;
        this.tip = null;
        this.resultSounded = false;
        this.session.startGame();
        this.bubbles.clear();
        this.discardSelection.clear();
        this.lastSayer = null;
        this.announcements.reset();
        this.showAnnouncements = false;
        refresh();
    }

    /** Lets the computer player on turn act once. */
    void computerStep() {
        if (!isComputerTurn()) {
            return;
        }
        this.tip = null;
        final var game = game();
        final var acting = game.actingSeat();
        if (game.phase() == Phase.BIDDING) {
            applyBid(acting, this.computer.acceptBid(new PlayerView(game, acting)));
        } else {
            if (game.phase() == Phase.PLAYING) {
                this.justPlayed = this.session.playerAt(acting);
                sound(Sound.CARD);
            }
            ComputerMove.perform(game, this.computer);
        }
        if (game.actingSeat() == humanSeat()) {
            sound(Sound.TURN);
        }
        refresh();
    }

    private void applyBid(final Seat seat, final boolean accept) {
        this.tip = null;
        final var game = game();
        final var player = this.session.playerAt(seat);
        if (accept) {
            if (game.isAskingToSay()) {
                this.bubbles.put(player, String.valueOf(game.pendingBidValue()));
                this.lastSayer = player;
            } else {
                this.bubbles.put(player, this.texts.get("bid.bubble.yes"));
            }
            game.acceptBid();
        } else {
            this.bubbles.put(player, this.texts.get("bid.bubble.pass"));
            game.passBid();
        }
    }

    private void refresh() {
        this.computerTimer.stop();
        this.collectTimer.stop();
        final var game = game();
        if (game.phase() == Phase.FINISHED && !this.resultSounded) {
            this.resultSounded = true;
            sound(humanWon(game) ? Sound.WON : Sound.LOST);
        }
        renderTopBar(game);
        renderOpponents(game);
        renderCenter(game);
        renderHand(game);
        renderPanelAndHint(game);
        this.screen.setOverlay(this.overlay, this.overlayPosition);
        if (this.overlay == null && isComputerTurn()) {
            this.computerTimer.setDuration(delay(game));
            this.computerTimer.playFromStart();
        }
        if (this.overlay == null && game.phase() == Phase.TRICK_COMPLETE && !this.collecting) {
            // The complete trick stays a moment so it can be looked at, longer if the own card may still
            // be taken back; then it is collected without a click.
            this.collectTimer.setDuration(game.canTakeBack(humanSeat()) ? TAKE_BACK_DELAY : TRICK_DELAY);
            this.collectTimer.playFromStart();
        }
    }

    private Duration delay(final Game game) {
        switch (game.phase()) {
            case BIDDING:
                return BID_DELAY;
            case PLAYING:
                // Right after the player's own card, wait longer so it can still be taken back.
                return game.canTakeBack(humanSeat()) ? TAKE_BACK_DELAY : PLAY_DELAY;
            default:
                return DECIDE_DELAY;
        }
    }

    // ----------------------------------------------------------------------------------------
    // Player actions

    void onBid(final boolean accept) {
        applyBid(humanSeat(), accept);
        refresh();
    }

    void onTakeSkat() {
        this.tip = null;
        game().takeSkat();
        refresh();
    }

    void onPlayHand() {
        this.tip = null;
        game().playHand();
        refresh();
    }

    void onDiscard() {
        this.tip = null;
        game().discard(this.discardSelection.get(0), this.discardSelection.get(1));
        this.discardSelection.clear();
        refresh();
    }

    void onDeclare(final Declaration declaration) {
        this.tip = null;
        game().declare(declaration);
        refresh();
    }

    void onCard(final Card card) {
        this.tip = null;
        final var game = game();
        if (game.phase() == Phase.PLAYING && game.actingSeat() == humanSeat()) {
            this.justPlayed = PlayerId.HUMAN;
            sound(Sound.CARD);
            game.play(card);
        } else if (game.phase() == Phase.DISCARD && game.declarer() == humanSeat()) {
            if (!this.discardSelection.remove(card)) {
                if (this.discardSelection.size() == 2) {
                    this.discardSelection.remove(0);
                }
                this.discardSelection.add(card);
            }
        }
        refresh();
    }

    /** Collects the complete trick; called by the timer after a short look at the trick. */
    void onCollect() {
        final var game = game();
        if (this.collecting || game.phase() != Phase.TRICK_COMPLETE) {
            return;
        }
        this.tip = null;
        sound(Sound.COLLECT);
        if (!this.animated) {
            game.collectTrick();
            refresh();
            return;
        }
        // While the trick slides to its winner the table takes no clicks, so nothing can change the
        // game in between; the check on the game is a second safety net.
        this.collecting = true;
        this.screen.setInputBlocked(true);
        this.screen.animateCollect(spot(this.session.playerAt(game.currentTrickWinner())), () -> {
            this.collecting = false;
            this.screen.setInputBlocked(false);
            if (game == game() && game.phase() == Phase.TRICK_COMPLETE) {
                game.collectTrick();
            }
            refresh();
        });
    }

    void onTakeBack() {
        if (this.collecting) {
            return;
        }
        this.tip = null;
        game().takeBack(humanSeat());
        refresh();
    }

    /** Asks the computer for the best move and shows it with its reason; nothing is played yet. */
    void onTip() {
        final var game = game();
        if (game.actingSeat() != humanSeat()) {
            return;
        }
        final var view = new PlayerView(game, humanSeat());
        switch (game.phase()) {
            case BIDDING:
                this.tip = this.advisor.adviseBid(view);
                break;
            case SKAT_DECISION:
                this.tip = this.advisor.adviseSkat(view);
                break;
            case DISCARD:
                this.tip = this.advisor.adviseDiscard(view);
                this.discardSelection.clear();
                this.discardSelection.addAll(this.tip.cards());
                break;
            case DECLARATION:
                this.tip = this.advisor.adviseDeclaration(view);
                // Set the announcements to the suggested game, so the marked button plays exactly it.
                this.announcements.reset();
                if (this.tip.declaration().isOuvert()) {
                    this.announcements.toggleOuvert();
                    this.showAnnouncements = true;
                }
                break;
            default:
                this.tip = this.advisor.advisePlay(view);
                break;
        }
        refresh();
    }

    /** Opens the rules at the chapter that explains the current situation. */
    void onWhy() {
        showOverlay(this.rules.node(topicFor(game())), Pos.CENTER);
    }

    void onRules() {
        showOverlay(this.rules.node(RuleTopic.OVERVIEW), Pos.CENTER);
    }

    void onSettings() {
        showOverlay(settingsPanel(), Pos.CENTER);
    }

    void onAllTricks() {
        showOverlay(allTricksPanel(), Pos.CENTER);
    }

    void onToggleSound() {
        this.settings.setSoundOn(!this.settings.isSoundOn());
        refresh();
    }

    private static RuleTopic topicFor(final Game game) {
        switch (game.phase()) {
            case BIDDING:
            case PASSED_IN:
                return RuleTopic.BIDDING;
            case SKAT_DECISION:
            case DISCARD:
                return RuleTopic.SKAT;
            case DECLARATION:
                return RuleTopic.VALUE;
            case FINISHED:
                return RuleTopic.WINNING;
            default:
                return RuleTopic.FOLLOW;
        }
    }

    private void sound(final Sound sound) {
        if (this.settings.isSoundOn()) {
            this.sounds.play(sound);
        }
    }

    void onNextGame() {
        newGame();
    }

    void onMoreAnnouncements() {
        this.showAnnouncements = true;
        refresh();
    }

    void onMenu() {
        showOverlay(menuPanel(), Pos.TOP_RIGHT);
    }

    void onLastTrick() {
        showOverlay(lastTrickPanel(), Pos.CENTER);
    }

    // ----------------------------------------------------------------------------------------
    // Rendering

    private void renderTopBar(final Game game) {
        final var items = new ArrayList<String>();
        final String title;
        String points = null;
        switch (game.phase()) {
            case BIDDING:
                title = this.texts.get("top.bidding");
                items.add(this.texts.get("top.dealer", name(this.session.dealer())));
                items.add(this.texts.get("top.yourSeat", this.texts.seat(humanSeat())));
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
                if (game.phase() == Phase.DECLARATION && game.declarer() == humanSeat() && !game.isHand()) {
                    points = this.texts.get("points.skat", Card.totalPoints(game.skat()));
                }
                break;
            default:
                // Ordered by importance: if the top bar is too narrow, the bid is left out first.
                title = this.describe.gameName(game.declaration());
                items.add(teamLine(game));
                if (game.phase() != Phase.FINISHED) {
                    items.add(this.texts.get("top.trick", Math.min(game.tricks().size() + 1, GameResult.TRICKS)));
                }
                items.add(this.texts.get("top.bid", game.bid()));
                points = pointsBadge(game);
                break;
        }
        final var sound = button(this.texts.get(this.settings.isSoundOn() ? "sound.on" : "sound.off"),
                event -> onToggleSound(),
                "top-button");
        final var menu = button(this.texts.get("menu.button"), event -> onMenu(), "top-button");
        this.screen.setTopBar(title, items, points, sound, menu);
    }

    /** Returns who plays with whom, e.g. "Du spielst allein" or "Du und Ludwig gegen Richard". */
    private String teamLine(final Game game) {
        final var declarer = this.session.playerAt(game.declarer());
        if (declarer == PlayerId.HUMAN) {
            return this.texts.get("team.youAlone");
        }
        return this.texts.get("team.withPartner", name(partnerOfHuman(declarer)), name(declarer));
    }

    private static PlayerId partnerOfHuman(final PlayerId declarer) {
        return declarer == PlayerId.LEFT ? PlayerId.RIGHT : PlayerId.LEFT;
    }

    private String pointsBadge(final Game game) {
        final var human = humanSeat();
        final var declarer = game.declarer();
        // The skat only counts once the player may know it: as declarer after taking it up, or at the end.
        final var skatKnown = human == declarer && !game.isHand();
        final var declarerPoints = game.phase() == Phase.FINISHED ? game.result().declarerPoints()
                : game.trickPoints(declarer) + (skatKnown ? Card.totalPoints(game.skat()) : 0);
        var opponentPoints = 0;
        for (final var seat : Seat.values()) {
            if (seat != declarer) {
                opponentPoints += game.trickPoints(seat);
            }
        }
        if (game.phase() == Phase.FINISHED) {
            opponentPoints = TOTAL_POINTS - declarerPoints;
        }
        if (human == declarer) {
            return this.texts.get("points.declarer", declarerPoints, opponentPoints);
        }
        return this.texts.get("points.opponents", opponentPoints, name(this.session.playerAt(declarer)),
                declarerPoints);
    }

    private void renderOpponents(final Game game) {
        for (final var player : List.of(PlayerId.LEFT, PlayerId.RIGHT)) {
            final var seat = this.session.seatOf(player);
            final var cards = game.hand(seat).size();
            final var role = cards > 0 ? this.texts.get("role.withCards", this.texts.seat(seat), cards)
                    : this.texts.seat(seat);
            final var bubble = game.phase() == Phase.BIDDING ? this.bubbles.get(player) : null;
            final var active = game.actingSeat() == seat;
            final var team = team(game, player);
            final var teamText = teamText(team);
            this.screen.setOpponent(player == PlayerId.LEFT, name(player), role, cards, bubble, active, team, teamText);
            if (isOpenHand(game, seat)) {
                final var open = new ArrayList<CardView>();
                final var type = game.declaration().type();
                for (final var group : HandGrouping.group(game.hand(seat), type)) {
                    for (final var card : group.cards()) {
                        open.add(cardView(card, TableScreen.OPEN_CARD));
                    }
                }
                this.screen.showOpenCards(player == PlayerId.LEFT, open);
            }
        }
    }

    /** In Ouvert games the declarer's cards lie face up once play has started. */
    private static boolean isOpenHand(final Game game, final Seat seat) {
        final var declaration = game.declaration();
        return declaration != null && declaration.isOuvert() && seat == game.declarer()
                && (game.phase() == Phase.PLAYING || game.phase() == Phase.TRICK_COMPLETE);
    }

    /** Returns the side of a computer player as seen by the human player. */
    private TableScreen.Team team(final Game game, final PlayerId player) {
        if (game.declarer() == null) {
            return TableScreen.Team.NONE;
        }
        final var declarer = this.session.playerAt(game.declarer());
        if (declarer == PlayerId.HUMAN) {
            return TableScreen.Team.OPPONENT;
        }
        return player == declarer ? TableScreen.Team.DECLARER : TableScreen.Team.PARTNER;
    }

    private String teamText(final TableScreen.Team team) {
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

    private void renderCenter(final Game game) {
        this.screen.clearCenter();
        switch (game.phase()) {
            case BIDDING:
            case SKAT_DECISION:
                this.screen.setSkatBacks(this.texts.get("table.skat"));
                break;
            case DISCARD:
                if (game.declarer() == humanSeat()) {
                    this.screen.setDiscardSlots(this.texts.get("table.discardSlots"), selectedView(0), selectedView(1));
                }
                break;
            case PLAYING:
            case TRICK_COMPLETE:
                renderTrick(game);
                break;
            default:
                break;
        }
    }

    private Node selectedView(final int index) {
        return index < this.discardSelection.size()
                ? cardView(this.discardSelection.get(index), TableScreen.TRICK_CARD)
                : null;
    }

    /** Shows the trick; the labels carry the playing order ("1. Ludwig") once a card lies there. */
    private void renderTrick(final Game game) {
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
        final var humanToPlay = game.phase() == Phase.PLAYING && game.actingSeat() == humanSeat();
        final var emptyText = this.texts.get(humanToPlay ? "table.ownTurn" : "table.ownCard");
        for (final var player : PlayerId.values()) {
            final var position = order.get(player);
            final var label = position == null
                    ? name(player)
                    : this.texts.get("table.trickOrder", position, name(player));
            this.screen.setTrickSpot(spot(player), label, cards.get(player), emptyText, humanToPlay);
        }
        if (this.animated && this.justPlayed != null && cards.containsKey(this.justPlayed)) {
            this.screen.animateArrival(spot(this.justPlayed));
        }
        this.justPlayed = null;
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

    private static TableScreen.Spot spot(final PlayerId player) {
        switch (player) {
            case LEFT:
                return TableScreen.Spot.LEFT;
            case RIGHT:
                return TableScreen.Spot.RIGHT;
            default:
                return TableScreen.Spot.OWN;
        }
    }

    private void renderHand(final Game game) {
        final var human = humanSeat();
        final List<Card> hand = game.phase() == Phase.FINISHED ? List.of() : game.hand(human);
        final var type = game.declaration() == null ? null : game.declaration().type();
        final var playing = game.phase() == Phase.PLAYING && game.actingSeat() == human;
        final var discarding = game.phase() == Phase.DISCARD && game.declarer() == human;
        final List<Card> playable = playing ? game.playableCards() : List.of();
        final var tipCard = playing && this.tip != null && this.tip.cards().size() == 1 ? this.tip.card() : null;

        final var cardWidth = hand.size() > GameResult.TRICKS ? TableScreen.SMALL_HAND_CARD : TableScreen.HAND_CARD;
        final var labels = new ArrayList<String>();
        final var groups = new ArrayList<List<CardView>>();
        for (final var group : HandGrouping.group(hand, type)) {
            labels.add(this.describe.groupLabel(group, type));
            final var views = new ArrayList<CardView>();
            for (final var card : group.cards()) {
                final var view = cardView(card, cardWidth);
                if (playing) {
                    final var canPlay = playable.contains(card);
                    if (card == tipCard) {
                        view.setState(CardView.State.TIP);
                    } else {
                        view.setState(canPlay ? CardView.State.PLAYABLE : CardView.State.DIMMED);
                    }
                    if (canPlay) {
                        makeClickable(view);
                    }
                } else if (discarding) {
                    view.setState(this.discardSelection.contains(card) ? CardView.State.SELECTED
                            : CardView.State.NORMAL);
                    makeClickable(view);
                }
                views.add(view);
            }
            groups.add(views);
        }
        this.screen.setHand(labels, groups);
    }

    private void makeClickable(final CardView view) {
        view.getStyleClass().add("clickable");
        view.setOnMouseClicked(event -> onCard(view.card()));
    }

    private void renderPanelAndHint(final Game game) {
        final var human = humanSeat();
        final var acting = game.actingSeat();
        final var humanActs = acting == human;
        final var actingName = acting == null ? "" : name(this.session.playerAt(acting));
        Node panel = null;
        String hint;
        final var buttons = new ArrayList<Button>();
        switch (game.phase()) {
            case BIDDING:
                if (humanActs) {
                    panel = biddingPanel(game);
                    hint = this.texts.get(game.isAskingToSay() ? "hint.bid.say" : "hint.bid.hold",
                            game.pendingBidValue());
                } else {
                    hint = this.texts.get("hint.thinking", actingName);
                }
                break;
            case SKAT_DECISION:
                if (humanActs) {
                    panel = skatPanel(game);
                    hint = this.texts.get("hint.skat");
                } else {
                    hint = this.texts.get("hint.computerWonBidding", actingName, game.bid());
                }
                break;
            case DISCARD:
                if (humanActs) {
                    hint = discardHint();
                    final var discard = button(this.texts.get("button.discard"), event -> onDiscard(), "go");
                    discard.setDisable(this.discardSelection.size() != 2);
                    buttons.add(discard);
                    if (!this.discardSelection.isEmpty()) {
                        buttons.add(button(this.texts.get("button.clearSelection"), event -> {
                            this.tip = null;
                            this.discardSelection.clear();
                            refresh();
                        }));
                    }
                } else {
                    hint = this.texts.get("hint.computerDiscards", actingName);
                }
                break;
            case DECLARATION:
                if (humanActs) {
                    panel = declarationPanel(game);
                    hint = this.texts.get("hint.declare", game.bid());
                } else {
                    hint = this.texts.get("hint.computerDeclares", actingName);
                }
                break;
            case PLAYING:
                hint = playingHint(game, humanActs, actingName);
                break;
            case TRICK_COMPLETE:
                hint = trickHint(game);
                break;
            case FINISHED:
                panel = resultPanel(game);
                hint = nextGameHint();
                break;
            default:
                panel = passedInPanel();
                hint = nextGameHint();
                break;
        }
        if (humanActs) {
            buttons.add(button(this.texts.get("button.tip"), event -> onTip()));
            if (this.tip != null) {
                hint = tipText(game);
            }
        }
        buttons.add(button(this.texts.get("button.why"), event -> onWhy()));
        if (game.phase() == Phase.PLAYING || game.phase() == Phase.TRICK_COMPLETE) {
            addPlayButtons(game, buttons);
        }
        this.screen.setPanel(panel);
        this.screen.setHint(hint, buttons);
    }

    /** Returns the tip as a sentence, e.g. "Tipp: Leg das Rot-Ass. Ein Ass bringt oft gleich 11 Augen." */
    private String tipText(final Game game) {
        final String action;
        switch (game.phase()) {
            case BIDDING:
                if (!this.tip.accept()) {
                    action = this.texts.get("tip.bid.pass");
                } else {
                    action = this.texts.get(game.isAskingToSay() ? "tip.bid.say" : "tip.bid.hold",
                            game.pendingBidValue());
                }
                break;
            case SKAT_DECISION:
                action = this.texts.get(this.tip.accept() ? "tip.skat.take" : "tip.skat.hand");
                break;
            case DISCARD:
                action = this.texts.get("tip.discard", this.texts.cardWithArticle(this.tip.cards().get(0)),
                        this.texts.cardWithArticle(this.tip.cards().get(1)));
                break;
            case DECLARATION:
                action = this.texts.get("tip.declare", this.describe.gameName(this.tip.declaration()));
                break;
            default:
                action = this.texts.get("tip.play", this.texts.cardWithArticle(this.tip.card()));
                break;
        }
        var partner = "";
        if (game.declarer() != null && this.session.playerAt(game.declarer()) != PlayerId.HUMAN) {
            partner = name(partnerOfHuman(this.session.playerAt(game.declarer())));
        }
        return action + " " + this.describe.tipReason(this.tip, partner);
    }

    /** Marks the button the tip suggests with a glow. */
    private void markTip(final Button button, final boolean suggested) {
        if (this.tip != null && suggested) {
            button.getStyleClass().add("tip");
        }
    }

    /** Buttons that help while playing: take back the own card and look at the last trick. */
    private void addPlayButtons(final Game game, final List<Button> buttons) {
        if (game.canTakeBack(humanSeat())) {
            buttons.add(button(this.texts.get("button.takeBack"), event -> onTakeBack()));
        }
        if (!game.tricks().isEmpty()) {
            buttons.add(button(this.texts.get("button.lastTrick"), event -> onLastTrick()));
        }
    }

    private String playingHint(final Game game, final boolean humanActs, final String actingName) {
        var prefix = "";
        if (game.tricks().isEmpty() && game.currentTrick().isEmpty()) {
            final var declarer = this.session.playerAt(game.declarer());
            final var gameName = this.describe.gameName(game.declaration());
            prefix = declarer == PlayerId.HUMAN ? this.texts.get("hint.youPlay", gameName) + " "
                    : this.texts.get("hint.declarerPlays", name(declarer), gameName,
                            name(partnerOfHuman(declarer))) + " ";
        }
        if (!humanActs) {
            return prefix + this.texts.get("hint.turn", actingName);
        }
        return prefix + this.texts.get("hint.yourTurn") + " "
                + this.describe.playHint(game.hand(humanSeat()), game.currentTrick(), game.declaration().type());
    }

    private String trickHint(final Game game) {
        final var winner = this.session.playerAt(game.currentTrickWinner());
        final var sum = this.describe.trickSum(game.currentTrick());
        if (winner == PlayerId.HUMAN) {
            return this.texts.get("hint.trick.you", sum);
        }
        return this.texts.get("hint.trick.other", name(winner), sum);
    }

    private String discardHint() {
        if (this.discardSelection.size() < 2) {
            return this.texts.get("hint.discard.choose");
        }
        final var first = this.texts.card(this.discardSelection.get(0));
        final var second = this.texts.card(this.discardSelection.get(1));
        return this.texts.get("hint.discard.selected", first, second, Card.totalPoints(this.discardSelection));
    }

    private String nextGameHint() {
        final var nextDealer = this.session.dealer().next();
        return nextDealer == PlayerId.HUMAN ? this.texts.get("hint.nextGame.you")
                : this.texts.get("hint.nextGame.other", name(nextDealer));
    }

    // ----------------------------------------------------------------------------------------
    // Panels

    private Node biddingPanel(final Game game) {
        final var value = game.pendingBidValue();
        final String situation;
        final String question;
        final Button yes;
        if (game.isAskingToSay()) {
            situation = game.currentBid() == 0 ? this.texts.get("bid.nobodyYet")
                    : this.texts.get("bid.current", game.currentBid());
            question = this.texts.get("bid.question.say", value);
            yes = value > 0 ? button(this.texts.get("button.say", value), event -> onBid(true), "go", "big") : null;
        } else {
            situation = this.texts.get("bid.says", name(this.lastSayer), value);
            question = this.texts.get("bid.question.hold", value);
            yes = button(this.texts.get("button.hold"), event -> onBid(true), "go", "big");
        }
        final var answers = new HBox(18);
        answers.setAlignment(Pos.CENTER);
        if (yes != null) {
            markTip(yes, this.tip != null && this.tip.accept());
            answers.getChildren().add(yes);
        }
        final var pass = button(this.texts.get("button.pass"), event -> onBid(false), "no", "big");
        markTip(pass, this.tip != null && !this.tip.accept());
        answers.getChildren().add(pass);

        final var help = biddingHelp(game.hand(humanSeat()));
        return panel(500, label(situation, "panel-text"), label(question, "panel-title"), answers, helpBox(help));
    }

    /** The bidding help; a value that only holds without the skat says so. */
    private String biddingHelp(final List<Card> hand) {
        final var withSkat = HandEvaluator.maxBid(hand);
        final var withHand = HandEvaluator.maxBidWithHand(hand);
        if (withHand > withSkat) {
            return withSkat > 0 ? this.texts.get("bid.help.reachHand", withHand, withSkat)
                    : this.texts.get("bid.help.onlyHand", withHand);
        }
        return withSkat > 0 ? this.texts.get("bid.help.reach", withSkat) : this.texts.get("bid.help.weak");
    }

    private Node skatPanel(final Game game) {
        final var take = button(this.texts.get("button.takeSkat"), event -> onTakeSkat(), "go", "big");
        final var hand = button(this.texts.get("button.playHand"), event -> onPlayHand(), "big");
        markTip(take, this.tip != null && this.tip.accept());
        markTip(hand, this.tip != null && !this.tip.accept());
        final var answers = new HBox(18, take, hand);
        answers.setAlignment(Pos.CENTER);
        return panel(520, label(this.texts.get("skat.title"), "panel-title"),
                label(this.texts.get("skat.question", game.bid()), "panel-text"), answers);
    }

    private Node declarationPanel(final Game game) {
        final var cards = new ArrayList<Card>(game.hand(humanSeat()));
        cards.addAll(game.isHand() ? List.of() : game.skat());
        final var title = label(this.texts.get("declare.title"), "panel-heading");
        final var bid = label(this.texts.get("top.bid", game.bid()), "panel-note");
        bid.setWrapText(false);
        final var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        final var header = new HBox(12, title, spacer, bid);
        header.setAlignment(Pos.BASELINE_LEFT);

        final var grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setAlignment(Pos.CENTER);
        final GameType[] types = {GameType.ACORNS, GameType.LEAVES, GameType.HEARTS, GameType.BELLS, GameType.GRAND,
            GameType.NULL};
        for (var i = 0; i < types.length; i++) {
            grid.add(gameButton(game, cards, types[i]), i % 3, i / 3);
        }
        return panel(560, header, grid, announcementsBox(game));
    }

    /** The "Weitere Ansagen" part: a single button at first, the three announcements after a click. */
    private Node announcementsBox(final Game game) {
        if (!this.showAnnouncements) {
            final var more = button(this.texts.get("declare.more"), event -> onMoreAnnouncements());
            final var row = new HBox(more);
            row.setAlignment(Pos.CENTER_LEFT);
            return row;
        }
        final var hand = game.isHand();
        final var chosen = this.announcements;
        final var toggles = new HBox(10, label(this.texts.get("declare.moreTitle"), "panel-text"),
                toggle(this.texts.get("declare.schneider"), chosen.isSchneider(), hand, chosen::toggleSchneider),
                toggle(this.texts.get("declare.schwarz"), chosen.isSchwarz(), hand, chosen::toggleSchwarz),
                toggle(this.texts.get("declare.ouvert"), chosen.isOuvert(), true, chosen::toggleOuvert));
        toggles.setAlignment(Pos.CENTER);
        final String note;
        if (!hand) {
            note = this.texts.get("declare.onlyHand");
        } else if (this.announcements.isOuvert()) {
            note = this.texts.get("declare.ouvertNote");
        } else {
            note = this.texts.get("declare.handNote");
        }
        final var box = new VBox(6, toggles, label(note, "panel-note"));
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private Button toggle(final String text, final boolean on, final boolean enabled, final Runnable change) {
        final var toggle = button(text, event -> {
            change.run();
            refresh();
        }, "toggle");
        if (on) {
            toggle.getStyleClass().add("on");
        }
        toggle.setDisable(!enabled);
        return toggle;
    }

    private Button gameButton(final Game game, final List<Card> cards, final GameType type) {
        final var declaration = this.announcements.declaration(type, game.isHand());
        final var name = label(type.isSuitGame() ? this.texts.suit(type.trumpSuit()) : this.texts.game(type),
                "game-name");
        name.setWrapText(false);
        name.setGraphic(gameSymbol(type));
        name.setContentDisplay(ContentDisplay.LEFT);
        name.setGraphicTextGap(8);
        final Label valueLabel;
        var reaches = false;
        if (declaration == null) {
            valueLabel = label(this.texts.get("declare.notPossible"), "game-value");
        } else {
            final var value = HandEvaluator.value(cards, declaration);
            reaches = value >= game.bid();
            valueLabel = label(reaches
                    ? this.texts.get("declare.value", value)
                    : this.texts.get("declare.tooLow", value), "game-value");
        }
        final var content = new VBox(4, name, valueLabel);
        content.setAlignment(Pos.CENTER);
        final var button = new Button();
        button.setGraphic(content);
        button.getStyleClass().add("game-button");
        if (!reaches) {
            button.getStyleClass().add("weak");
        }
        button.setDisable(declaration == null || !game.canDeclare(declaration));
        button.setOnAction(event -> onDeclare(declaration));
        markTip(button, this.tip != null && declaration != null && declaration.equals(this.tip.declaration()));
        return button;
    }

    private Node gameSymbol(final GameType type) {
        if (type.isSuitGame()) {
            return SuitSymbol.create(type.trumpSuit(), 0, 0, 28, this.settings.deck().isFrench());
        }
        if (type == GameType.GRAND) {
            final var four = new GridPane();
            four.setHgap(1);
            four.setVgap(1);
            final var suits = Suit.values();
            for (var i = 0; i < suits.length; i++) {
                four.add(SuitSymbol.create(suits[i], 0, 0, 14, this.settings.deck().isFrench()), i % 2, i / 2);
            }
            return four;
        }
        return label("0", "null-symbol");
    }

    /** Tells whether the human player's side won the finished game. */
    private boolean humanWon(final Game game) {
        final var declarerWon = game.result().isWon();
        return this.session.playerAt(game.declarer()) == PlayerId.HUMAN ? declarerWon : !declarerWon;
    }

    private Node resultPanel(final Game game) {
        final var result = game.result();
        final var declarer = this.session.playerAt(game.declarer());
        final var title = humanWon(game)
                ? label(this.texts.get("result.won"), "result-won")
                : label(this.texts.get("result.lost"), "result-lost");
        final var gameName = this.describe.gameName(result.declaration());
        final var outcome = declarer == PlayerId.HUMAN
                ? this.texts.get(result.isWon() ? "result.you.won" : "result.you.lost", gameName)
                : this.texts.get(result.isWon() ? "result.other.won" : "result.other.lost", name(declarer), gameName);
        final var lines = new ArrayList<Node>();
        lines.add(title);
        lines.add(label(outcome, "panel-text"));
        lines.add(label(this.describe.calculation(result), "panel-text"));
        if (result.declaration().type() != GameType.NULL) {
            lines.add(label(this.texts.get("result.points", result.declarerPoints(),
                    TOTAL_POINTS - result.declarerPoints()),
                    "panel-note"));
        }
        final var next = new HBox(18, button(this.texts.get("button.nextGame"), event -> onNextGame(), "go", "big"),
                button(this.texts.get("button.allTricks"), event -> onAllTricks(), "big"));
        next.setAlignment(Pos.CENTER);
        lines.add(next);
        return panel(600, lines.toArray(Node[]::new));
    }

    /** All tricks of the game in playing order, three per row, and the skat at the end. */
    private Node allTricksPanel() {
        final var game = game();
        final var grid = new GridPane();
        grid.setHgap(30);
        grid.setVgap(10);
        grid.setAlignment(Pos.CENTER);
        final var tricks = game.tricks();
        for (var i = 0; i < tricks.size(); i++) {
            final var trick = tricks.get(i);
            final var winner = this.session.playerAt(trick.winner());
            final var text = winner == PlayerId.HUMAN ? this.texts.get("allTricks.you", i + 1)
                    : this.texts.get("allTricks.other", i + 1, name(winner));
            grid.add(cardRow(text, trick.cards()), i % ALL_TRICKS_COLUMNS, i / ALL_TRICKS_COLUMNS);
        }
        final var skat = this.texts.get("allTricks.skat", Card.totalPoints(game.skat()));
        final var index = tricks.size();
        grid.add(cardRow(skat, game.skat()), index % ALL_TRICKS_COLUMNS, index / ALL_TRICKS_COLUMNS);
        return panel(820, label(this.texts.get("allTricks.title"), "panel-title"), grid, closeButton());
    }

    private Node cardRow(final String text, final List<Card> cards) {
        final var row = new HBox(4);
        for (final var card : cards) {
            row.getChildren().add(cardView(card, SMALL_CARD));
        }
        return new VBox(4, label(text, "panel-note"), row);
    }

    // ----------------------------------------------------------------------------------------
    // Menu and windows in front of the table

    private void showOverlay(final Node node, final Pos position) {
        this.overlay = node;
        this.overlayPosition = position;
        refresh();
    }

    void closeOverlay() {
        this.overlay = null;
        refresh();
    }

    private Node menuPanel() {
        final var items = new ArrayList<Node>();
        items.add(menuItem(this.texts.get("menu.newGame"), event -> {
            if (this.session.isGameRunning()) {
                showOverlay(confirmPanel(this.texts.get("confirm.newGame.title"),
                        this.texts.get("confirm.newGame.text"),
                        this.texts.get("confirm.newGame.yes"), this::newGame), Pos.CENTER);
            } else {
                newGame();
            }
        }));
        if (!game().tricks().isEmpty()) {
            items.add(menuItem(this.texts.get("menu.lastTrick"), event -> onLastTrick()));
        }
        items.add(menuItem(this.texts.get("menu.settings"), event -> onSettings()));
        items.add(menuItem(this.texts.get("menu.rules"), event -> onRules()));
        items.add(menuItem(this.texts.get("menu.quit"), event -> showOverlay(confirmPanel(
                this.texts.get("confirm.quit.title"),
                this.session.isGameRunning() ? this.texts.get("confirm.quit.text") : "",
                this.texts.get("confirm.quit.yes"), Platform::exit), Pos.CENTER)));
        items.add(menuItem(this.texts.get("menu.back"), event -> closeOverlay()));
        final var menu = new VBox(8);
        menu.getChildren().addAll(items);
        menu.getStyleClass().add("menu-panel");
        menu.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return menu;
    }

    /** The settings window: strength of the computer players and sound; changes count at once. */
    private Node settingsPanel() {
        final var strengths = new VBox(8);
        for (final var strength : Strength.values()) {
            // Wrapping labels inside a button are measured too tall, so these short texts stay on one line.
            final var name = label(this.texts.get("strength." + strength.name()), "panel-heading");
            final var note = label(this.texts.get("strength.text." + strength.name()), "panel-note");
            name.setWrapText(false);
            note.setWrapText(false);
            final var text = new VBox(2, name, note);
            final var choice = new Button();
            choice.setGraphic(text);
            choice.getStyleClass().add("strength-choice");
            if (strength == this.settings.strength()) {
                choice.getStyleClass().add("on");
            }
            choice.setMaxWidth(Double.MAX_VALUE);
            choice.setOnAction(event -> {
                this.settings.setStrength(strength);
                this.computer = strength.create(this.seeds.nextLong());
                onSettings();
            });
            strengths.getChildren().add(choice);
        }
        final var sound = button(this.texts.get(this.settings.isSoundOn() ? "sound.on" : "sound.off"), event -> {
            this.settings.setSoundOn(!this.settings.isSoundOn());
            onSettings();
        }, "toggle");
        if (this.settings.isSoundOn()) {
            sound.getStyleClass().add("on");
        }
        final var soundRow = new HBox(14, label(this.texts.get("settings.sound"), "panel-heading"), sound);
        soundRow.setAlignment(Pos.CENTER_LEFT);
        final var panel = panel(640, label(this.texts.get("settings.title"), "panel-title"),
                label(this.texts.get("settings.strength"), "panel-heading"), strengths,
                label(this.texts.get("settings.deck"), "panel-heading"), deckChoice(), soundRow, closeButton());
        panel.setAlignment(Pos.TOP_LEFT);
        return panel;
    }

    /** One button per card deck with an Ober and an ace as samples; the chosen deck is framed green. */
    private Node deckChoice() {
        final var decks = new HBox(10);
        for (final var deck : CardDeck.values()) {
            final var samples = new HBox(4,
                    new CardView(Card.of(Suit.LEAVES, Rank.OBER), SAMPLE_CARD, this.texts, deck),
                    new CardView(Card.of(Suit.HEARTS, Rank.ACE), SAMPLE_CARD, this.texts, deck));
            samples.setAlignment(Pos.CENTER);
            final var name = label(this.texts.get("deck." + deck.name()), "panel-text");
            name.setWrapText(false);
            final var content = new VBox(6, samples, name);
            content.setAlignment(Pos.CENTER);
            final var choice = new Button();
            choice.setGraphic(content);
            choice.getStyleClass().add("strength-choice");
            if (deck == this.settings.deck()) {
                choice.getStyleClass().add("on");
            }
            choice.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(choice, Priority.ALWAYS);
            choice.setOnAction(event -> {
                this.settings.setDeck(deck);
                useDeck(deck);
                onSettings();
            });
            decks.getChildren().add(choice);
        }
        return decks;
    }

    /** Draws the cards of {@code deck} and names them accordingly from now on. */
    private void useDeck(final CardDeck deck) {
        this.texts.setFrench(deck.isFrench());
        this.screen.setDeck(deck);
    }

    private static Button menuItem(final String text, final EventHandler<ActionEvent> action) {
        final var item = button(text, action, "menu-item");
        item.setMaxWidth(Double.MAX_VALUE);
        return item;
    }

    private Node confirmPanel(final String title, final String text, final String yes, final Runnable action) {
        final var answers = new HBox(18,
                button(yes, event -> action.run(), "go", "big"),
                button(this.texts.get("confirm.keepPlaying"), event -> closeOverlay(), "big"));
        answers.setAlignment(Pos.CENTER);
        final var lines = new ArrayList<Node>();
        lines.add(label(title, "panel-title"));
        if (!text.isEmpty()) {
            lines.add(label(text, "panel-text"));
        }
        lines.add(answers);
        return panel(520, lines.toArray(Node[]::new));
    }

    private Node lastTrickPanel() {
        final var tricks = game().tricks();
        if (tricks.isEmpty()) {
            return panel(520, label(this.texts.get("lastTrick.title"), "panel-title"),
                    label(this.texts.get("lastTrick.none"), "panel-text"), closeButton());
        }
        final var trick = tricks.get(tricks.size() - 1);
        final var cards = new HBox(24);
        cards.setAlignment(Pos.CENTER);
        for (var i = 0; i < trick.cards().size(); i++) {
            final var who = label(this.texts.get("table.trickOrder", i + 1,
                    name(this.session.playerAt(trick.playerOf(i)))),
                    "panel-note");
            final var column = new VBox(6, who, cardView(trick.cards().get(i), TableScreen.TRICK_CARD));
            column.setAlignment(Pos.CENTER);
            cards.getChildren().add(column);
        }
        final var winner = this.session.playerAt(trick.winner());
        final var sum = this.describe.trickSum(trick.cards());
        final var text = winner == PlayerId.HUMAN ? this.texts.get("lastTrick.you", sum)
                : this.texts.get("lastTrick.other", name(winner), sum);
        return panel(620, label(this.texts.get("lastTrick.title"), "panel-title"), cards, label(text, "panel-text"),
                closeButton());
    }

    private Node closeButton() {
        final var row = new HBox(button(this.texts.get("button.close"), event -> closeOverlay(), "go", "big"));
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private Node passedInPanel() {
        final var next = new HBox(button(this.texts.get("button.nextGame"), event -> onNextGame(), "go", "big"));
        next.setAlignment(Pos.CENTER);
        return panel(520, label(this.texts.get("passedIn.title"), "panel-title"),
                label(this.texts.get("passedIn.text"), "panel-text"), next);
    }

    // ----------------------------------------------------------------------------------------
    // Small helpers

    private String name(final PlayerId player) {
        return this.texts.player(player);
    }

    private CardView cardView(final Card card, final double width) {
        return new CardView(card, width, this.texts, this.settings.deck());
    }

    private static VBox panel(final double width, final Node... children) {
        final var panel = new VBox(12, children);
        panel.getStyleClass().add("panel");
        panel.setAlignment(Pos.CENTER);
        panel.setMaxWidth(width);
        panel.setMaxHeight(Region.USE_PREF_SIZE);
        return panel;
    }

    private static Label label(final String text, final String styleClass) {
        final var label = new Label(text);
        label.getStyleClass().add(styleClass);
        label.setWrapText(true);
        return label;
    }

    private static Node helpBox(final String text) {
        final var icon = new Label("?");
        icon.getStyleClass().add("help-icon");
        final var sentence = new Label(text);
        sentence.setWrapText(true);
        final var box = new HBox(10, icon, sentence);
        box.getStyleClass().add("help-box");
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static Button button(final String text, final EventHandler<ActionEvent> action,
            final String... styleClasses) {
        final var button = new Button(text);
        button.getStyleClass().addAll(styleClasses);
        button.setOnAction(action);
        return button;
    }
}
