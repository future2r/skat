package name.ulbricht.skat.ai;

import static name.ulbricht.skat.TestCards.card;
import static name.ulbricht.skat.TestCards.leavesDeal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;

import org.junit.jupiter.api.Test;

import name.ulbricht.skat.engine.Game;
import name.ulbricht.skat.engine.PlayerView;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.Seat;

/**
 * Checks what makes the relaxed computer player weaker than the normal one.
 */
class CasualPlayerTest {

    private static final int TRIES = 200;

    private final CasualPlayer player = new CasualPlayer(1);

    private static Game forehandAskedToSay18() {
        final var game = new Game(leavesDeal());
        game.passBid();
        game.passBid();
        return game;
    }

    @Test
    void sometimesPassesAGoodHand() {
        final var view = new PlayerView(forehandAskedToSay18(), Seat.FOREHAND);
        var accepted = 0;
        for (var i = 0; i < TRIES; i++) {
            accepted += this.player.acceptBid(view) ? 1 : 0;
        }
        assertTrue(accepted > TRIES / 2 && accepted < TRIES, "Accepted " + accepted);
    }

    @Test
    void neverPlaysHand() {
        final var game = forehandAskedToSay18();
        game.acceptBid();
        final var view = new PlayerView(game, Seat.FOREHAND);
        assertTrue(new SimplePlayer().playHand(view));
        assertFalse(this.player.playHand(view));
    }

    @Test
    void sometimesPlaysACarelessButLegalCard() {
        final var game = forehandAskedToSay18();
        game.acceptBid();
        game.takeSkat();
        game.discard(card("bK"), card("b7"));
        game.declare(Declaration.of(GameType.LEAVES));
        final var view = new PlayerView(game, Seat.FOREHAND);
        final var rule = new SimplePlayer().play(view);
        final var played = new HashSet<Card>();
        var asTheRuleSays = 0;
        for (var i = 0; i < TRIES; i++) {
            final var card = this.player.play(view);
            played.add(card);
            asTheRuleSays += card == rule ? 1 : 0;
        }
        assertTrue(view.playableCards().containsAll(played));
        assertTrue(played.size() > 1);
        assertTrue(asTheRuleSays > TRIES / 2, "Followed the rule " + asTheRuleSays);
        assertEquals(card("l8"), rule);
    }
}
