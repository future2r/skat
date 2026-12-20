package name.ulbricht.skat.ui;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.util.Duration;

import name.ulbricht.skat.ai.Advice;
import name.ulbricht.skat.ai.ComputerMove;
import name.ulbricht.skat.ai.ComputerPlayer;
import name.ulbricht.skat.ai.SimplePlayer;
import name.ulbricht.skat.ai.Strength;
import name.ulbricht.skat.engine.Game;
import name.ulbricht.skat.engine.Phase;
import name.ulbricht.skat.engine.PlayerView;
import name.ulbricht.skat.engine.Session;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.PlayerId;
import name.ulbricht.skat.model.Seat;
import name.ulbricht.skat.sound.Sound;

/**
 * Runs the session on screen: reacts to the player's clicks, lets the computer players act one
 * after another with a short pause so the player can follow, and has the current state of the game
 * drawn by the other classes of this package after every change.
 */
final class GameController {

    private static final Duration BID_DELAY = Duration.millis(900);
    private static final Duration PLAY_DELAY = Duration.millis(1000);
    private static final Duration DECIDE_DELAY = Duration.millis(1400);
    /** Pause after the player's own card, so there is time to take it back. */
    private static final Duration TAKE_BACK_DELAY = Duration.millis(2500);
    /** How long a complete trick stays on the table before it is collected. */
    private static final Duration TRICK_DELAY = Duration.millis(2000);

    private final Texts texts = new Texts();
    private final Describe describe = new Describe(this.texts);
    private final TableScreen screen = new TableScreen();
    private final Session session;
    private final Settings settings;
    /** Plays the sounds; only called while the sound is on. */
    private final Consumer<Sound> sounds;
    /** Draws the seeds for the computer players, which are created anew when the strength changes. */
    private final Random seeds;
    private ComputerPlayer computer;
    /** Gives the human player tips with the rules of thumb of the "Normal" strength. */
    private final SimplePlayer advisor = new SimplePlayer();
    private final TableRenderer table;
    private final Hints hints;
    private final GamePanels panels;
    private final DeclarationPanel declaration;
    private final TricksView tricks;
    private final MenuView menu;
    private final SettingsView settingsView;
    private final RulesView rules;
    private final AboutView about;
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
    /** True while the trick slides to its winner; the table takes no input meanwhile. */
    private boolean collecting;
    private boolean animated = true;
    /** A window-like panel in front of the table (menu, last trick, ...); the game waits meanwhile. */
    private Node overlay;
    private Pos overlayPosition = Pos.CENTER;

