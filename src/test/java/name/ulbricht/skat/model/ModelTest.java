package name.ulbricht.skat.model;

import static name.ulbricht.skat.TestCards.card;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;

import org.junit.jupiter.api.Test;

class ModelTest {

    @Test
    void deckHas32DistinctCardsWorth120Points() {
        assertEquals(32, Card.all().size());
        assertEquals(32, new HashSet<>(Card.all()).size());
        assertEquals(120, Card.totalPoints(Card.all()));
    }

    @Test
    void seatsFollowClockwise() {
        assertEquals(Seat.FOREHAND, Seat.FOREHAND.after(0));
        assertEquals(Seat.MIDDLEHAND, Seat.FOREHAND.next());
        assertEquals(Seat.FOREHAND, Seat.MIDDLEHAND.after(2));
        assertEquals(Seat.FOREHAND, Seat.REARHAND.next());
    }

    @Test
    void cardsAreCached() {
        assertSame(Card.of(Suit.HEARTS, Rank.ACE), card("hA"));
    }

    @Test
    void playerLeftOfDealerIsForehandAndDealerIsRearhand() {
        assertEquals(PlayerId.LEFT, PlayerId.HUMAN.onSeatWhenDealing(Seat.FOREHAND));
        assertEquals(PlayerId.RIGHT, PlayerId.HUMAN.onSeatWhenDealing(Seat.MIDDLEHAND));
        assertEquals(PlayerId.HUMAN, PlayerId.HUMAN.onSeatWhenDealing(Seat.REARHAND));
        assertEquals(PlayerId.HUMAN, PlayerId.RIGHT.onSeatWhenDealing(Seat.FOREHAND));
    }

    @Test
    void suitGameLookup() {
        assertEquals(GameType.LEAVES, GameType.suitGame(Suit.LEAVES));
        assertEquals(11, GameType.LEAVES.baseValue());
        assertTrue(GameType.GRAND.hasTrump());
        assertThrows(IllegalArgumentException.class, () -> GameType.suitGame(null));
    }

    @Test
    void validDeclarations() {
        final var nullOuvert = new Declaration(GameType.NULL, false, false, false, true);
        assertFalse(nullOuvert.isHand());
        assertTrue(nullOuvert.isOuvert());
        final var schneider = new Declaration(GameType.ACORNS, true, true, false, false);
        assertTrue(schneider.isHand());
        assertTrue(schneider.isSchneiderAnnounced());
        assertFalse(schneider.isSchwarzAnnounced());
        assertFalse(schneider.isOuvert());
        assertTrue(new Declaration(GameType.GRAND, true, true, true, true).isSchwarzAnnounced());
    }

    @Test
    void announcementsAreAddedWithWhatTheyInclude() {
        final var hand = Declaration.hand(GameType.GRAND);
        assertEquals(new Declaration(GameType.GRAND, true, true, false, false), hand.withSchneider());
        assertEquals(new Declaration(GameType.GRAND, true, true, true, false), hand.withSchwarz());
        assertEquals(new Declaration(GameType.GRAND, true, true, true, true), hand.withOuvert());
        assertEquals(new Declaration(GameType.NULL, false, false, false, true),
                Declaration.of(GameType.NULL).withOuvert());
        assertThrows(IllegalArgumentException.class, () -> Declaration.of(GameType.GRAND).withSchneider());
        assertThrows(IllegalArgumentException.class, () -> Declaration.of(GameType.GRAND).withOuvert());
    }

    @Test
    void invalidDeclarationsAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new Declaration(GameType.LEAVES, false, true, false, false));
        assertThrows(IllegalArgumentException.class,
                () -> new Declaration(GameType.LEAVES, true, false, true, false));
        assertThrows(IllegalArgumentException.class,
                () -> new Declaration(GameType.GRAND, true, false, false, true));
        assertThrows(IllegalArgumentException.class,
                () -> new Declaration(GameType.NULL, true, true, false, false));
    }

    @Test
    void aDealNeedsTenCardsPerSeatAndTwoInTheSkat() {
        final var all = Card.all();
        final var hands = new EnumMap<Seat, List<Card>>(Seat.class);
        hands.put(Seat.FOREHAND, all.subList(0, 10));
        hands.put(Seat.MIDDLEHAND, all.subList(10, 20));
        assertThrows(IllegalArgumentException.class, () -> new Deal(hands, all.subList(30, 32)));
        hands.put(Seat.REARHAND, all.subList(20, 29));
        assertThrows(IllegalArgumentException.class, () -> new Deal(hands, all.subList(30, 32)));
        hands.put(Seat.REARHAND, all.subList(20, 30));
        assertThrows(IllegalArgumentException.class, () -> new Deal(hands, all.subList(29, 32)));
        assertEquals(all.subList(20, 30), new Deal(hands, all.subList(30, 32)).hand(Seat.REARHAND));
    }
}
