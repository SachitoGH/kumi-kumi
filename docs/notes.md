# Notes

Everything we counted, tried and dropped while making the app. The short page is the [README](../README.md).

The versions 4.x mentioned here are before the public 1.0.

Colours: **C** blue (cyan), **M** pink (magenta), **Y** yellow, **V** violet, **G** green, **O** orange.

## The maths

"Counted" below means a program went through every possible case; it is not an estimate.

### How many cards are there?

This assumes that nothing sticks out of the card.

| Shape | Ways to lay the six tiles | Different cards | Not counting turned or mirrored ones | Cards with a single solution |
|---|---|---|---|---|
| Square | 760,320 | **138,636** | 17,427 | 11,376 (8%) |
| Ring | 201,600 | **83,448** | 10,449 | 27,120 (32%) |
| Cross | 66,240 | **33,918** | 8,499 | 20,940 (62%) |

If swapping the colours (all the blue for pink, say) also counts as the same card, the square still has 2,926 really different ones.
On top of that come the 306 shapes of the "?" option.

A square card has 4 solutions in the middle case (median), and up to 35.

### The three hidden facts

**1. Three squares are always doubled.** Six tiles have 12 halves and the 3x3 has 9 squares, so exactly 12 − 9 = 3 squares get two
layers. That is why a 3x3 card never has more than three mixed colours. If you see fewer, the others are the same colour twice.

> hidden stacks = 3 − mixed colours (on the ring and the cross: 4 − mixed colours)

**2. Each colour is there exactly four times.** Blue is twice on CC, once on CM and once on CY. Pink and yellow work the same way. So count the
squares that contain a colour, mixes included:

> hidden stacks of a colour = 4 − squares that contain it

**3. The chessboard.** Imagine the card as a chessboard. A tile always covers one dark and one light square, so there are always
six halves on dark and six on light. On the 3x3, dark is the corners and the centre (5 squares) and light is the edges (4 squares), so:

> of the three doubled squares, always **one is a corner or the centre, and two are edges**

On the ring and the cross it is two dark and two light.

![Shapes as chessboards](chess.svg)

### What about three layers?

We counted it. With three layers allowed there are 181,764 square cards, but the only new colour is brown (all three together), on one
square at most, in 17,160 of them. It adds little and the real rules forbid it, so the app stays at two.

---

## Difficulty

### Two players

The difficulty of a card is its **effort**, worked out exactly for two players:

- the **beginner** takes any tile and tries any place whose colours fit. Counted: the tiles laid before the end, wrong ones included;
- the **reader** looks for what is **forced**: a square that sticks out, a colour that only one tile can still bring. They see both layers of a square at
  once. Counted: the tiles laid, and the choices looked at before a forced one is met. When nothing is forced they have to guess.

The effort is the geometric mean of the two (multiply them, take the square root). It is the same however the card is turned or recoloured.

**How we got there.** Three measures failed before this one, each time because the owner's hands said otherwise:

1. *How often a solver gets stuck*: "easy" cards felt harder than "difficult" ones.
2. *False leads* (4.6 to 4.23), arrangements that look right for each one that is right: it only saw the beginner.
3. *Three players who lay one tile at a time* (4.24): the owner solved its hardest crosses in about 25 seconds. Those cards have one solution, so nearly every piece is forced, and
   the two squares that stick out give the first tiles away. For the reader, Très difficile was then easier than Difficile, in 4.23 as well.

### The real cards

The real deck is numbered from easy to hard. We measured five of them:

| Real card | Mixed colours | Solutions | Forced at the start | Beginner | Reader | Effort |
|---|---|---|---|---|---|---|
| No. 1 | 0 | 11 | 2 | 9 | 25 | 15 |
| No. 30 | 2 | 4 | 0 | 24 | 25 | 25 |
| No. 35 | 3 | 17 | 0 | 32 | 32 | 32 |
| No. 36 | 3 | 15 | 0 | 30 | 31 | 30 |
| No. 44 | 3 | 2 | 3 | 139 | 16 | 47 |

