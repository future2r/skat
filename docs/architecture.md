# Skat – Architecture

Product decisions are recorded in `decisions.md`.

## Technology

| Topic | Choice |
|---|---|
| Language level | Java 11 (`--release 11`), one module `name.ulbricht.skat` (`src/main/java/module-info.java`) |
| UI | JavaFX 11 (OpenJFX 11.0.2 from Maven Central for building and testing), no FXML, layouts built in code |
| Tests | The tests in `ui` that use `TableDriver` play with the real table, off-screen and on Windows only, as JavaFX needs a display elsewhere |
| Runtime for delivery | Liberica JDK 11.0.20.1 Full, Windows x86 (32-bit, includes JavaFX; the last update whose notes list Windows 7), reduced with `jlink` to java.base, java.desktop, java.prefs, javafx.controls, jdk.unsupported, jdk.localedata (de, en): about 47 MB |
| Launcher | `Skat.exe` via launch4j-maven-plugin (Launch4j 3.50), GUI header, starts `lib/skat.jar` from the class path (`module-info` is ignored there), uses the bundled `runtime` folder only, one instance at a time |
| Persistence | Only settings, with `java.util.prefs` (module `java.prefs`, needed in the jlink image) |
| Sound | Synthesized in code, played with `javax.sound.sampled` (module `java.desktop`, needed in the jlink image) |

## Packages

| Package | Content |
|---|---|
| `model` | Immutable domain types. Seats rotate with the dealer; `Declaration` validates the official combinations |
| `rules` | Pure functions over the model, fully unit-tested |
| `engine` | Game flow without UI dependencies. `Game` is a passive state machine: BIDDING → SKAT_DECISION → (DISCARD →) DECLARATION → PLAYING ⇄ TRICK_COMPLETE → FINISHED, or PASSED_IN; every step is an action of the acting seat, invalid actions throw. `PlayerView` is what one seat may know |
| `ai` | Computer players. Every decision of `SimplePlayer` is an `Advice` (move and reason), which also powers the "Tipp" button and the bidding help. The rules of thumb in `PlayRules` and `NullRules` also play out the deals of STRONG |
| `sound` | Sounds computed as PCM and played on a background thread; silent without a sound device |
| `ui` | JavaFX, no FXML, layouts built in code |

Strength of a suit game in `HandEvaluator`: 1 per trump, +0.25 for the trump ace and ten, 1 per side ace, 0.5 per side
ten with its ace, 0.5 for the Unter of acorns; a suit game from 6.5, a hand game from 9.

Computer strengths: CASUAL plays by rules of thumb with careless cards, NORMAL counts cards as well, STRONG deals the
unseen cards consistently with the play so far, plays each candidate card to the end and takes the best average; it bids
like NORMAL.

With the French deck, the text `french.<key>` replaces `<key>`. In the images of the decks, the French suits stand for the
German ones: clubs = acorns, spades = leaves, hearts = hearts, diamonds = bells, jack = Unter, queen = Ober.

`version.properties` is the only resource Maven filters, so it holds the POM version on the class path of `Skat.exe` as
well as on the module path of the tests, without relying on the JAR manifest.

Dependencies point downwards only: `ui → ai → engine → rules → model`, and
`ui → sound`. Everything except `ui` runs without JavaFX, so the rules, the
engine and the computer players are testable and simulate whole games headless.

## Threading

The engine and the computer players run on the JavaFX thread; a
`PauseTransition` lets each computer player act after a short pause. Even
"Stark" needs only milliseconds per card (at most 0.5 s by a time budget), so
no background task is needed. Only the sound plays on its own thread. A
finished trick stays on the table for 2 seconds (2.5 if the own card may still
be taken back) and is then collected; while it slides to its winner the table
takes no clicks, and the animation checks that the same game is still running.

## Screen

Designed for 1024×768 as the minimum. The table is laid out 738 pixels high
and scaled to the window height, so it scales up on larger screens. Its
middle part (trick, skat, panels, own hand) is always 1024 pixels wide; in a
wider window (up to 16:9) the top bar and hint bar grow and the computer
players move to the edges. A narrower window shows the 1024 pixels in full.
The window starts maximized.
