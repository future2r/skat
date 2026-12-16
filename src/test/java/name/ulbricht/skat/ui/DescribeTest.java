package name.ulbricht.skat.ui;

import static name.ulbricht.skat.TestCards.card;
import static name.ulbricht.skat.TestCards.cards;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import name.ulbricht.skat.ai.Advice;
import name.ulbricht.skat.model.Declaration;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.Suit;
import name.ulbricht.skat.rules.GameResult;

class DescribeTest {

    private final Texts texts = new Texts();
    private final Describe describe = new Describe(this.texts);

    @Test
    void calculationOfASuitGame() {
        final var result = GameResult.evaluate(Declaration.of(GameType.LEAVES), 22,
                cards("aU hU lA l10 lK hA h9 h7 bO b8 aK b10"), 78, 6);
        assertEquals("mit 1, Spiel 2 × Grün 11 = 22", this.describe.calculation(result));
    }

    @Test
    void calculationWithoutAndHandAndSchneider() {
        final var result = GameResult.evaluate(Declaration.hand(GameType.GRAND), 18,
                cards("aA a10 lA l10 lK hA h9 h7 bO b8 aK b10"), 95, 8);
        assertEquals("ohne 4, Spiel 5, Hand 6, Schneider 7 × Grand 24 = 168", this.describe.calculation(result));
    }

    @Test
    void calculationOfNull() {
        final var result = GameResult.evaluate(Declaration.hand(GameType.NULL), 18, cards("a7"), 0, 0);
        assertEquals("Null Hand = 35", this.describe.calculation(result));
    }

    @Test
    void tipReasonsForAGameCountTrumpsAndUnter() {
        final var grand = Declaration.of(GameType.GRAND);
        assertEquals("Auch ohne Unter ist Grand mit deinen hohen Karten dein bestes Spiel.",
                this.describe.tipReason(Advice.declare(grand, Advice.Reason.DECLARE_GRAND, 0), ""));
        assertEquals("Mit einem Unter und deinen hohen Karten ist Grand dein bestes Spiel.",
                this.describe.tipReason(Advice.declare(grand, Advice.Reason.DECLARE_GRAND, 1), ""));
        assertEquals("Mit 3 Untern und deinen hohen Karten ist Grand dein bestes Spiel.",
                this.describe.tipReason(Advice.declare(grand, Advice.Reason.DECLARE_GRAND, 3), ""));
        final var leaves = Declaration.of(GameType.LEAVES);
        assertEquals("Dafür hast du einen Trumpf.",
                this.describe.tipReason(Advice.declare(leaves, Advice.Reason.DECLARE_SUIT, 1), ""));
        assertEquals("Dafür hast du 8 Trümpfe.",
                this.describe.tipReason(Advice.declare(leaves, Advice.Reason.DECLARE_SUIT, 8), ""));
    }

    @Test
    void tipReasonsNameSuitPartnerAndPoints() {
        assertEquals("Dann hast du kein Schellen mehr und kannst später stechen.",
                this.describe.tipReason(Advice.discard(cards("bK b7"), Advice.Reason.DISCARD_VOID, 4, Suit.BELLS), ""));
        assertEquals("Richard bekommt den Stich sicher. Gib ihm Augen mit, die du entbehren kannst.",
                this.describe.tipReason(Advice.play(card("a9"), Advice.Reason.SMEAR), "Richard"));
        assertEquals("Diese beiden Karten brauchst du am wenigsten.",
                this.describe.tipReason(Advice.discard(cards("b7 a7"), Advice.Reason.DISCARD_POINTS, 0, null), ""));
        assertEquals("Ihre 14 Augen zählen dann sicher für dich.",
                this.describe.tipReason(Advice.discard(cards("bK b10"), Advice.Reason.DISCARD_POINTS, 14, null), ""));
    }

    @Test
    void cardWithArticle() {
        assertEquals("das Rot-Ass", this.texts.cardWithArticle(card("hA")));
        assertEquals("den Grün-König", this.texts.cardWithArticle(card("lK")));
        assertEquals("die Schellen-Zehn", this.texts.cardWithArticle(card("b10")));
    }

