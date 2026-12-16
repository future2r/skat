package name.ulbricht.skat;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.Deal;
import name.ulbricht.skat.model.Rank;
import name.ulbricht.skat.model.Seat;
import name.ulbricht.skat.model.Suit;

/**
 * Short card notation for tests: suit letter (a = acorns, l = leaves, h = hearts, b = bells)
 * followed by the rank as printed on the cards (A, 10, K, O, U, 9, 8, 7), e.g. {@code "aU"} for
 * the Unter of acorns or {@code "h10"} for the ten of hearts.
 */
public final class TestCards {

    private TestCards() {
    }

    public static Card card(final String code) {
        return Card.of(suit(code.charAt(0)), rank(code.substring(1)));
    }

    public static List<Card> cards(final String codes) {
        final var result = new ArrayList<Card>();
        for (final var code : codes.trim().split("\\s+")) {
            result.add(card(code));
        }
        return result;
    }

    private static Suit suit(final char letter) {
        switch (letter) {
            case 'a':
                return Suit.ACORNS;
            case 'l':
                return Suit.LEAVES;
            case 'h':
                return Suit.HEARTS;
            case 'b':
                return Suit.BELLS;
            default:
                throw new IllegalArgumentException("Unknown suit " + letter);
        }
    }

    private static Rank rank(final String code) {
        switch (code) {
            case "A":
                return Rank.ACE;
            case "10":
                return Rank.TEN;
            case "K":
                return Rank.KING;
            case "O":
                return Rank.OBER;
            case "U":
                return Rank.UNTER;
            case "9":
                return Rank.NINE;
            case "8":
                return Rank.EIGHT;
            case "7":
                return Rank.SEVEN;
            default:
                throw new IllegalArgumentException("Unknown rank " + code);
        }
    }

    /** Deals {@code hand} to forehand and {@code skat} to the skat, the rest to the others. */
    public static Deal deal(final String hand, final String skat) {
        final var rest = new ArrayList<Card>(Card.all());
        rest.removeAll(cards(hand));
        rest.removeAll(cards(skat));
        final var hands = new EnumMap<Seat, List<Card>>(Seat.class);
        hands.put(Seat.FOREHAND, cards(hand));
        hands.put(Seat.MIDDLEHAND, rest.subList(0, Deal.HAND_SIZE));
        hands.put(Seat.REARHAND, rest.subList(Deal.HAND_SIZE, 2 * Deal.HAND_SIZE));
        return new Deal(hands, cards(skat));
    }

    /** A deal in which forehand has a strong leaves game without the Unter of acorns. */
    public static Deal leavesDeal() {
        final var hands = new EnumMap<Seat, List<Card>>(Seat.class);
        hands.put(Seat.FOREHAND, cards("lU hU lA l10 lK lO l9 l8 aA bK"));
        hands.put(Seat.MIDDLEHAND, cards("aU hA h10 hK a10 aK aO b8 b9 l7"));
        hands.put(Seat.REARHAND, cards("bU bA b10 bO a9 a8 hO h9 h8 h7"));
        return new Deal(hands, cards("b7 a7"));
    }

    /** A deal in which forehand holds a Null hand; rearhand has no acorns. */
    public static Deal nullDeal() {
        final var hands = new EnumMap<Seat, List<Card>>(Seat.class);
        hands.put(Seat.FOREHAND, cards("a7 a9 aU l7 l8 h7 b7 b9 bU bK"));
        hands.put(Seat.MIDDLEHAND, cards("a8 a10 aO aK aA l9 l10 lU lO lK"));
        hands.put(Seat.REARHAND, cards("lA h8 h9 h10 hU hO hK hA b8 b10"));
        return new Deal(hands, cards("bO bA"));
    }
}
