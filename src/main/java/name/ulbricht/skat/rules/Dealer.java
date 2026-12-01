package name.ulbricht.skat.rules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Random;

import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Deal;
import name.ulbricht.skat.model.Seat;

/**
 * Shuffles and deals the cards as the official rules prescribe: three cards to each player
 * starting with forehand, two into the skat, then four to each, then three to each.
 */
public final class Dealer {

    private static final int[] PACKETS = {3, 4, 3};

    private Dealer() {
    }

    /**
     * Returns a shuffled deck.
     *
     * @param random the source of randomness
     * @return all 32 cards in random order
     */
    public static List<Card> shuffledDeck(final Random random) {
        final var deck = new ArrayList<Card>(Card.all());
        Collections.shuffle(deck, random);
        return deck;
    }

    /**
     * Deals a deck.
     *
     * @param deck all 32 cards in dealing order
     * @return the deal
     * @throws IllegalArgumentException if the deck does not have 32 cards
     */
    public static Deal deal(final List<Card> deck) {
        if (deck.size() != Card.all().size()) {
            throw new IllegalArgumentException("A deck has " + Card.all().size() + " cards");
        }
        final var hands = new EnumMap<Seat, List<Card>>(Seat.class);
        for (final var seat : Seat.values()) {
            hands.put(seat, new ArrayList<>());
        }
        final var skat = new ArrayList<Card>();
        var position = 0;
        for (var round = 0; round < PACKETS.length; round++) {
            for (final var seat : Seat.values()) {
                for (var i = 0; i < PACKETS[round]; i++) {
                    hands.get(seat).add(deck.get(position++));
                }
            }
            if (round == 0) {
                for (var i = 0; i < Deal.SKAT_SIZE; i++) {
                    skat.add(deck.get(position++));
                }
            }
        }
        return new Deal(hands, skat);
    }
}
