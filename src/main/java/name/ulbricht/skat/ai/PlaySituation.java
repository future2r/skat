package name.ulbricht.skat.ai;

import java.util.List;

import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.Seat;
import name.ulbricht.skat.rules.TrickRules;

/**
 * The table as a player on turn sees it: the cards the player may play, the trick so far, and who
 * sits where. The rules of thumb decide with it, for a real game as well as for a playout.
 */
final class PlaySituation {

    private final List<Card> playable;
    private final List<Card> trick;
    private final GameType type;
    private final Seat leader;
    private final Seat declarer;

    /**
     * Creates a situation. The player on turn follows from the leader and the number of cards in the trick.
     *
     * @param playable the cards the player on turn may play
     * @param trick the cards already in the trick, in playing order; empty if the player leads
     * @param type the game type
     * @param leader the seat that leads the trick
     * @param declarer the declarer's seat
     */
    PlaySituation(final List<Card> playable, final List<Card> trick, final GameType type, final Seat leader,
            final Seat declarer) {
        this.playable = playable;
        this.trick = trick;
        this.type = type;
        this.leader = leader;
        this.declarer = declarer;
    }

    List<Card> playable() {
        return this.playable;
    }

    List<Card> trick() {
        return this.trick;
    }

    GameType type() {
        return this.type;
    }

    /** Tells whether the player on turn leads the trick. */
    boolean isLead() {
        return this.trick.isEmpty();
    }

    /** Tells whether the player on turn completes the trick. */
    boolean isLastToPlay() {
        return this.trick.size() == TrickRules.TRICK_SIZE - 1;
    }

    /** Tells whether the player on turn is the declarer. */
    boolean isDeclarer() {
        return playerOf(this.trick.size()) == this.declarer;
    }

    /** Tells whether the declarer's card already lies in the trick. */
    boolean hasDeclarerPlayed() {
        for (var i = 0; i < this.trick.size(); i++) {
            if (playerOf(i) == this.declarer) {
                return true;
            }
        }
        return false;
    }

    /** The card that wins the trick so far. */
    Card bestCard() {
        return this.trick.get(winnerIndex());
    }

    /** Tells whether the declarer wins the trick so far. */
    boolean isDeclarerAhead() {
        return playerOf(winnerIndex()) == this.declarer;
    }

    private int winnerIndex() {
        return TrickRules.winnerIndex(this.trick, this.type);
    }

    private Seat playerOf(final int position) {
        return this.leader.after(position);
    }
}
