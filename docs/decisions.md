# Skat – Decisions

German words in quotes are texts of the user interface. Technology: `architecture.md`; words: `terms.md`.

## Product
| Topic | Decision |
|---|---|
| Target system | Windows 7, 32 and 64 bit, therefore a 32-bit runtime |
| Delivery | ZIP with `Skat.exe`, the runtime and the German player instructions `Liesmich.txt`; no installation, one instance at a time |
| Language | User interface and player instructions German only, everything else English |
| Look | Large, non-overlapping cards, the hand grouped by trump and suits; texts are never cut short |

## Rules (ISkO, the official German Skat rules)
| Topic | Decision |
|---|---|
| All players pass | Deal again |
| Kontra/Re | No |
| Scoring | No score sheet; only the result of the game just played is shown, nothing is stored |
| Game types | All official ones |

## Handling and help
| Topic | Decision |
|---|---|
| Playable cards | Always highlighted; the others cannot be clicked |
| Mouse | Left button only; the second click of a double click does nothing, as another button may have appeared under the mouse |
| Keyboard | After every change on the table no button has the focus; an open window keeps the keyboard to itself |
| Input during animations | None while a trick slides to its winner |
| "Tipp" | Names the move with a short reason and marks it; nothing is played automatically. It always follows the rules of the strength Normal |
| Bidding help | Shows the reachable bid, and a higher one that only holds in a hand game |
| Taking back a card | Only the own card, as long as nobody has played after it |
| Collecting a trick | Automatic, without a "Weiter" button; the last trick can be looked at any time |
| Sound "your turn" | Only after a move of a computer player |

## Computer players
| Topic | Decision |
|---|---|
| Casual ("Gemütlich") | Now and then plays a careless card, sometimes stops bidding early, never plays hand |
| Normal (default) | Remembers the played cards and follows the rules of thumb |
| Strong ("Stark") | Plays out many possible distributions before every card |
| Hand games | From Normal on, with very strong cards; Null ouvert hand with a safe Null |
| Rules of thumb | The game is chosen once, for the bid, and the skat is put away for it; Null stays possible if two high cards can be put away. The declarer draws trumps with the highest one, or else with a cheap one, never with an ace or ten that could be lost. Opponents give many points only if the trick is safe from the declarer by the cards known so far. An Unter is kept as long as another cheap card will do. Against Null, high cards are thrown away when the card does not matter. Open cards are taken into account |

## Card decks
| Deck | Decision |
|---|---|
| "Altenburger Blatt" (default) | Scans of a German-suited deck, from `decks/altenburg` |
| "Französisches Blatt" | From `decks/french`; all texts and symbols then use the French names |
| "Klares Blatt" | Own German-suited deck with large indices, drawn with JavaFX shapes, no image files |
