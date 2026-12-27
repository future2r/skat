package name.ulbricht.skat.ai;

import java.util.ArrayList;
import java.util.List;

import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.rules.CardOrder;
import name.ulbricht.skat.rules.TrickRules;

/**
 * The rules of thumb for a Null game: the declarer stays below the trick, the opponents try to
 * leave it to the declarer. Used by {@link SimplePlayer} and by the playouts of the strong player.
 */
final class NullRules {

    private NullRules() {
    }

    /**
     * Chooses the card to play.
     *
     * @param openHand the declarer's cards if the player can see them (Ouvert), or an empty list
     */
    static Advice play(final PlaySituation situation, final List<Card> openHand) {
        if (situation.isLead()) {
            return lead(situation, openHand);
        }
        return situation.isDeclarer() ? followAsDeclarer(situation) : followAsOpponent(situation, openHand);
    }

    private static Advice lead(final PlaySituation situation, final List<Card> openHand) {
        final var playable = situation.playable();
        final var forcing = PlayRules.select(playable, card -> forcesDeclarer(card, situation.trick(), openHand));
        if (!forcing.isEmpty()) {
            return Advice.play(weakest(forcing), Advice.Reason.NULL_OPPONENT_FORCE);
        }
        return Advice.play(weakest(playable),
                situation.isDeclarer() ? Advice.Reason.NULL_LEAD_LOW : Advice.Reason.NULL_OPPONENT_LOW);
    }

    private static Advice followAsDeclarer(final PlaySituation situation) {
        final var playable = situation.playable();
        final var best = situation.bestCard();
        final var below = PlayRules.select(playable, card -> !beats(card, best));
        if (below.isEmpty()) {
            return Advice.play(weakest(playable), Advice.Reason.NULL_CANNOT_STAY_BELOW);
        }
        return Advice.play(strongest(below), Advice.Reason.NULL_STAY_BELOW);
    }

    private static Advice followAsOpponent(final PlaySituation situation, final List<Card> openHand) {
        final var trick = situation.trick();
        final var lowest = weakest(situation.playable());
        final var discard = Advice.play(strongest(situation.playable()), Advice.Reason.NULL_OPPONENT_DISCARD);
        if (!CardOrder.follows(trick.get(0), lowest, GameType.NULL)) {
            return discard;
        }
        if (situation.isDeclarerAhead() && !beats(lowest, situation.bestCard())) {
            return Advice.play(lowest, Advice.Reason.NULL_OPPONENT_STAY_BELOW);
        }
        if (situation.hasDeclarerPlayed()) {
            return discard;
        }
        if (openHand.isEmpty()) {
            return Advice.play(lowest, Advice.Reason.NULL_OPPONENT_LOW);
        }
        return forcesDeclarer(lowest, trick, openHand)
                ? Advice.play(lowest, Advice.Reason.NULL_OPPONENT_FORCE)
                : discard;
    }

    /** Tells whether the declarer, whose cards lie open, has to go above the trick once {@code card} is played. */
    private static boolean forcesDeclarer(final Card card, final List<Card> trick, final List<Card> openHand) {
        final var played = new ArrayList<Card>(trick);
        played.add(card);
        final var best = played.get(TrickRules.winnerIndex(played, GameType.NULL));
        final var answers = TrickRules.playableCards(openHand, played, GameType.NULL);
        return !answers.isEmpty() && answers.stream().allMatch(answer -> beats(answer, best));
    }

    private static boolean beats(final Card card, final Card best) {
        return CardOrder.beats(card, best, GameType.NULL);
    }

    private static Card weakest(final List<Card> cards) {
        return PlayRules.weakest(cards, GameType.NULL);
    }

    private static Card strongest(final List<Card> cards) {
        return PlayRules.strongest(cards, GameType.NULL);
    }
}
