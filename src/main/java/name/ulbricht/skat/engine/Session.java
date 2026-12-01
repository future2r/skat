package name.ulbricht.skat.engine;

import java.util.Random;

import name.ulbricht.skat.model.PlayerId;
import name.ulbricht.skat.model.Seat;
import name.ulbricht.skat.rules.Dealer;

/**
 * A sitting at the table: a sequence of games with rotating dealer.
 */
public final class Session {

    private final Random random;
    private PlayerId dealer;
    private Game game;
    private boolean abandoned;

    /**
     * Creates a session.
     *
     * @param seed the seed for shuffling
     * @param firstDealer the player who deals the first game
     */
    public Session(final long seed, final PlayerId firstDealer) {
        this.random = new Random(seed);
        this.dealer = firstDealer;
    }

    /**
     * Deals a new game. From the second game on, the deal passes to the left.
     *
     * @return the new game
     * @throws IllegalStateException if the current game is still running
     */
    public Game startGame() {
        if (this.game != null) {
            if (!isOver(this.game) && !this.abandoned) {
                throw new IllegalStateException("The current game is not finished");
            }
            this.dealer = this.dealer.next();
        }
        this.game = new Game(Dealer.deal(Dealer.shuffledDeck(this.random)));
        this.abandoned = false;
        return this.game;
    }

    /**
     * Gives up the running game, so that {@link #startGame()} may deal anew.
     */
    public void abandonGame() {
        this.abandoned = true;
    }

    /**
     * Tells whether the current game is still being played (not finished, passed in or abandoned).
     *
     * @return {@code true} while the game runs
     */
    public boolean isGameRunning() {
        return this.game != null && !isOver(this.game) && !this.abandoned;
    }

    /**
     * Returns the current game.
     *
     * @return the game, or {@code null} before the first deal
     */
    public Game game() {
        return this.game;
    }

    /**
     * Returns the dealer of the current game.
     *
     * @return the dealer
     */
    public PlayerId dealer() {
        return this.dealer;
    }

    /**
     * Returns the player sitting on a seat in the current game.
     *
     * @param seat the seat
     * @return the player
     */
    public PlayerId playerAt(final Seat seat) {
        return this.dealer.onSeatWhenDealing(seat);
    }

    /**
     * Returns the seat of a player in the current game.
     *
     * @param player the player
     * @return the seat
     */
    public Seat seatOf(final PlayerId player) {
        for (final var seat : Seat.values()) {
            if (playerAt(seat) == player) {
                return seat;
            }
        }
        throw new IllegalStateException("Player without seat: " + player);
    }

    private static boolean isOver(final Game candidate) {
        return candidate.phase() == Phase.FINISHED || candidate.phase() == Phase.PASSED_IN;
    }
}