This is the printed order, but for the neighbours 35 and 36. Five cards out of 50 are only a clue.

### Do more solutions make a card easier?

For someone who tries at random, yes, if the mixes are the same. For someone who reads the card it is often the other way round: fewer solutions, more forced pieces. Tiles laid by a program that plays in any order, on 1,000 random square cards per row (6 is perfect):

| Mixed colours | 1 solution | 3 or 4 | 5 to 8 | 13 or more | Correlation |
|---|---|---|---|---|---|
| 0 | 26 | 15 | 11 | 9 | -0.65 |
| 1 | 38 | 24 | 19 | 14 | -0.62 |
| 2 | 66 | 40 | 31 | 24 | -0.56 |
| 3 | 96 | 62 | 48 | 35 | -0.53 |
| all cards together | 55 | 43 | 37 | 31 | **-0.29** |

-1 would mean "more solutions is always easier", 0 "no link". All together the link is weak, because cards with more mixes are harder but also
tend to have more solutions. Few random cards have a single solution (7 to 42 per row), so that column is rough.

### The five levels

Effort of a typical card in the app:

| Level | Mixes on the square | Square | Ring | Cross | "?" |
|---|---|---|---|---|---|
| Très facile | 0 | 15 | 9 | 9 | 11 |
| Facile | 1 | 20 | 12 | 12 | 16 |
| Moyen | 2 | 27 | 17 | 17 | 23 |
| Difficile | 2 or 3 | 37 | 22 | 23 | 33 |
| Très difficile | 2 or 3 | 48 | 28 | 29 | 48 |

- **Très difficile never has a forced piece at the start**, and few solutions, so that a lucky guess is not enough: 2 at most on "?", 4 on the other shapes.
  Difficile has one forced piece at most.
- The two hardest levels come from a list made in advance (`res/raw/hard.txt`), out of every card of every shape. Each one is shown turned, mirrored and with its colours
  swapped at random: 200 cards make up to 9,600 on "?", and 15 make up to 720 on the square.
- Ring and cross stop lower because they have hardly any harder cards.

### Is it better than before?

Très difficile, mean of 200 cards:

| | Forced at the start | Reader | Beginner | Effort |
|---|---|---|---|---|
| "?" 4.23 | 5.6 | 10 | 65 | 25 |
| "?" 4.24 | 3.6 | 12 | 138 | 40 |
| "?" now | **0** | **25** | 98 | **48** |
| Square 4.23 | 3.7 | 14 | 138 | 43 |
| Square 4.24 | 2.4 | 17 | 127 | 45 |
| Square now | **0** | **25** | 93 | **48** |
| Ring 4.23 | 1.3 | 17 | 52 | 28 |
| Ring 4.24 | 2.2 | 16 | 54 | 28 |
| Ring now | **0** | **22** | 36 | 28 |
| Cross 4.23 | 2.9 | 11 | 56 | 25 |
| Cross 4.24 | 2.7 | 13 | 53 | 26 |
| Cross now | **0** | **22** | 39 | **29** |

The new cards are harder to read and a little kinder to someone who tries at random. The measure was changed to agree with what the owner felt, so this table cannot
prove it right: only playing can.

---

## Shapes

**Which shapes work?** Six tiles cover at least 6 and at most 12 squares. The chessboard gives a quick test: a shape needs **3 to 6 dark
squares and 3 to 6 light ones**. The H fails: it has only two light squares, which take four halves at most, and six are needed.
Passing the test is not always enough, so the app also checks that the tiles really cover the shape.

**What makes a shape hard?** How much its squares touch. At the end of an arm a tile has one way to go; in a dense shape
it could go almost anywhere. With random colours, the beginner lays about 18 tiles on the easiest fifth of the shapes and 45 on the hardest.
The ring is easy because every square has only two neighbours. Shapes of 11 or 12 squares are not harder than those of 10.

