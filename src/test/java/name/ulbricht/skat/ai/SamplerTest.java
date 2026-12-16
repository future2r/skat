package name.ulbricht.skat.ai;

import static name.ulbricht.skat.TestCards.card;
import static name.ulbricht.skat.TestCards.cards;
import static name.ulbricht.skat.TestCards.nullDeal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import name.ulbricht.skat.engine.Game;
import name.ulbricht.skat.engine.PlayerView;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.Seat;

/**
 * Checks that the sampled distributions fit everything the player has seen.
 */
class SamplerTest {

    private static final int SAMPLES = 200;

    /** Forehand declares with or without the skat and leads an acorn that rearhand cannot follow. */
    private static Game afterOneTrick(final boolean hand, final Declaration declaration) {
        final var game = new Game(nullDeal());
        game.passBid();
        game.passBid();
        game.acceptBid();
        if (hand) {
            game.playHand();
        } else {
            game.takeSkat();
            game.discard(card("bO"), card("bA"));
        }
        game.declare(declaration);
        for (final var played : cards("a7 aA h8")) {
            game.play(played);
        }
        game.collectTrick();
        return game;
    }

    /** Samples for one seat and checks what holds for every distribution. */
    private static List<Sampler.World> worlds(final Game game, final Seat seat) {
        final var view = new PlayerView(game, seat);
        final var sampler = new Sampler(view);
        final var random = new Random(5);
        final var worlds = new ArrayList<Sampler.World>();
        for (var i = 0; i < SAMPLES; i++) {
            final var world = sampler.sample(random);
            assertNotNull(world);
            final var all = new ArrayList<Card>(view.playedCards());
            all.addAll(world.skat());
            for (final var other : Seat.values()) {
                assertEquals(game.hand(other).size(), world.hand(other).size());
                all.addAll(world.hand(other));
            }
            assertEquals(32, all.size());
            assertEquals(new HashSet<>(Card.all()), new HashSet<>(all));
            assertEquals(game.hand(seat), world.hand(seat));
            worlds.add(world);
        }
        return worlds;
    }

    @Test
    void aShownVoidIsRespected() {
        for (final var world : worlds(afterOneTrick(true, Declaration.hand(GameType.NULL)), Seat.MIDDLEHAND)) {
            for (final var card : world.hand(Seat.REARHAND)) {
                assertFalse(cards("a8 a9 a10 aU aO aK").contains(card));
            }
        }
    }

    @Test
    void theDeclarerKnowsThePutAwayCards() {
        for (final var world : worlds(afterOneTrick(false, Declaration.of(GameType.NULL)), Seat.FOREHAND)) {
            assertEquals(cards("bO bA"), world.skat());
        }
    }

    @Test
    void openCardsStayWithTheDeclarer() {
        final var game = afterOneTrick(true, new Declaration(GameType.NULL, true, false, false, true));
        for (final var world : worlds(game, Seat.MIDDLEHAND)) {
            assertEquals(game.hand(Seat.FOREHAND), world.hand(Seat.FOREHAND));
        }
    }
}
