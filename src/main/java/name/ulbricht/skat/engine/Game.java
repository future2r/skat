package name.ulbricht.skat.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Deal;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.Seat;
import name.ulbricht.skat.rules.GameResult;
import name.ulbricht.skat.rules.GameValue;
import name.ulbricht.skat.rules.TrickRules;

/**
 * One game of Skat from the deal to the result, as a passive state machine.
 *
 * <p>The game never decides anything itself: every step is an action of the seat returned by
 * {@link #actingSeat()}. Invalid actions are rejected with an exception, so callers (UI and
 * computer players) can rely on the state always being consistent.
 */
public final class Game {

    private final Map<Seat, List<Card>> hands = new EnumMap<>(Seat.class);
    private final Map<Seat, List<Card>> wonCards = new EnumMap<>(Seat.class);
    private final List<Card> skat;
    private final Bidding bidding = new Bidding();
    private final List<Card> currentTrick = new ArrayList<>();
    private final List<CompletedTrick> tricks = new ArrayList<>();

    private Phase phase = Phase.BIDDING;
    private Seat declarer;
    private int bid;
    private boolean hand;
    private Declaration declaration;
    private List<Card> declarerCards;
    private Seat trickLeader = Seat.FOREHAND;
    private Seat toPlay = Seat.FOREHAND;
    private GameResult result;

    /**
     * Starts a game with the given deal.
     *
     * @param deal the dealt cards
     */
    public Game(final Deal deal) {
        for (final var seat : Seat.values()) {
            this.hands.put(seat, new ArrayList<>(deal.hand(seat)));
            this.wonCards.put(seat, new ArrayList<>());
        }
        this.skat = new ArrayList<>(deal.skat());
    }

    // ----------------------------------------------------------------------------------------
    // Queries

    /**
     * Returns the current phase.
     *
     * @return the phase
     */
    public Phase phase() {
        return this.phase;
    }

    /**
     * Returns the seat whose action the game is waiting for.
     *
     * @return the acting seat, or {@code null} if a trick waits to be collected or the game is over
     */
    public Seat actingSeat() {
        switch (this.phase) {
            case BIDDING:
                return this.bidding.toAct();
            case SKAT_DECISION:
            case DISCARD:
            case DECLARATION:
                return this.declarer;
            case PLAYING:
                return this.toPlay;
            default:
                return null;
        }
    }

    /**
     * Tells whether the acting bidder is asked to say a new value rather than to hold one.
     *
     * @return {@code true} if a new value is to be said
     */
    public boolean isAskingToSay() {
        return this.bidding.isAskingToSay();
    }

    /**
     * Returns the value the acting bidder answers about.
     *
     * @return the value to say or hold, or -1 if no higher value exists
     */
    public int pendingBidValue() {
        return this.bidding.pendingValue();
    }

    /**
     * Returns the highest value said so far during the bidding.
     *
     * @return the current bid, or 0 if nothing was said yet
     */
    public int currentBid() {
        return this.bidding.currentBid();
    }

    /**
     * Returns the cards a seat currently holds.
     *
     * @param seat the seat
     * @return an unmodifiable view of the hand
     */
    public List<Card> hand(final Seat seat) {
        return Collections.unmodifiableList(this.hands.get(seat));
    }

    /**
     * Returns the skat: the dealt skat before it is taken up, the discarded cards afterwards.
     *
     * @return an unmodifiable view of the skat (empty while the declarer holds twelve cards)
     */
    public List<Card> skat() {
        return Collections.unmodifiableList(this.skat);
    }

    /**
     * Returns the declarer.
     *
     * @return the declarer's seat, or {@code null} before the bidding is over
     */
    public Seat declarer() {
        return this.declarer;
    }

    /**
     * Returns the winning bid.
     *
     * @return the bid, or 0 before the bidding is over
     */
    public int bid() {
        return this.bid;
    }

    /**
     * Tells whether the declarer plays without taking up the skat.
     *
     * @return {@code true} for hand games
     */
    public boolean isHand() {
        return this.hand;
    }

