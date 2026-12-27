package name.ulbricht.skat.ui;

import java.util.ArrayList;
import java.util.List;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;

import name.ulbricht.skat.ai.Advice;
import name.ulbricht.skat.ai.HandEvaluator;
import name.ulbricht.skat.engine.Game;
import name.ulbricht.skat.engine.Session;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.PlayerId;
import name.ulbricht.skat.rules.GameResult;

/**
 * The panels in the middle of the table for the bidding, the skat and the end of a game.
 */
final class GamePanels {

    private static final int TOTAL_POINTS = 120;

    private final GameController controller;
    private final Texts texts;
    private final Describe describe;
    private final Session session;

    GamePanels(final GameController controller, final Texts texts, final Describe describe, final Session session) {
        this.controller = controller;
        this.texts = texts;
        this.describe = describe;
        this.session = session;
    }

    /** The question to say or hold a value, with the bidding help. */
    Node bidding(final Game game, final PlayerId lastSayer, final Advice tip) {
        final var value = game.pendingBidValue();
        final String situation;
        final String question;
        final Button yes;
        if (game.isAskingToSay()) {
            situation = game.currentBid() == 0 ? this.texts.get("bid.nobodyYet")
                    : this.texts.get("bid.current", game.currentBid());
            question = this.texts.get("bid.question.say", value);
            yes = Controls.button(this.texts.get("button.say", value), event -> this.controller.onBid(true),
                    "go", "big");
        } else {
            situation = this.texts.get("bid.says", this.texts.player(lastSayer), value);
            question = this.texts.get("bid.question.hold", value);
            yes = Controls.button(this.texts.get("button.hold"), event -> this.controller.onBid(true), "go", "big");
        }
        final var pass = Controls.button(this.texts.get("button.pass"), event -> this.controller.onBid(false),
                "no", "big");
        Controls.markTip(yes, tip != null && tip.accept());
        Controls.markTip(pass, tip != null && !tip.accept());
        final var answers = new HBox(18, yes, pass);
        answers.setAlignment(Pos.CENTER);

        final var help = biddingHelp(game.hand(this.controller.humanSeat()));
        return Controls.panel(500, Controls.label(situation, "panel-text"), Controls.label(question, "panel-title"),
                answers, Controls.helpBox(help));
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

    /** The question whether to take up the skat or play hand. */
    Node skat(final Game game, final Advice tip) {
        final var take = Controls.button(this.texts.get("button.takeSkat"), event -> this.controller.onTakeSkat(),
                "go", "big");
        final var hand = Controls.button(this.texts.get("button.playHand"), event -> this.controller.onPlayHand(),
                "big");
        Controls.markTip(take, tip != null && tip.accept());
        Controls.markTip(hand, tip != null && !tip.accept());
        final var answers = new HBox(18, take, hand);
        answers.setAlignment(Pos.CENTER);
        return Controls.panel(520, Controls.label(this.texts.get("skat.title"), "panel-title"),
                Controls.label(this.texts.get("skat.question", game.bid()), "panel-text"), answers);
    }

    /** The result of a finished game, won or lost from the human player's side. */
    Node result(final Game game, final boolean humanWon) {
        final var result = game.result();
        final var title = humanWon
                ? Controls.label(this.texts.get("result.won"), "result-won")
                : Controls.label(this.texts.get("result.lost"), "result-lost");
        final var lines = new ArrayList<Node>();
        lines.add(title);
        lines.add(Controls.label(outcome(result, this.session.playerAt(game.declarer())), "panel-text"));
        lines.add(Controls.label(this.describe.calculation(result), "panel-text"));
        if (result.declaration().type() != GameType.NULL) {
            lines.add(Controls.label(this.texts.get("result.points", result.declarerPoints(),
                    TOTAL_POINTS - result.declarerPoints()), "panel-note"));
        }
        final var next = new HBox(18, nextGameButton(),
                Controls.button(this.texts.get("button.allTricks"), event -> this.controller.onAllTricks(), "big"));
        next.setAlignment(Pos.CENTER);
        lines.add(next);
        return Controls.panel(600, lines.toArray(Node[]::new));
    }

    /** Says who won or lost which game. */
    private String outcome(final GameResult result, final PlayerId declarer) {
        final var gameName = this.describe.gameName(result.declaration());
        if (declarer == PlayerId.HUMAN) {
            return this.texts.get(result.isWon() ? "result.you.won" : "result.you.lost", gameName);
        }
        return this.texts.get(result.isWon() ? "result.other.won" : "result.other.lost", this.texts.player(declarer),
                gameName);
    }

    /** Shown when nobody wanted to play. */
    Node passedIn() {
        final var next = new HBox(nextGameButton());
        next.setAlignment(Pos.CENTER);
        return Controls.panel(520, Controls.label(this.texts.get("passedIn.title"), "panel-title"),
                Controls.label(this.texts.get("passedIn.text"), "panel-text"), next);
    }

    private Button nextGameButton() {
        return Controls.button(this.texts.get("button.nextGame"), event -> this.controller.onNextGame(), "go", "big");
    }
}
