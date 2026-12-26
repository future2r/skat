# Terms in the program

The German terms the player sees, with their meaning. The player is addressed with "du". The exact
wording of every text is in `src/main/resources/name/ulbricht/skat/i18n/messages.properties`; this list is the
reference for choosing words.

## People and seats
| Term (German) | Meaning |
|---|---|
| Du | the human player |
| Ludwig | computer player (left) |
| Richard | computer player (right) |
| Geber | dealer (with three players always rearhand) |
| Vorhand, Mittelhand, Hinterhand | forehand, middlehand, rearhand: the seats in bidding and playing order |
| Alleinspieler | declarer: won the bidding and plays alone |
| Gegenspieler | the two opponents of the declarer |

## Cards
| Term (German) | Corner index | Note |
|---|---|---|
| Eichel, Grün, Rot, Schellen | symbol | acorns, leaves, hearts, bells; ranked in this order |
| Ass | A | ace, 11 points |
| Zehn | 10 | ten, 10 points |
| König | K | king, 4 points |
| Ober | O | 3 points |
| Unter | U | 2 points, always trump (except in Null) |
| Neun, Acht, Sieben | 9, 8, 7 | nine, eight, seven, 0 points |
| card name | – | suit + rank, e.g. "Eichel-Unter", "Rot-Ass", "Schellen-Zehn" |
| Trumpf | – | trump, e.g. the group label "Trumpf: Unter und Grün" |
| Augen | – | card points, 120 in total |

## Course of a game
| Term (German) | Where / meaning |
|---|---|
| Karten geben | dealing, start of a game |
| Reizen | bidding |
| sagen / hören (halten) | to say a value / to hold it: "Bisher gereizt: 20. Sagst du 22?" / "Ludwig sagt 18. Hältst du 18?" |
| Passe | pass, button during the bidding |
| Skat | the two face-down cards in the middle |
| Skat aufnehmen / Hand spielen | take up the skat / play hand, asked after winning the bidding |
| Drücken | discard: put two cards into the skat |
| Spiel ansagen | announce the game |
| Ausspielen, Zugeben, Stechen, Abwerfen | lead, follow suit, trump, discard while playing; always "zugeben", never "bedienen" |
| Stich | trick, three played cards: "Du bekommst den Stich: …" / "Ludwig bekommt den Stich: …" |
| Gewonnen / Verloren | won / lost, end of the game |
| Eingepasst, neu geben | all passed, deal again |

## Game types and announcements
| Term (German) | Note |
|---|---|
| Eichel-Spiel, Grün-Spiel, Rot-Spiel, Schellen-Spiel | suit games, base values 12, 11, 10, 9 |
| Grand | base value 24, only the Unter are trump |
| Null, Null Hand, Null ouvert, Null ouvert Hand | values 23, 35, 46, 59 |
| Hand | without taking up the skat |
| Schneider, Schwarz | a party with at most 30 points / without a trick |
| Schneider angesagt, Schwarz angesagt, Ouvert | announced Schneider/Schwarz, open cards; under "Weitere Ansagen …" |
| mit 1, ohne 2 … | matadors ("Spitzen"): the top trumps without a gap from the Unter of acorns that one holds ("mit") or lacks ("ohne") |
| Spiel 2 | multiplier: matadors + 1 (+ hand, Schneider …) |
| Rechenweg | calculation, e.g. "mit 1, Spiel 2 × Grün 11 = 22" |
| Überreizt | overbid: game value below the bid, the game is lost |

## Names with the French-suited deck
| German deck | French deck |
|---|---|
| Eichel, Grün, Rot, Schellen | Kreuz, Pik, Herz, Karo |
| Unter (die Unter) | Bube (die Buben), e.g. "Trumpf: Buben und Herz", "Leg den Pik-Buben" |
| Ober | Dame (article "die": "Leg die Pik-Dame") |
| Eichel-Spiel … Schellen-Spiel | Kreuz-Spiel, Pik-Spiel, Herz-Spiel, Karo-Spiel |

All other terms (Ass, Zehn, König, Trumpf, Grand, Null, Hand …) stay the same.