    GameController(final long seed, final Settings settings, final Consumer<Sound> sounds) {
        this.session = new Session(seed, PlayerId.RIGHT);
        this.seeds = new Random(seed);
        this.settings = settings;
        this.sounds = sounds;
        this.computer = settings.strength().create(seed);
        this.table = new TableRenderer(this, this.screen, this.texts, this.describe, this.session, settings);
        this.hints = new Hints(this.texts, this.describe, this.session);
        this.panels = new GamePanels(this, this.texts, this.describe, this.session);
        this.declaration = new DeclarationPanel(this, this.texts, settings);
        this.tricks = new TricksView(this, this.texts, this.describe, this.session, settings);
        this.menu = new MenuView(this, this.texts, this.session);
        this.settingsView = new SettingsView(this, this.texts, settings);
        this.rules = new RulesView(this.texts, Controls.closeButton(this.texts, this::closeOverlay));
        this.about = new AboutView(this, this.texts);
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
        this.declaration.reset();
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

    /** Shows the current state and lets the next player act after a pause. */
    void refresh() {
        this.computerTimer.stop();
        this.collectTimer.stop();
        final var game = game();
        if (game.phase() == Phase.FINISHED && !this.resultSounded) {
            this.resultSounded = true;
            sound(humanWon(game) ? Sound.WON : Sound.LOST);
        }
        this.table.render(game, this.tip, this.discardSelection, this.bubbles, this.animated ? this.justPlayed : null);
        this.justPlayed = null;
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
        // While the trick slides to its winner the table takes no input; the check on the game is a
        // second safety net.
        this.collecting = true;
        this.screen.setInputBlocked(true);
        this.screen.animateCollect(TableRenderer.spot(this.session.playerAt(game.currentTrickWinner())), () -> {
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
                this.declaration.choose(this.tip.declaration());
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
        showOverlay(this.settingsView.node(), Pos.CENTER);
    }

    /** Opens the window "Über Skat" with the version and the Java, JavaFX and operating system in use. */
    void onAbout() {
        showOverlay(this.about.node(), Pos.CENTER);
    }

    void onAllTricks() {
        showOverlay(this.tricks.allTricks(), Pos.CENTER);
    }

    /** Changes the strength of the computer players at once, also in a running game. */
    void onStrength(final Strength strength) {
        this.settings.setStrength(strength);
        this.computer = strength.create(this.seeds.nextLong());
        onSettings();
    }

    void onDeck(final CardDeck deck) {
        this.settings.setDeck(deck);
        useDeck(deck);
        onSettings();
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
            this.sounds.accept(sound);
        }
    }

    void onNextGame() {
        newGame();
    }

    void onMoreAnnouncements() {
        this.declaration.showAnnouncements();
        refresh();
    }

    void onMenu() {
        showOverlay(this.menu.node(), Pos.TOP_RIGHT);
    }

    void onLastTrick() {
        showOverlay(this.tricks.lastTrick(), Pos.CENTER);
    }

    // ----------------------------------------------------------------------------------------
    // Panel and hint bar

    private void renderPanelAndHint(final Game game) {
        final var human = humanSeat();
        final var acting = game.actingSeat();
        final var humanActs = acting == human;
        final var actingName = acting == null ? "" : this.texts.player(this.session.playerAt(acting));
        Node panel = null;
        String hint;
        final var buttons = new ArrayList<Button>();
        switch (game.phase()) {
            case BIDDING:
                if (humanActs) {
                    panel = this.panels.bidding(game, this.lastSayer, this.tip);
                    hint = this.texts.get(game.isAskingToSay() ? "hint.bid.say" : "hint.bid.hold",
                            game.pendingBidValue());
                } else {
                    hint = this.texts.get("hint.thinking", actingName);
                }
                break;
            case SKAT_DECISION:
                if (humanActs) {
                    panel = this.panels.skat(game, this.tip);
                    hint = this.texts.get("hint.skat");
                } else {
                    hint = this.texts.get("hint.computerWonBidding", actingName, game.bid());
                }
                break;
            case DISCARD:
                if (humanActs) {
                    hint = this.hints.discard(this.discardSelection);
                    final var discard = Controls.button(this.texts.get("button.discard"), event -> onDiscard(), "go");
                    discard.setDisable(this.discardSelection.size() != 2);
                    buttons.add(discard);
                    if (!this.discardSelection.isEmpty()) {
                        buttons.add(Controls.button(this.texts.get("button.clearSelection"), event -> {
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
                    panel = this.declaration.node(game, this.tip);
                    hint = this.texts.get("hint.declare", game.bid());
                } else {
                    hint = this.texts.get("hint.computerDeclares", actingName);
                }
                break;
            case PLAYING:
                hint = this.hints.playing(game, humanActs, actingName);
                break;
            case TRICK_COMPLETE:
                hint = this.hints.trickWon(game);
                break;
            case FINISHED:
                panel = this.panels.result(game, humanWon(game));
                hint = this.hints.nextGame();
                break;
            default:
                panel = this.panels.passedIn();
                hint = this.hints.nextGame();
                break;
        }
        if (humanActs) {
            buttons.add(Controls.button(this.texts.get("button.tip"), event -> onTip()));
            if (this.tip != null) {
                hint = this.hints.tip(game, this.tip);
            }
        }
        buttons.add(Controls.button(this.texts.get("button.why"), event -> onWhy()));
        if (game.phase() == Phase.PLAYING || game.phase() == Phase.TRICK_COMPLETE) {
            addPlayButtons(game, buttons);
        }
        this.screen.setPanel(panel);
        this.screen.setHint(hint, buttons);
    }

    /** Buttons that help while playing: take back the own card and look at the last trick. */
    private void addPlayButtons(final Game game, final List<Button> buttons) {
        if (game.canTakeBack(humanSeat())) {
            buttons.add(Controls.button(this.texts.get("button.takeBack"), event -> onTakeBack()));
        }
        if (!game.tricks().isEmpty()) {
            buttons.add(Controls.button(this.texts.get("button.lastTrick"), event -> onLastTrick()));
        }
    }

    /** Tells whether the human player's side won the finished game. */
    private boolean humanWon(final Game game) {
        final var declarerWon = game.result().isWon();
        return this.session.playerAt(game.declarer()) == PlayerId.HUMAN ? declarerWon : !declarerWon;
    }

    // ----------------------------------------------------------------------------------------
    // Windows in front of the table

    void showOverlay(final Node node, final Pos position) {
        this.overlay = node;
        this.overlayPosition = position;
        refresh();
    }

    void closeOverlay() {
        this.overlay = null;
        refresh();
    }

    /** Draws the cards of {@code deck} and names them accordingly from now on. */
    private void useDeck(final CardDeck deck) {
        this.texts.setFrench(deck.isFrench());
        this.screen.setDeck(deck);
        CardView.keepImagesOf(deck);
    }
}
