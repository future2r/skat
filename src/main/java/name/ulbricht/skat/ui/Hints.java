package name.ulbricht.skat.ui;

import java.util.List;

import name.ulbricht.skat.ai.Advice;
import name.ulbricht.skat.engine.Game;
import name.ulbricht.skat.engine.Session;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.PlayerId;

/**
 * Writes the sentences of the hint bar that depend on the cards and the players.
 */
final class Hints {

    private final Texts texts;
    private final Describe describe;
    private final Session session;

    Hints(final Texts texts, final Describe describe, final Session session) {
        this.texts = texts;
        this.describe = describe;
        this.session = session;
    }

    /**
     * Says what the human player can do now, what a computer player is about to do, or how the game went on.
     *
     * @param selection the cards the human player has chosen to put away so far
     */
    String situation(final Game game, final List<Card> selection) {
        switch (game.phase()) {
            case PLAYING:
                return playing(game);
            case TRICK_COMPLETE:
                return trickWon(game);
            case FINISHED:
            case PASSED_IN:
                return nextGame();
            default:
                final var acting = this.session.playerAt(game.actingSeat());
                return acting == PlayerId.HUMAN ? ownDecision(game, selection)
                        : computerDecision(game, this.texts.player(acting));
        }
    }

    /** What the human player has to decide before the first card is played. */
    private String ownDecision(final Game game, final List<Card> selection) {
        switch (game.phase()) {
            case BIDDING:
                return this.texts.get(game.isAskingToSay() ? "hint.bid.say" : "hint.bid.hold", game.pendingBidValue());
            case SKAT_DECISION:
                return this.texts.get("hint.skat");
            case DISCARD:
                return discard(selection);
            default:
                return this.texts.get("hint.declare", game.bid());
        }
    }

    /** What a computer player decides before the first card is played. */
    private String computerDecision(final Game game, final String name) {
        switch (game.phase()) {
            case BIDDING:
                return this.texts.get("hint.thinking", name);
            case SKAT_DECISION:
                return this.texts.get("hint.computerWonBidding", name, game.bid());
            case DISCARD:
                return this.texts.get("hint.computerDiscards", name);
            default:
                return this.texts.get("hint.computerDeclares", name);
        }
    }

    /** Returns the tip as a sentence, e.g. "Tipp: Leg das Rot-Ass. Ein Ass bringt oft gleich 11 Augen." */
    String tip(final Game game, final Advice tip) {
        var partner = "";
        if (game.declarer() != null && this.session.playerAt(game.declarer()) != PlayerId.HUMAN) {
            partner = this.texts.player(partnerOfHuman(this.session.playerAt(game.declarer())));
        }
        return suggestedMove(game, tip) + " " + this.describe.tipReason(tip, partner);
    }

    private String suggestedMove(final Game game, final Advice tip) {
        switch (game.phase()) {
            case BIDDING:
                if (!tip.accept()) {
                    return this.texts.get("tip.bid.pass");
                }
                return this.texts.get(game.isAskingToSay() ? "tip.bid.say" : "tip.bid.hold", game.pendingBidValue());
            case SKAT_DECISION:
                return this.texts.get(tip.accept() ? "tip.skat.take" : "tip.skat.hand");
            case DISCARD:
                return this.texts.get("tip.discard", this.texts.cardWithArticle(tip.cards().get(0)),
                        this.texts.cardWithArticle(tip.cards().get(1)));
            case DECLARATION:
                return this.texts.get("tip.declare", this.describe.gameName(tip.declaration()));
            default:
                return this.texts.get("tip.play", this.texts.cardWithArticle(tip.card()));
        }
    }

    /** The hint while cards are played; before the first card it also names the game. */
    private String playing(final Game game) {
        final var announcement = game.tricks().isEmpty() && game.currentTrick().isEmpty()
                ? declaredGame(game) + " " : "";
        final var acting = this.session.playerAt(game.actingSeat());
        if (acting != PlayerId.HUMAN) {
            return announcement + this.texts.get("hint.turn", this.texts.player(acting));
        }
        final var playHint = this.describe.playHint(game.hand(game.actingSeat()), game.currentTrick(),
                game.declaration().type());
        return announcement + this.texts.get("hint.yourTurn") + " " + playHint;
    }

    /** Says who plays which game, and with whom the human player plays against it. */
    private String declaredGame(final Game game) {
        final var declarer = this.session.playerAt(game.declarer());
        final var gameName = this.describe.gameName(game.declaration());
        if (declarer == PlayerId.HUMAN) {
            return this.texts.get("hint.youPlay", gameName);
        }
        return this.texts.get("hint.declarerPlays", this.texts.player(declarer), gameName,
                this.texts.player(partnerOfHuman(declarer)));
    }

    /** Says who gets the complete trick and what it is worth. */
    private String trickWon(final Game game) {
        final var winner = this.session.playerAt(game.currentTrickWinner());
        final var sum = this.describe.trickSum(game.currentTrick());
        if (winner == PlayerId.HUMAN) {
            return this.texts.get("hint.trick.you", sum);
        }
        return this.texts.get("hint.trick.other", this.texts.player(winner), sum);
    }

    /** Asks for two cards to put away, or names the chosen ones. */
    private String discard(final List<Card> selection) {
        if (selection.size() < 2) {
            return this.texts.get("hint.discard.choose");
        }
        final var first = this.texts.card(selection.get(0));
        final var second = this.texts.card(selection.get(1));
        return this.texts.get("hint.discard.selected", first, second, Card.totalPoints(selection));
    }

    /** Says who deals the next game. */
    private String nextGame() {
        final var nextDealer = this.session.dealer().next();
        return nextDealer == PlayerId.HUMAN ? this.texts.get("hint.nextGame.you")
                : this.texts.get("hint.nextGame.other", this.texts.player(nextDealer));
    }

    /** Returns who plays with the human player against a computer player. */
    static PlayerId partnerOfHuman(final PlayerId declarer) {
        return declarer == PlayerId.LEFT ? PlayerId.RIGHT : PlayerId.LEFT;
    }
}
