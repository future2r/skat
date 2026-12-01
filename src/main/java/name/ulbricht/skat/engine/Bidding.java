package name.ulbricht.skat.engine;

import name.ulbricht.skat.model.Seat;
import name.ulbricht.skat.rules.BidValues;

/**
 * The bidding ("Reizen") as a state machine.
 *
 * <ol>
 *   <li>Middlehand says values to forehand, who holds or passes.</li>
 *   <li>Rearhand says values to the survivor, starting above the current bid.</li>
 *   <li>If nobody said anything, forehand may play for 18 or pass; then the game is passed in.</li>
 * </ol>
 * The player to act is either asked to say the next value or to hold the current one; in both
 * cases the answer is {@link #accept()} or {@link #pass()}.
 */
public final class Bidding {

    private enum Stage { MIDDLE_TO_FORE, REAR_TO_SURVIVOR, FOREHAND_ALONE, DONE }

    private Stage stage = Stage.MIDDLE_TO_FORE;
    private Seat sayer = Seat.MIDDLEHAND;
    private Seat listener = Seat.FOREHAND;
    private boolean sayerToAct = true;
    private int bid;
    private Seat winner;

    /**
     * Returns the seat that has to answer next.
     *
     * @return the acting seat
     * @throws IllegalStateException if the bidding is over
     */
    public Seat toAct() {
        requireOpen();
        return this.sayerToAct ? this.sayer : this.listener;
    }

    /**
     * Tells whether the acting player is asked to say a new value (rather than to hold one).
     *
     * @return {@code true} if a new value is to be said
     */
    public boolean isAskingToSay() {
        return this.sayerToAct;
    }

    /**
     * Returns the value the acting player answers about: the next value when saying, the current
     * bid when holding.
     *
     * @return the value in question, or -1 if no higher value exists
     */
    public int pendingValue() {
        return this.sayerToAct ? BidValues.next(this.bid) : this.bid;
    }

    /**
     * Returns the highest value said so far.
     *
     * @return the current bid, or 0 if nothing was said yet
     */
    public int currentBid() {
        return this.bid;
    }

    /**
     * Tells whether the bidding is over.
     *
     * @return {@code true} once a declarer is found or all passed
     */
    public boolean isDone() {
        return this.stage == Stage.DONE;
    }

    /**
     * Tells whether all players passed.
     *
     * @return {@code true} if the game is passed in
     */
    public boolean isPassedIn() {
        return this.stage == Stage.DONE && this.winner == null;
    }

    /**
     * Returns the winner of the bidding.
     *
     * @return the declarer's seat, or {@code null} if the bidding is open or passed in
     */
    public Seat winner() {
        return this.winner;
    }

    /**
     * The acting player says the pending value or holds the current bid.
     *
     * @throws IllegalStateException if the bidding is over or no higher value exists
     */
    public void accept() {
        requireOpen();
        if (!this.sayerToAct) {
            this.sayerToAct = true;
            return;
        }
        final var next = BidValues.next(this.bid);
        if (next < 0) {
            throw new IllegalStateException("No higher bid exists");
        }
        this.bid = next;
        if (this.stage == Stage.FOREHAND_ALONE) {
            finish(this.sayer);
        } else {
            this.sayerToAct = false;
        }
    }

    /**
     * The acting player passes.
     *
     * @throws IllegalStateException if the bidding is over
     */
    public void pass() {
        requireOpen();
        final var survivor = this.sayerToAct ? this.listener : this.sayer;
        switch (this.stage) {
            case MIDDLE_TO_FORE:
                this.stage = Stage.REAR_TO_SURVIVOR;
                this.sayer = Seat.REARHAND;
                this.listener = survivor;
                this.sayerToAct = true;
                break;
            case REAR_TO_SURVIVOR:
                if (this.bid == 0) {
                    this.stage = Stage.FOREHAND_ALONE;
                    this.sayer = Seat.FOREHAND;
                    this.listener = null;
                    this.sayerToAct = true;
                } else {
                    finish(survivor);
                }
                break;
            case FOREHAND_ALONE:
                finish(null);
                break;
            default:
                throw new IllegalStateException("Unexpected stage " + this.stage);
        }
    }

    private void finish(final Seat declarer) {
        this.winner = declarer;
        this.stage = Stage.DONE;
    }

    private void requireOpen() {
        if (this.stage == Stage.DONE) {
            throw new IllegalStateException("The bidding is over");
        }
    }
}
