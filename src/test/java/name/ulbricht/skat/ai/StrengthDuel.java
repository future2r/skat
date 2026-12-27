package name.ulbricht.skat.ai;

import name.ulbricht.skat.engine.Game;
import name.ulbricht.skat.engine.Phase;
import name.ulbricht.skat.engine.Session;
import name.ulbricht.skat.model.PlayerId;

/**
 * Compares two strengths on the same deals: bidding and announcing are always "Normal"; then the
 * declarer plays with one strength and the opponents with the other. Prints how often the
 * declarer wins. Run manually with the test class path; not part of the unit tests.
 */
public final class StrengthDuel {

    private StrengthDuel() {
    }

    public static void main(final String[] args) {
        final var games = args.length > 0 ? Integer.parseInt(args[0]) : 200;
        final Strength[][] pairings = {
            {Strength.NORMAL, Strength.NORMAL},
            {Strength.STRONG, Strength.NORMAL},
            {Strength.NORMAL, Strength.STRONG},
            {Strength.CASUAL, Strength.NORMAL},
            {Strength.NORMAL, Strength.CASUAL},
        };
        for (final var pairing : pairings) {
            duel(pairing[0], pairing[1], games);
        }
    }

    /** Plays the same deals for every pairing and prints how often the declarer won. */
    private static void duel(final Strength declarer, final Strength opponents, final int games) {
        final var start = System.nanoTime();
        final var session = new Session(42, PlayerId.HUMAN);
        final var declarerPlayer = declarer.create(1);
        final var opponentPlayer = opponents.create(2);
        var played = 0;
        var won = 0;
        for (var i = 0; i < games; i++) {
            final var game = session.startGame();
            play(game, declarerPlayer, opponentPlayer);
            if (game.phase() == Phase.FINISHED) {
                played++;
                won += game.result().isWon() ? 1 : 0;
            }
        }
        final var millis = (System.nanoTime() - start) / 1_000_000;
        System.out.printf("Declarer %-6s vs opponents %-6s: declarer won %d of %d (%.1f %%), %d ms%n",
                declarer, opponents, won, played, 100.0 * won / played, millis);
    }

    /** Plays one game; up to the announcement everybody acts with normal strength, so all pairings play the same. */
    private static void play(final Game game, final ComputerPlayer declarerPlayer,
            final ComputerPlayer opponentPlayer) {
        final ComputerPlayer bidder = new SimplePlayer();
        while (game.phase() != Phase.FINISHED && game.phase() != Phase.PASSED_IN) {
            if (game.phase() == Phase.TRICK_COMPLETE) {
                game.collectTrick();
            } else if (game.phase() != Phase.PLAYING) {
                ComputerMove.perform(game, bidder);
            } else if (game.actingSeat() == game.declarer()) {
                ComputerMove.perform(game, declarerPlayer);
            } else {
                ComputerMove.perform(game, opponentPlayer);
            }
        }
    }
}
