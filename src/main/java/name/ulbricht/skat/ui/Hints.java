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

    /** Returns the tip as a sentence, e.g. "Tipp: Leg das Rot-Ass. Ein Ass bringt oft gleich 11 Augen." */
    String tip(final Game game, final Advice tip) {
        final String action;
        switch (game.phase()) {
            case BIDDING:
                if (!tip.accept()) {
                    action = this.texts.get("tip.bid.pass");
                } else {
                    action = this.texts.get(game.isAskingToSay() ? "tip.bid.say" : "tip.bid.hold",
                            game.pendingBidValue());
                }
                break;
            case SKAT_DECISION:
                action = this.texts.get(tip.accept() ? "tip.skat.take" : "tip.skat.hand");
                break;
            case DISCARD:
                action = this.texts.get("tip.discard", this.texts.cardWithArticle(tip.cards().get(0)),
                        this.texts.cardWithArticle(tip.cards().get(1)));
                break;
            case DECLARATION:
                action = this.texts.get("tip.declare", this.describe.gameName(tip.declaration()));
                break;
            default:
                action = this.texts.get("tip.play", this.texts.cardWithArticle(tip.card()));
                break;
        }
        var partner = "";
        if (game.declarer() != null && this.session.playerAt(game.declarer()) != PlayerId.HUMAN) {
            partner = this.texts.player(partnerOfHuman(this.session.playerAt(game.declarer())));
        }
        return action + " " + this.describe.tipReason(tip, partner);
    }

    /** The hint while cards are played; before the first card it also names the game. */
    String playing(final Game game, final boolean humanActs, final String actingName) {
        var prefix = "";
        if (game.tricks().isEmpty() && game.currentTrick().isEmpty()) {
            final var declarer = this.session.playerAt(game.declarer());
            final var gameName = this.describe.gameName(game.declaration());
            prefix = declarer == PlayerId.HUMAN ? this.texts.get("hint.youPlay", gameName) + " "
                    : this.texts.get("hint.declarerPlays", this.texts.player(declarer), gameName,
                            this.texts.player(partnerOfHuman(declarer))) + " ";
        }
        if (!humanActs) {
            return prefix + this.texts.get("hint.turn", actingName);
        }
        final var hand = game.hand(this.session.seatOf(PlayerId.HUMAN));
        return prefix + this.texts.get("hint.yourTurn") + " "
                + this.describe.playHint(hand, game.currentTrick(), game.declaration().type());
    }

    /** Says who gets the complete trick and what it is worth. */
    String trickWon(final Game game) {
        final var winner = this.session.playerAt(game.currentTrickWinner());
        final var sum = this.describe.trickSum(game.currentTrick());
        if (winner == PlayerId.HUMAN) {
            return this.texts.get("hint.trick.you", sum);
        }
        return this.texts.get("hint.trick.other", this.texts.player(winner), sum);
    }

    /** Asks for two cards to put away, or names the chosen ones. */
    String discard(final List<Card> selection) {
        if (selection.size() < 2) {
            return this.texts.get("hint.discard.choose");
        }
        final var first = this.texts.card(selection.get(0));
        final var second = this.texts.card(selection.get(1));
        return this.texts.get("hint.discard.selected", first, second, Card.totalPoints(selection));
    }

    /** Says who deals the next game. */
    String nextGame() {
        final var nextDealer = this.session.dealer().next();
        return nextDealer == PlayerId.HUMAN ? this.texts.get("hint.nextGame.you")
                : this.texts.get("hint.nextGame.other", this.texts.player(nextDealer));
    }

    /** Returns who plays with the human player against a computer player. */
    static PlayerId partnerOfHuman(final PlayerId declarer) {
        return declarer == PlayerId.LEFT ? PlayerId.RIGHT : PlayerId.LEFT;
    }
}