    /**
     * Returns the announced game.
     *
     * @return the declaration, or {@code null} before it is announced
     */
    public Declaration declaration() {
        return this.declaration;
    }

    /**
     * Returns the cards played into the current trick.
     *
     * @return an unmodifiable view in playing order
     */
    public List<Card> currentTrick() {
        return Collections.unmodifiableList(this.currentTrick);
    }

    /**
     * Returns the seat that led the current trick.
     *
     * @return the leader
     */
    public Seat trickLeader() {
        return this.trickLeader;
    }

    /**
     * Returns all collected tricks.
     *
     * @return an unmodifiable view in playing order
     */
    public List<CompletedTrick> tricks() {
        return Collections.unmodifiableList(this.tricks);
    }

    /**
     * Returns the winner of the complete current trick.
     *
     * @return the seat that takes the trick
     * @throws IllegalStateException if the trick is not complete
     */
    public Seat currentTrickWinner() {
        require(Phase.TRICK_COMPLETE);
        return seatAt(TrickRules.winnerIndex(this.currentTrick, this.declaration.type()));
    }

    /**
     * Returns the cards the seat on turn may play.
     *
     * @return the playable cards
     * @throws IllegalStateException if no card is to be played
     */
    public List<Card> playableCards() {
        require(Phase.PLAYING);
        return TrickRules.playableCards(this.hands.get(this.toPlay), this.currentTrick, this.declaration.type());
    }

    /**
     * Returns the card points a seat has won in tricks so far, without the skat.
     *
     * @param seat the seat
     * @return the points
     */
    public int trickPoints(final Seat seat) {
        return Card.totalPoints(this.wonCards.get(seat));
    }

    /**
     * Returns the result of the finished game.
     *
     * @return the result, or {@code null} while the game is running
     */
    public GameResult result() {
        return this.result;
    }

    // ----------------------------------------------------------------------------------------
    // Bidding

    /**
     * The acting player says the pending value or holds the current bid.
     */
    public void acceptBid() {
        require(Phase.BIDDING);
        this.bidding.accept();
        afterBidding();
    }

    /**
     * The acting player passes.
     */
    public void passBid() {
        require(Phase.BIDDING);
        this.bidding.pass();
        afterBidding();
    }

    private void afterBidding() {
        if (!this.bidding.isDone()) {
            return;
        }
        if (this.bidding.isPassedIn()) {
            this.phase = Phase.PASSED_IN;
            return;
        }
        this.declarer = this.bidding.winner();
        this.bid = this.bidding.currentBid();
        this.phase = Phase.SKAT_DECISION;
    }

    // ----------------------------------------------------------------------------------------
    // Skat and declaration

    /**
     * The declarer plays without taking up the skat.
     */
    public void playHand() {
        require(Phase.SKAT_DECISION);
        this.hand = true;
        this.declarerCards = new ArrayList<>(this.hands.get(this.declarer));
        this.declarerCards.addAll(this.skat);
        this.phase = Phase.DECLARATION;
    }

    /**
     * The declarer takes up the skat and then holds twelve cards.
     */
    public void takeSkat() {
        require(Phase.SKAT_DECISION);
        this.hands.get(this.declarer).addAll(this.skat);
        this.skat.clear();
        this.phase = Phase.DISCARD;
    }

    /**
     * The declarer puts two cards away ("drücken").
     *
     * @param first the first card to put away
     * @param second the second card to put away
     * @throws IllegalArgumentException if the cards are equal or not in the declarer's hand
     */
    public void discard(final Card first, final Card second) {
        require(Phase.DISCARD);
        final var declarerHand = this.hands.get(this.declarer);
        if (first == second || !declarerHand.contains(first) || !declarerHand.contains(second)) {
            throw new IllegalArgumentException("Two different cards of the declarer are required");
        }
        this.declarerCards = new ArrayList<>(declarerHand);
        declarerHand.remove(first);
        declarerHand.remove(second);
        this.skat.add(first);
        this.skat.add(second);
        this.phase = Phase.DECLARATION;
    }