**The "?" option** changes the shape with each card: 8 to 10 squares in one piece, inside 4x4, with at most two dead ends. The first three levels make
a new one each time; the two hardest take it from the list of hard cards.

| Squares | 8 | 9 | 10 | Total |
|---|---|---|---|---|
| Different shapes | 63 | 96 | 147 | **306** |

Turned and mirrored shapes count once here; with them there are 2,218. Très difficile keeps to the 44 shapes that have the hardest cards, 12 cards each at
most; Difficile uses 146.

---

## Strategy

### 1. Count the colours before you touch a tile

This is the best trick we found. Take this card:

```
M G Y
Y C M
M V Y
```

- Pink is on 4 squares (3 pink, 1 violet): nothing hidden.
- Yellow is on 4 squares (3 yellow, 1 green): nothing hidden.
- Blue is on 3 squares (1 blue, 1 green, 1 violet): **one blue is hidden**. The only plain blue square is the centre, so the centre is blue on
  blue.

You now know the three doubled squares, the whole middle column, before you start. Both solutions of this card do exactly that.

If a colour is missing once but has several plain squares, use the chessboard: one doubled square is a corner or the centre, two are edges.

### 2. Start with the tile that has the fewest places

On every square card with no mix, and still on 52% of those with three, at least one tile has **a single possible place**.
Look for it first. It is often a tile with the same colour twice:

| Square card with | Places for CC, MM or YY | Places for CM, CY or MY |
|---|---|---|
| 0 mixes | 1.5 | 2.5 |
| 1 mix | 1.6 | 3.3 |
| 2 mixes | 1.9 | 4.1 |
| 3 mixes | 2.1 | 5.1 |

Keep the two-colour tiles for the end: they fit almost anywhere.

### 3. Read the mixes

An orange square is always one pink half and one yellow half, from **two different tiles**: MY cannot do it alone, because its two halves are side
by side.

### 4. Look for what is forced

A square that sticks out has a single neighbour: whatever lies on it also lies there. If it is a mix, *both* its tiles do. Take them first, others follow.
On Très difficile nothing is forced at the start: try the tile or the square with the fewest ways, and look again after each tile.

---

## What we tried and dropped

Do not bring these back without asking: the owner said no, or they did not work.

