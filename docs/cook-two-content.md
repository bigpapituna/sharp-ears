# Cooking for two: what to write

Grown-ups can now switch on **Cooking together** on a recipe page. The cook-along then takes two cooks: the person holding the
phone ("you") and **"your date"**. There is no second profile and the app never knows who the date is. The steps alternate,
you first, and each step shows whose turn it is ("Your turn" / "Your date's turn"). Tapping that chip, or saying "swap", gives
the step to the other cook. The code is done. This file tells you, the content writer, what to write, where and how many.

Everything goes into the files the kitchen already uses, and each one has 3 real samples of every kind. Keep them (or rewrite
them) and add the rest.

| File | What you add | Shipped? |
| --- | --- | --- |
| `app/src/main/assets/cooking/play/play.json`, section `"two"` | the **plain** lines: shown on screen, said by the normal voice | every build |
| `app/src/afterdark/coach/coach_play.json` | the **coach's** take of each new plain line (Liam records it) | no (recording list source) |
| `app/src/afterdark/assets/coach/cook_notes.json` + `scripts/liam_cook_notes.json` | the milestone note (one, done) | the first only |

## What to write, and how many

| Kind | In `play.json` "two" | Wanted | Samples now | When the coach says it |
| --- | --- | --- | --- | --- |
| Handoff to you | `toYou` | 20 | 3 | the turn comes back to you, before the step's own line |
| Handoff to your date | `toDate` | 20 | 3 | the turn goes to your date, before the step's own line |
| Question for the pair | `wait`, `"kind": "tease"` | 12, each with its two reactions | 3 | a long timer's dead time (Chatty only) |
| Dare for the pair | `wait`, `"kind": "dare"` | 12, each with its reaction to Done | 3 | the same |
| Start line for two | `start` | 10 | 3 | as the session opens |
| Finish line for two | `finish` | 10 | 3 | a dinner's finish screen, in place of the solo dinner line |
| Milestone note "first dinner together" | `cook_notes.json`, trigger `first-dinner-together` | 1 | 1 (written) | the finish of the first dinner cooked together |

`CookTwoTest.theWritersTargets` prints the counts so far, by heat, and the kinds short of 4 sweet lines (it does not fail on a
short file).

When each one plays:

- **Handoffs**: only when the turn changes (a swap that keeps a run going says nothing), at most once a step, never on the
  first step (the start line greets the pair), never at Quiet. A swap mid-step is a change of turn too: the line for the cook
  who now has the step.
- **Wait moments**: while Cooking together is on, only the pair's are drawn, by the same rules as the solo ones (Chatty, a long
  timer, three a cook, one a timer, never in a timer's last 30 seconds). With it off, only the solo ones.
- **Start**: once, when the session opens, before "First, get everything out" (Normal and Chatty).
- **Finish**: a dinner only. A dessert or a skill cooked together keeps its stars line.

## Every line carries its heat

The coach's heat dial (Sweet, Flirty, Spicy; `docs/heat-content.md`) applies here. Every line for two is drawn from a bag, so
**every line must say its heat**, 1, 2 or 3 (the parser refuses one without):

- a handoff, start or finish line is always `{"say": line, "heat": 1 | 2 | 3}`, never a bare string;
- a wait moment has `"heat"` beside its id; its reactions go with it.

The heat is about what the **coach's take** says, as in `heat-content.md`: 1 warm and kind, 2 playful teasing, 3 bolder
innuendo and wanting, never explicit. Aim for at least 4 heat-1 lines in each kind (toYou, toDate, start, finish, and the wait
moments together), so Sweet is never thin, and about a quarter at heat 3.

## The format

```json
"two": {
  "toYou": [{"say": "Over to you for this one. Your date gets a breather.", "heat": 1}],
  "toDate": [{"say": "Hand the spoon to your date. You've earned a little rest.", "heat": 2}],
  "wait": [
    {"id": "two-who-tastes", "kind": "tease", "heat": 2, "say": "Be honest, you two. Who sneaks more tastes from the pot, you or your date?",
     "answers": ["Me, always", "My date"], "react": ["I suspected as much. A good cook tastes as they go.", "Your date has good instincts. Keep a spoon handy."]},
    {"id": "two-water", "kind": "dare", "heat": 1, "say": "A small dare for the pair of you. Pour each other a glass of water and clink them.",
     "done": "Lovely. Cooks who look after each other cook better."}
  ],
  "start": [{"say": "A dinner for two, cooked by two. I'll keep you both on track.", "heat": 2}],
  "finish": [{"say": "You two made that together. Sit down and enjoy it.", "heat": 1}]
}
```

