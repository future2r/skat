package name.ulbricht.skat.ui;

import static name.ulbricht.skat.TestCards.card;
import static name.ulbricht.skat.TestCards.cards;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import name.ulbricht.skat.ai.Advice;
import name.ulbricht.skat.ai.Strength;
import name.ulbricht.skat.model.Card;
import name.ulbricht.skat.model.GameType;
import name.ulbricht.skat.model.PlayerId;
import name.ulbricht.skat.model.Rank;
import name.ulbricht.skat.model.Seat;
import name.ulbricht.skat.model.Suit;

/**
 * Makes sure every text key used in the code exists, so no player ever sees a missing text.
 */
class TextsTest {

    /** A complete key literal; prefixes like {@code "suit." + name} are covered by {@link #allEnumKeysExist}. */
    private static final Pattern KEY = Pattern.compile("get\\(\"([a-zA-Z0-9.]+)\"\\s*[,)]");
    private final ResourceBundle bundle = ResourceBundle.getBundle(Texts.BUNDLE, Locale.GERMAN);

    @Test
    void allLiteralKeysExist() throws IOException {
        final List<Path> sources;
        try (var files = Files.walk(Path.of("src/main/java"))) {
            sources = files.filter(p -> p.toString().endsWith(".java")).collect(Collectors.toList());
        }
        for (final var source : sources) {
            final var matcher = KEY.matcher(Files.readString(source));
            while (matcher.find()) {
                assertTrue(this.bundle.containsKey(matcher.group(1)),
                        "Missing text " + matcher.group(1) + " in " + source);
            }
        }
    }

    /** Catches keys chosen by a condition, e.g. {@code get(won ? "result.won" : "result.lost")}. */
    @Test
    void allKeyLikeLiteralsInTheUiExist() throws IOException {
        final var literal = Pattern.compile("\"([a-z][a-zA-Z]*(\\.[a-zA-Z0-9]+)+)\"");
        final List<Path> sources;
        try (var files = Files.walk(Path.of("src/main/java/name/ulbricht/skat/ui"))) {
            sources = files.filter(p -> p.toString().endsWith(".java")).collect(Collectors.toList());
        }
        for (final var source : sources) {
            final var matcher = literal.matcher(Files.readString(source));
            while (matcher.find()) {
                final var key = matcher.group(1);
                final var resource = key.endsWith(".css") || key.endsWith(".properties")
                        || key.startsWith("name.ulbricht.skat.");
                final var systemProperty = key.startsWith("user.");
                assertTrue(resource || systemProperty || this.bundle.containsKey(key),
                        "Missing text " + key + " in " + source);
            }
        }
    }

    @Test
    void allEnumKeysExist() {
        for (final var suit : Suit.values()) {
            assertTrue(this.bundle.containsKey("suit." + suit.name()));
        }
        for (final var rank : Rank.values()) {
            assertTrue(this.bundle.containsKey("rank." + rank.name()));
            assertTrue(this.bundle.containsKey("rank.short." + rank.name()));
        }
        for (final var player : PlayerId.values()) {
            assertTrue(this.bundle.containsKey("player." + player.name()));
        }
        for (final var seat : Seat.values()) {
            assertTrue(this.bundle.containsKey("seat." + seat.name()));
        }
        for (final var type : GameType.values()) {
            assertTrue(this.bundle.containsKey("game." + type.name()));
        }
        for (final var rank : Rank.values()) {
            assertTrue(this.bundle.containsKey("rank.article." + rank.name()));
        }
        for (final var reason : Advice.Reason.values()) {
            assertTrue(this.bundle.containsKey("tip.reason." + reason.name()), "Missing reason " + reason);
        }
        for (final var strength : Strength.values()) {
            assertTrue(this.bundle.containsKey("strength." + strength.name()));
            assertTrue(this.bundle.containsKey("strength.text." + strength.name()));
        }
        for (final var topic : RuleTopic.values()) {
            assertTrue(this.bundle.containsKey("rules.title." + topic.name()));
            assertTrue(this.bundle.containsKey("rules.text." + topic.name()));
        }
        for (final var deck : CardDeck.values()) {
            assertTrue(this.bundle.containsKey("deck." + deck.name()));
        }
        assertTrue(this.bundle.containsKey("calc.matadors.with"));
        assertTrue(this.bundle.containsKey("calc.matadors.without"));
    }

    /** Every French text replaces an existing one, and all suit, Unter, Ober and game names have one. */
    @Test
    void frenchTextsReplaceExistingOnes() {
        for (final var key : this.bundle.keySet()) {
            if (key.startsWith(Texts.FRENCH_PREFIX)) {
                final var replaced = key.substring(Texts.FRENCH_PREFIX.length());
                assertTrue(this.bundle.containsKey(replaced), key + " replaces no text");
            }
        }
        for (final var suit : Suit.values()) {
            assertTrue(this.bundle.containsKey(Texts.FRENCH_PREFIX + "suit." + suit.name()));
            assertTrue(this.bundle.containsKey(Texts.FRENCH_PREFIX + "game." + GameType.suitGame(suit).name()));
        }
        assertTrue(this.bundle.containsKey(Texts.FRENCH_PREFIX + "rank." + Rank.UNTER.name()));
        assertTrue(this.bundle.containsKey(Texts.FRENCH_PREFIX + "rank." + Rank.OBER.name()));
    }

    @Test
    void frenchDeckUsesFrenchNames() {
        final var texts = new Texts();
        final var describe = new Describe(texts);
        texts.setFrench(true);
        assertEquals("die Pik-Dame", texts.cardWithArticle(card("lO")));
        assertEquals("Du musst Herz zugeben. Der Herz-Bube ist Trumpf und zählt nicht als Herz.",
                describe.playHint(cards("aU hU lA hA h9"), cards("hK h8"), GameType.LEAVES));
        final var trump = HandGrouping.group(cards("aU l7"), GameType.LEAVES).get(0);
        assertEquals("Trumpf: Buben und Pik", describe.groupLabel(trump, GameType.LEAVES));
        texts.setFrench(false);
        assertEquals("den Grün-Ober", texts.cardWithArticle(card("lO")));
    }

    @Test
    void everyImageDeckHasAllCardsAndABack() {
        for (final var deck : CardDeck.values()) {
            if (!deck.hasImages()) {
                continue;
            }
            assertTrue(CardView.hasImage(deck, "back"), deck + " back");
            for (final var card : Card.all()) {
                assertTrue(CardView.hasImage(deck, CardView.fileName(card)), deck + " " + card);
            }
        }
    }
}
