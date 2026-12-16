package name.ulbricht.skat.ui;

import java.util.ArrayList;
import java.util.List;

import name.ulbricht.skat.ai.Advice;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.rules.CardOrder;
import name.ulbricht.skat.rules.GameResult;
import name.ulbricht.skat.rules.GameValue;

/**
 * Builds the German sentences shown to the player: game names, the calculation of a game
 * value, trick sums, group labels and the hints while playing.
 */
final class Describe {

    private final Texts texts;

    Describe(final Texts texts) {
        this.texts = texts;
    }

    /**
     * Returns the name of a declared game as players say it, e.g. "Grün-Spiel Hand",
     * "Grand Hand Schneider angesagt", "Null ouvert Hand" or "Grand ouvert" (ouvert suit games and
     * Grand are always hand games with Schwarz announced, so that is not repeated).
     */
    String gameName(final Declaration declaration) {
        final var name = new StringBuilder(this.texts.game(declaration.type()));
        if (declaration.isOuvert()) {
            name.append(' ').append(this.texts.get("game.ouvert"));
            if (declaration.type() == GameType.NULL && declaration.isHand()) {
                name.append(' ').append(this.texts.get("game.hand"));
            }
            return name.toString();
        }
        if (declaration.isHand()) {
            name.append(' ').append(this.texts.get("game.hand"));
        }
        if (declaration.isSchwarzAnnounced()) {
            name.append(' ').append(this.texts.get("game.schwarzAnnounced"));
        } else if (declaration.isSchneiderAnnounced()) {
            name.append(' ').append(this.texts.get("game.schneiderAnnounced"));
        }
        return name.toString();
    }

    /**
     * Returns the calculation of a game value, e.g. "mit 1, Spiel 2 × Grün 11 = 22" or
     * "Null Hand = 35".
     */
    String calculation(final GameResult result) {
        final var declaration = result.declaration();
        final var type = declaration.type();
        if (type == GameType.NULL) {
            return this.texts.get("calc.null", gameName(declaration), result.value());
        }
        final var multiplier = GameValue.multiplier(declaration, result.matadors(), result.isSchneider(),
                result.isSchwarz());
        final var levels = levels(declaration, result);
        final var reached = multiplier * type.baseValue();
        final var base = type.isSuitGame() ? this.texts.suit(type.trumpSuit()) : this.texts.game(type);
        final var line = this.texts.get("calc.suit", levels, base, type.baseValue(), reached);
        if (result.isOverbid()) {
            return this.texts.get("calc.overbid", line, result.value());
        }
        return line;
    }

    /** Returns e.g. "mit 1, Spiel 2, Hand 3". */
    private String levels(final Declaration declaration, final GameResult result) {
        final var schneider = result.isSchneider();
        final var schwarz = result.isSchwarz();
        final var parts = new ArrayList<String>();
        parts.add(result.isWithMatadors()
                ? this.texts.get("calc.matadors.with", result.matadors())
                : this.texts.get("calc.matadors.without", result.matadors()));
        var level = result.matadors() + 1;
        parts.add(this.texts.get("calc.level.game", level));
        if (declaration.isHand()) {
            parts.add(this.texts.get("calc.level.hand", ++level));
        }
        if (schneider || schwarz || declaration.isSchneiderAnnounced()) {
            parts.add(this.texts.get("calc.level.schneider", ++level));
        }
        if (declaration.isSchneiderAnnounced()) {
            parts.add(this.texts.get("calc.level.announced", ++level));
        }
        if (schwarz || declaration.isSchwarzAnnounced()) {
            parts.add(this.texts.get("calc.level.schwarz", ++level));
        }
        if (declaration.isSchwarzAnnounced()) {
            parts.add(this.texts.get("calc.level.announced", ++level));
        }
        if (declaration.isOuvert()) {
            parts.add(this.texts.get("calc.level.ouvert", ++level));
        }
        return String.join(", ", parts);
    }

    /** Returns the sum of a trick, e.g. "König 4 + Acht 0 + Ass 11 = 15 Augen". */
    String trickSum(final List<Card> cards) {
        final var parts = new ArrayList<String>();
        for (final var card : cards) {
            parts.add(this.texts.rank(card.rank()) + " " + card.points());
        }
        return this.texts.get("trick.sum", String.join(" + ", parts), Card.totalPoints(cards));
    }

    /**
     * Returns the reason behind a tip, e.g. "Ein Ass bringt oft gleich 11 Augen."; {@code partner}
     * is the name of the human player's partner, used when the reason mentions him.
     */
    String tipReason(final Advice advice, final String partner) {
        final var suit = advice.suit() == null ? "" : this.texts.suit(advice.suit());
        return this.texts.get("tip.reason." + advice.reason().name(), advice.number(), suit, partner);
    }

    /** Returns the label above a group of cards in the hand. */
    String groupLabel(final HandGrouping.CardGroup group, final GameType type) {
        switch (group.kind()) {
            case TRUMP:
                return type.isSuitGame()
                        ? this.texts.get("group.trump.suit", this.texts.suit(type.trumpSuit()))
                        : this.texts.get("group.trump.grand");
            case UNTER:
                return this.texts.get("group.unter");
            default:
                return this.texts.suit(group.suit());
        }
    }

    /** Returns the hint for the human player who has to play a card. */
    String playHint(final List<Card> hand, final List<Card> trick, final GameType type) {
        if (trick.isEmpty()) {
            return this.texts.get("hint.play.lead");
        }
        final var lead = trick.get(0);
        final var trumpLed = CardOrder.isTrump(lead, type);
        var canFollow = false;
        Card unterOfLedSuit = null;
        for (final var card : hand) {
            if (CardOrder.follows(lead, card, type)) {
                canFollow = true;
            }
            if (!trumpLed && type.hasTrump() && card.isUnter() && card.suit() == lead.suit()) {
                unterOfLedSuit = card;
            }
        }
        final var suitName = trumpLed ? this.texts.get("hint.trump") : this.texts.suit(lead.suit());
        if (canFollow) {
            var hint = this.texts.get("hint.play.follow", suitName);
            if (unterOfLedSuit != null) {
                hint += " " + this.texts.get("hint.play.unterIsTrump", this.texts.card(unterOfLedSuit), suitName);
            }
            return hint;
        }
        if (trumpLed) {
            return this.texts.get("hint.play.noTrump");
        }
        if (hand.stream().noneMatch(card -> CardOrder.isTrump(card, type))) {
            return this.texts.get("hint.play.free", suitName);
        }
        return this.texts.get("hint.play.trumpOrDiscard", suitName);
    }
}