    /**
     * Tells whether a declaration is allowed now: hand games must be declared as hand games and
     * vice versa, and a Null game must reach the bid because its value is fixed.
     *
     * @param candidate the declaration to check
     * @return {@code true} if {@link #declare(Declaration)} would accept it
     */
    public boolean canDeclare(final Declaration candidate) {
        if (this.phase != Phase.DECLARATION || candidate.isHand() != this.hand) {
            return false;
        }
        return candidate.type() != GameType.NULL || GameValue.nullValue(candidate) >= this.bid;
    }

    /**
     * The declarer announces the game; forehand leads the first trick.
     *
     * @param chosen the announced game
     * @throws IllegalArgumentException if the declaration is not allowed
     */
    public void declare(final Declaration chosen) {
        require(Phase.DECLARATION);
        if (!canDeclare(chosen)) {
            throw new IllegalArgumentException("Declaration not allowed: " + chosen);
        }
        this.declaration = chosen;
        this.phase = Phase.PLAYING;
    }

    // ----------------------------------------------------------------------------------------
    // Playing

    /**
     * The seat on turn plays a card.
     *
     * @param card the card to play
     * @throws IllegalArgumentException if the card may not be played
     */
    public void play(final Card card) {
        require(Phase.PLAYING);
        if (!playableCards().contains(card)) {
            throw new IllegalArgumentException("Card may not be played: " + card);
        }
        this.hands.get(this.toPlay).remove(card);
        this.currentTrick.add(card);
        if (this.currentTrick.size() == TrickRules.TRICK_SIZE) {
            this.phase = Phase.TRICK_COMPLETE;
        } else {
            this.toPlay = this.toPlay.next();
        }
    }

    /**
     * Collects the complete trick; its winner leads the next one. Ends the game after the last
     * trick, or as soon as the declarer takes a trick in a Null game.
     */
    public void collectTrick() {
        require(Phase.TRICK_COMPLETE);
        final var winner = currentTrickWinner();
        this.tricks.add(new CompletedTrick(this.currentTrick, this.trickLeader, winner));
        this.wonCards.get(winner).addAll(this.currentTrick);
        this.currentTrick.clear();
        final var nullLost = this.declaration.type() == GameType.NULL && winner == this.declarer;
        if (nullLost || this.hands.get(winner).isEmpty()) {
            finish();
            return;
        }
        this.trickLeader = winner;
        this.toPlay = winner;
        this.phase = Phase.PLAYING;
    }

    /**
     * Tells whether a seat may take back its card: only as long as it is the last card in the
     * uncollected current trick, i.e. nobody has played after it.
     *
     * @param seat the seat
     * @return {@code true} if the seat played the most recent card of the current trick
     */
    public boolean canTakeBack(final Seat seat) {
        final var trickOpen = this.phase == Phase.PLAYING || this.phase == Phase.TRICK_COMPLETE;
        return trickOpen && !this.currentTrick.isEmpty() && seatAt(this.currentTrick.size() - 1) == seat;
    }

    /**
     * Takes back the seat's card from the current trick. The card returns to the hand and the
     * seat is on turn again.
     *
     * @param seat the seat taking back its card
     * @throws IllegalStateException if the seat did not play the last card of the current trick
     */
    public void takeBack(final Seat seat) {
        if (!canTakeBack(seat)) {
            throw new IllegalStateException("Nothing to take back for " + seat);
        }
        this.hands.get(seat).add(this.currentTrick.remove(this.currentTrick.size() - 1));
        this.toPlay = seat;
        this.phase = Phase.PLAYING;
    }

    private Seat seatAt(final int index) {
        return this.trickLeader.after(index);
    }

    private void finish() {
        final var declarerPoints = trickPoints(this.declarer) + Card.totalPoints(this.skat);
        var declarerTricks = 0;
        for (final var trick : this.tricks) {
            if (trick.winner() == this.declarer) {
                declarerTricks++;
            }
        }
        this.result = GameResult.evaluate(this.declaration, this.bid, this.declarerCards, declarerPoints,
                declarerTricks);
        this.phase = Phase.FINISHED;
    }

    private void require(final Phase expected) {
        if (this.phase != expected) {
            throw new IllegalStateException("Expected phase " + expected + " but was " + this.phase);
        }
    }
}
