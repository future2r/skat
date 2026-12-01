package name.ulbricht.skat.ai;

import java.util.List;
import java.util.Random;

import name.ulbricht.skat.engine.PlayerView;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Declaration;

/**
 * The relaxed computer player ("Gemütlich"): follows the same rules of thumb as
 * {@link SimplePlayer}, but never plays hand, sometimes stops bidding early and now and then
 * lays a careless card.
 */
final class CasualPlayer implements ComputerPlayer {

    /** How often a careless card is played when there is a choice. */
    private static final double CARELESS = 0.3;
    /** How often the bidding stops before the cards' limit. */
    private static final double SHY = 0.25;

    private final SimplePlayer rules = new SimplePlayer();
    private final Random random;

    CasualPlayer(final long seed) {
        this.random = new Random(seed);
    }

    /** Bids only up to the value with the skat, as this player never plays hand. */
    @Override
    public boolean acceptBid(final PlayerView view) {
        final var value = view.pendingBidValue();
        return value > 0 && value <= HandEvaluator.maxBid(view.hand()) && this.random.nextDouble() >= SHY;
    }

    @Override
    public boolean playHand(final PlayerView view) {
        return false;
    }

    @Override
    public List<Card> discard(final PlayerView view) {
        return this.rules.discard(view);
    }

    @Override
    public Declaration declare(final PlayerView view) {
        return this.rules.declare(view);
    }

    @Override
    public Card play(final PlayerView view) {
        final var playable = view.playableCards();
        if (playable.size() > 1 && this.random.nextDouble() < CARELESS) {
            return playable.get(this.random.nextInt(playable.size()));
        }
        return this.rules.play(view);
    }
}