- **Tiles to move on the screen**, to play without the real game (4.0): not the point of the app.
- **Favourites** (removed in 4.7, never used) came back in 4.18 at the owner's request, as a small bookmark, with a page for them and for cards made by hand.
- **A record on a single card**: you hardly ever meet the same card twice, and once solved it is easy.
- **A daily card, a handicap** (it would make the cards too small).
- **Ten fixed shapes**, some of them ugly: now three and "?". An H and a heart cannot be made.
- **Any random shape** of 7 to 11 squares in 5x5 (8,241 of them): too long or too easy.
- **False leads** (4.6 to 4.23) **and three players** (4.24) as the measure of difficulty: see [Difficulty](#difficulty).
- **Six levels**: one too many. Until 4.15 the five were called Facile to Extrême.
- **Both tiles moving** when a mixed square is touched: one went far, the other hardly moved. Now one stays still.
- **Tiles at the top in fixed layouts, hanging on the sides**: the middle stayed empty, not organic. Now all six are thrown at random.
- **Folding like origami**: another world than this game. **Sliding colour sheets**: they gave the solution away. **Solution tiles drawn
  slightly apart**: odd. **Tiles under the status bar**: messy.

## What we do not know

- The full list of the 50 real cards, and how the authors ranked them.
- What happens in the real rules when two players finish together.
- BoardGameGeek's forum could not be read. Elsewhere, in Japanese, French and English, we found no other app, fan cards, variant or expansion;
  the publisher's shop only adds two extra cards (search of December 2026).

---

## For developers

Plain Java and the Android framework only: no Gradle, no libraries. Android 12 or later.

- `./test.sh` tests the generator, the levels and the runs on the PC, in parts that run side by side.
- `./build.sh` builds `kumikumi.apk`; `./build.sh <adb serial>` also installs it.
- `./release.sh` puts the committed version online as a GitHub release: every phone then offers it. Raise `versionCode` and `versionName` first. `versionCode` went on from the 4.x versions (1.0 is 31): never lower it, or Android refuses the update.
- `tools/hardcards.sh` finds the hard cards again (about a minute). Run it after any change to `Effort` or to the goals of the levels.
- `tools/card.sh <number>` shows the card with this number, and how hard it is.
- `tools/pictures.py` draws the drawings of the README and of this page (`app.png` and `make.png` are screenshots of the emulator, in French, without symbols, the system bars cut off), `tools/sounds.py` makes the sounds.
- The signing key `~/android/kumikumi.keystore` is not in git. **Keep a copy**: without it, an update means uninstalling the app and
  losing the records.

| File | Role |
|---|---|
| `Shape` | The squares of a card. The index in the list is saved: add new shapes at the end. |
| `Puzzle` | A card and its solutions (`ways()`, the one it was made with first). |
| `Effort` | How hard a card is, for the beginner and the reader. |
| `Code` | The number of a card. Never change it: people have shared numbers. |
| `Deck` | The hard cards of `res/raw/hard.txt`, and the 48 looks of a card. |
| `Generator` | Lays the six tiles at random and reads the card off them, so it can always be made. Picks cards for each level, from the `Deck` for the two hardest. |
| `Run`, `Game` | Clock and score of a run; everything that is saved. |
| `MainActivity` | The page and the kinds of game. |
| `CardView` | The card, the hints and the solution. Draws the tiles on their way between the top of the page and the card. |
| `HeaderView` | The six tiles at the top. They are thrown anew when the card changes, and only then: not for a point, "Fini !", or the start of the clock on a blank card. |
| `Scatter` | Where they land: anywhere, at any tilt, not three deep, no large hole. |
| `OptionsPanel`, `Choice`, `LevelSlider`, `LayerButton`, `PlayerView`, `StepsView` | Controls and scores. |
| `Board` | The 4x4 grid where a card is made by hand, and the card its tiles make. |
| `Patterns` | Every card of a shape (0.15 s at most on the PC), and those left once some squares are painted. |
| `CardsPage`, `KeepView`, `Thumb` | The player's cards, the bookmark, a small card. |
| `MakerPage`, `MakerView`, `PaintPane`, `PaintView`, `Swatch` | Making a card: the page, with the tiles, with colours. |
| `Updater`, `ApkProvider` | Looks for a new release (at most once an hour), fetches it, hands it to Android's installer. |
| `Tiles`, `Ink`, `Sounds` | Drawing, colours sampled from the box, one note per tile, asked for early by the delay of the sound output (0.05 s with a speaker, up to 0.3 s with Bluetooth). |

The level of a card made by hand is the one of "?" whose effort is nearest.

How the generator picks a card. The goal of a level goes from the easiest to the hardest effort of the shape (`LISTED`, `ANY`) in even multiplications.

- **Listed shapes**, first three levels: 24 cards with the right number of mixes, `round(level x doubled squares / 3)`, and one of the 5 nearest to the goal.
- **"?"**, first three levels: 3 such cards on each of 8 new shapes, and the nearest to the goal.
- **The two hardest levels**: a card of the `Deck`, seen in a random look.

Records are kept under a new name since 4.24, because the cards got harder. The old ones are still on the phone, unused.

On the emulator, `uiautomator dump` hangs while the clock runs: use screenshots and fixed positions.

Font: Krona One (SIL Open Font License, in `licenses/`).

## Sources

- [Rules of Color Stack Match!](https://rulespal.com/color-stack-match/rulebook)
- [The Japanese publisher's page](https://engagingtoys.jp/item_product/tgg-11/)
- [BoardGameGeek](https://boardgamegeek.com/boardgame/455413)
- The French rules, a PDF on gigamic.com
- Every number in the maths, difficulty, shapes and strategy parts: our own programs