    @Test
    void trickSum() {
        assertEquals("König 4 + Acht 0 + Ass 11 = 15 Augen", this.describe.trickSum(cards("hK h8 hA")));
    }

    @Test
    void hintNamesTheUnterThatCountsAsTrump() {
        assertEquals("Du musst Rot zugeben. Der Rot-Unter ist Trumpf und zählt nicht als Rot.",
                this.describe.playHint(cards("aU hU lA hA h9"), cards("hK h8"), GameType.LEAVES));
    }

    @Test
    void hintWithoutTheLedSuit() {
        assertEquals("Du hast kein Rot mehr. Du darfst stechen (Trumpf spielen) oder eine andere Karte abwerfen.",
                this.describe.playHint(cards("aU lA b9"), cards("hK"), GameType.LEAVES));
        assertEquals("Du hast keinen Trumpf mehr und darfst jede Karte legen.",
                this.describe.playHint(cards("hA b9"), cards("lK"), GameType.LEAVES));
        assertEquals("Du hast kein Rot mehr und darfst jede Karte legen.",
                this.describe.playHint(cards("aA b9"), cards("hK"), GameType.LEAVES));
    }

    @Test
    void groupLabelsAndGameNames() {
        assertEquals("Grün-Spiel Hand", this.describe.gameName(Declaration.hand(GameType.LEAVES)));
        assertEquals("Grand Hand Schneider angesagt",
                this.describe.gameName(new Declaration(GameType.GRAND, true, true, false, false)));
        assertEquals("Grand ouvert", this.describe.gameName(new Declaration(GameType.GRAND, true, true, true, true)));
        assertEquals("Null ouvert Hand", this.describe.gameName(new Declaration(GameType.NULL, true, false, false,
                true)));
        final var trump = HandGrouping.group(cards("aU l7"), GameType.LEAVES).get(0);
        assertEquals("Trumpf: Unter und Grün", this.describe.groupLabel(trump, GameType.LEAVES));
    }

    @Test
    void calculationWithEveryLevelAddsUpToTheValue() {
        final var result = GameResult.evaluate(new Declaration(GameType.GRAND, true, true, true, true), 18,
                cards("aU aA a10 lA l10 lK hA h10 bA b10 aK bK"), 120, 10);
        assertEquals("mit 1, Spiel 2, Hand 3, Schneider 4, angesagt 5, Schwarz 6, angesagt 7, offen 8"
                + " × Grand 24 = 192", this.describe.calculation(result));
        assertEquals(192, result.value());
    }

    @Test
    void calculationOfAnOverbidGameNamesTheCountedValue() {
        final var result = GameResult.evaluate(Declaration.of(GameType.LEAVES), 30,
                cards("aU hU lA l10 lK hA h9 h7 bO b8 aK b10"), 78, 6);
        assertEquals("mit 1, Spiel 2 × Grün 11 = 22. Das reicht nicht für das Gebot (überreizt). Gewertet wird 33.",
                this.describe.calculation(result));
    }

    /** The last level named in the calculation is the multiplier, whatever is announced and reached. */
    @Test
    void theNamedLevelsMatchTheMultiplier() {
        final var cards = cards("aU aA a10 lA l10 lK hA h10 bA b10 aK bK");
        for (final var declaration : List.of(Declaration.of(GameType.GRAND), Declaration.hand(GameType.GRAND),
                new Declaration(GameType.GRAND, true, true, false, false),
                new Declaration(GameType.GRAND, true, true, true, false),
                new Declaration(GameType.GRAND, true, true, true, true))) {
            for (final var outcome : new int[][] {{70, 6}, {95, 8}, {120, 10}, {20, 2}, {4, 0}}) {
                final var result = GameResult.evaluate(declaration, 18, cards, outcome[0], outcome[1]);
                final var line = this.describe.calculation(result);
                assertTrue(line.contains(" " + result.value() / 24 + " × Grand 24 = " + result.value()), line);
            }
        }
    }
}