- `toYou` is said to the person with the phone: "Over to you", "Back to you", "Your turn at the stove". `toDate` is said to
  both of you, about the date: "Hand the spoon to your date", "This one is your date's".
- A question is a tease (`docs/cook-play-content.md` "Tease"): two answers, one reaction each. The answers are said out loud,
  so each needs a word the other lacks ("Me, always" / "My date": "always" and "date"), 24 characters at most, no full stop.
  Put both choices in the question. A tease's reaction may be a list of lines (one is drawn), as in `heat-content.md`.
- A dare is for the two of them together and safe with a hot pan going: clink glasses, taste from one spoon, set the table,
  say something kind. Nothing with knives or the heat, nothing that leaves the stove for long. Done and Skip are its buttons.
  2.31.0: a taste is from a cooled spoonful (a blind taste or feeding each other with a hot spoon burns), and a dance or a
  bump at the counter keeps away from the hot pans.
- Ids: `two-...`, lowercase words joined by `-`, unique in the whole file (the solo moments' ids too).
- Finish lines suit any dinner: no dish names, nothing about a dessert.

## The coach's takes: `coach_play.json`

One row per new line, `{"for": "any", "orig": <the plain line exactly>, "coach": <one tag, a space, the take>}`, as
`docs/cook-play-content.md` says. Lines for two are **always** `"for": "any"`: no woman's or man's take, because the coach is
talking to a couple. A heat-1 take is the plain line with a calm tag (`[warmly]`); heat 2 and 3 add flirt around it.

## Your date has no gender

The app does not know who the date is. On screen and in speech the second cook is "your date", "the two of you", "you both",
"each other", "the other". Never he, she, him, her, his, hers, man, woman, guy, lady, husband, wife, boyfriend, girlfriend,
sir or madam, and none of the pet names (girl, boy, babe, darling, sweetheart, gorgeous, handsome). "Them" and "they" are fine.
The parser refuses a plain line with one of those words (naming `two`), and `CookTwoCoachTest` refuses a take with one.

## The register

As everywhere: for consenting adults, flirty and suggestive, **never explicit**. The coach is now the third person in a
couple's kitchen, so the warmth goes to both of them: he enjoys watching the two of you cook, teases who tastes more, notices
the way you look at each other. No anatomy, no sex acts, no crude words, nothing about bed or undressing. If a line would make
either of them wince when read out on the phone's speaker, it is too much at any heat.

## Rules every spoken line follows

The rules of `docs/cook-play-content.md`, plus one new word:

- Whole sentences ending in `.` or `?`. No exclamation marks, no dashes, slashes, brackets or symbols.
- Numbers and fractions as words. No brand or celebrity names.
- None of the words the cook says to the app: **next, done, finished, repeat, again, help, how long, what's next, yes chef,
  swap**. "Swap" is new: it gives the step to the other cook, so no line may say it, however long.
- A line is written once in the whole file, and is not a line the kitchen already says.
- Short: a handoff about 5 to 12 words (it comes before the step's own line), a question about 25 at most, a reaction or a
  dare's reply about 15, a start or finish line about 20.

## The milestone note

`first-dinner-together` is in `cook_notes.json` (for anyone, heat 1) with its row in `scripts/liam_cook_notes.json`, written
the way `docs/cook-notes-content.md` says. It is met by the first **dinner** cooked with Cooking together on, and it goes
ahead of every other milestone met with it (it is first in `CookNotes.MILESTONES`), so a first-ever cook done together hears it
and `first-cook` waits for the next cook. Rewrite it if you like: a new caption needs a new key (the SHA-1 rule) in both files.

## Checking your work

```
.\gradlew.bat -Psharpears.afterdark=true --max-workers=4 testDebugUnitTest --tests "*CookTwo*" --tests "*CookPlayTest*" --tests "*CoachPlayRowsTest*" --tests "*HeatDialTest*" --tests "*CookNotesTest*"
```

Then put the new lines on Liam's recording list, as in `docs/heat-content.md` "Checking your work" (the export with
`COOK_LINES_OUT` and `COOK_RECIPES`, then `python scripts/cooking_gap.py <export> "D:\ai\sharp-ears-media\recipes"`). The new
lines are kind "play" there: one row each, no sweet or spicy take. Until Liam records them, the coach shows them and does not
say them, and with the dial on they are not drawn while a recorded line of the same bag is there.
