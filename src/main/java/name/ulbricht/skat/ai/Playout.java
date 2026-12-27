package name.ulbricht.skat.ai;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import name.ulbricht.skat.engine.PlayerView;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.Rank;
import name.ulbricht.skat.model.Seat;
import name.ulbricht.skat.rules.CardOrder;
import name.ulbricht.skat.rules.GameResult;
import name.ulbricht.skat.rules.TrickRules;

/**
 * Plays a game to its end in one possible distribution of the cards, with quick rules of thumb
 * for every player, and rates the outcome for one player.
 */
final class Playout {

    /** Weight of the card points next to winning or losing (1). */
    private static final double POINTS_WEIGHT = 1.0 / 240;
    private static final double SCHNEIDER_BONUS = 0.25;

    private final GameType type;
    private final Declaration declaration;
    private final Seat declarer;
    private final Map<Seat, List<Card>> hands = new EnumMap<>(Seat.class);
    private final List<Card> trick;
    private final int skatPoints;
    private Seat leader;
    private Seat toPlay;
    private int declarerPoints;
    private int declarerTricks;
    private boolean over;

    Playout(final PlayerView view, final Sampler.World world) {
        this.declaration = view.declaration();
        this.type = this.declaration.type();
        this.declarer = view.declarer();
        for (final var seat : Seat.values()) {
            this.hands.put(seat, new ArrayList<>(world.hand(seat)));
        }
        this.trick = new ArrayList<>(view.currentTrick());
        this.leader = view.trickLeader();
        this.toPlay = view.seat();
        this.skatPoints = Card.totalPoints(world.skat());
        for (final var done : view.tricks()) {
            if (done.winner() == this.declarer) {
                this.declarerPoints += done.points();
                this.declarerTricks++;
            }
        }
    }

    /**
     * Plays {@code first} for the player on turn and then the rest of the game.
     *
     * @return how good the outcome is for that player; higher is better
     */
    double run(final Card first) {
        final var me = this.toPlay;
        play(first);
        while (!this.over) {
            play(choose(this.toPlay));
        }
        return me == this.declarer ? declarerValue() : -declarerValue();
    }

    private void play(final Card card) {
        this.hands.get(this.toPlay).remove(card);
        this.trick.add(card);
        if (this.trick.size() < TrickRules.TRICK_SIZE) {
            this.toPlay = this.toPlay.next();
            return;
        }
        final var winner = this.leader.after(TrickRules.winnerIndex(this.trick, this.type));
        if (winner == this.declarer) {
            this.declarerPoints += Card.totalPoints(this.trick);
            this.declarerTricks++;
        }
        this.trick.clear();
        this.leader = winner;
        this.toPlay = winner;
        this.over = this.hands.get(winner).isEmpty() || (this.type == GameType.NULL && winner == this.declarer);
    }

    private double declarerValue() {
        if (this.type == GameType.NULL) {
            return this.declarerTricks == 0 ? 1 : 0;
        }
        final var points = this.declarerPoints + this.skatPoints;
        final var won = GameResult.isGoalReached(this.declaration, points, this.declarerTricks);
        var value = (won ? 1 : 0) + points * POINTS_WEIGHT;
        if (points >= GameResult.SCHNEIDER_POINTS) {
            value += SCHNEIDER_BONUS;
        } else if (points <= GameResult.SCHNEIDER_LIMIT) {
            value -= SCHNEIDER_BONUS;
        }
        return value;
    }

    /** Quick rules of thumb; every player sees only the own cards and the table. */
    private Card choose(final Seat seat) {
        final var playable = TrickRules.playableCards(this.hands.get(seat), this.trick, this.type);
        if (playable.size() == 1) {
            return playable.get(0);
        }
        final var situation = new PlaySituation(playable, this.trick, this.type, this.leader, this.declarer);
        if (this.type == GameType.NULL) {
            return NullRules.play(situation, List.of()).card();
        }
        if (situation.isLead()) {
            return lead(situation);
        }
        // Good enough for a guess: a partner's trump or ace usually holds the trick.
        final var lead = this.trick.get(0);
        final var partnerHolds = lead.rank() == Rank.ACE || CardOrder.isTrump(lead, this.type);
        return PlayRules.follow(situation, partnerHolds).card();
    }

    /** Simpler than the leads of {@link SimplePlayer}, as nobody remembers the played cards here. */
    private Card lead(final PlaySituation situation) {
        final var playable = situation.playable();
        final var trumps = PlayRules.trumps(playable, this.type);
        if (situation.isDeclarer() && !trumps.isEmpty()) {
            return PlayRules.strongest(trumps, this.type);
        }
        for (final var card : playable) {
            if (card.rank() == Rank.ACE && !CardOrder.isTrump(card, this.type)) {
                return card;
            }
        }
        return PlayRules.cheapest(playable, this.type);
    }
}
