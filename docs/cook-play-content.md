# Cook-play content: what to write

The cook-along session (Sharp Ears, Cooking) now has three new things to say. The code is done. This file tells you, the
content writer, exactly what to write, where, and how many. Everything you write goes into two files that already exist
with 3 real samples of each kind. Keep the samples (or rewrite them) and add the rest.

| File | What it holds | Who sees it |
| --- | --- | --- |
| `app/src/main/assets/cooking/play/play.json` | the **plain** text: shown on screen, said by the normal voice | anyone with Cooking (grown-ups only) |
| `app/src/afterdark/coach/coach_play.json` | the **coach's** take of each plain line: tagged, flirtier, recorded later by Liam | only the coach build (the afterdark wall) |

Every spoken line in `play.json` needs its row in `coach_play.json`, with the plain text copied **exactly**. A test fails
on any line without a row, and on any row whose plain text is not in `play.json`.

## What to write, and how many

| Kind | In `play.json` | Wanted | Samples now |
| --- | --- | --- | --- |
| Quiz | `wait`, `"kind": "quiz"` | 24 | 3 |
| Tease | `wait`, `"kind": "tease"` | 24 | 3 |
| Dare | `wait`, `"kind": "dare"` | 12 | 3 |
| Rescue problem | `rescue` | 12 (the ids below), 2 fixes each | 3 |
| Taste answer | `taste.salt`, `taste.sharp`, `taste.heat`, `taste.nothing` | 4 lines each | 1 each |
| Yes chef praise | `yesChef` | 16 plain lines: 8 for anyone, 8 with a woman's and a man's take | 3 and 3 |

`CookPlayTest.theWritersTargets` prints the counts so far (it does not fail on a short file).

### 1. While we wait: quiz, tease, dare

The coach offers one of these while a long timer runs (CHATTY talk only, three a cook at most). The question is said and
shown on a small card with two buttons. The cook taps one or says it. No answer in about 25 seconds and the card goes.

**Quiz**: a short cooking question with one right answer. The reaction teaches the point, right or wrong.

```json
{
  "id": "quiz-steak-rest",
  "kind": "quiz",
  "say": "Here's one for you. Should a steak rest for a few minutes before you slice it?",
  "answers": ["Yes", "No"],
  "answer": 0,
  "right": "Exactly. A few minutes of rest keeps the juices in the meat instead of on the board.",
  "wrong": "It should. Slice it straight away and the juices run onto the board. A few minutes of rest keeps them in."
}
```

- `answer` is the place of the right one: `0` for the first button, `1` for the second.
- `right` and `wrong` both state the fact. The wrong one is kind, never a scolding.
- Mix the right answer's place: about half first, half second.
- A true or false question uses `"answers": ["True", "False"]`.

**Tease**: a playful question about the cook. No right answer; one reaction for each.

```json
{
  "id": "tease-music",
  "kind": "tease",
  "say": "What's in the air in your kitchen tonight, music or quiet?",
  "answers": ["Music", "Quiet"],
  "react": ["Good. Food likes a little rhythm.", "Quiet is nice. Then it's just you and me."]
}
```

`react[0]` follows the first answer, `react[1]` the second.

**Dare**: a small thing to do in the kitchen while the timer runs. The buttons are always Done and Skip; Skip says nothing.

```json
{
  "id": "dare-water",
  "kind": "dare",
  "say": "Pour yourself a glass of water and take a sip. Cooks always forget to drink.",
  "done": "Good. A cook who looks after themselves cooks better."
}
```

Dares must be safe with a hot pan going: nothing that leaves the stove for long, nothing with knives, nothing with the
heat. Wipe, tidy, drink, taste, smell, stretch, set the table.

**The answers are said out loud.** The cook can say "first" or "second", or a word of the answer itself. So:

- Each answer needs a word the other does not have: "Like the sea" / "Like a soup" works (sea, soup), "Yes" / "No" works.
- Answers are button labels: 24 characters at most, no full stop, no question mark.
- Put the choices in the spoken question too ("music or quiet?"), since a cook at the stove may not be looking.

### 2. Rescue: "What's wrong?"

The cook taps Help (or says "help") and picks a problem. The fix is shown and said; the next time the same problem is
picked, the other fix is said.

```json
{
  "id": "too-salty",
  "problem": "Too salty",
  "fix": [
    "Add more of everything but the salt. A splash of water or unsalted stock, a little more of the main ingredient, then taste it once more.",
    "Stretch it out with some unsalted liquid and stir. A squeeze of lemon or a spoon of cream makes the salt taste softer too."
  ]
}
```

Use these twelve ids, in this order (the sheet shows them in file order), with these labels:

| id | problem | id | problem |
| --- | --- | --- | --- |
| `too-salty` | Too salty | `sauce-too-thick` | Sauce too thick |
| `too-bland` | Too bland | `sauce-split` | Sauce split |
| `too-sour` | Too sour | `sticking` | Sticking to the pan |
| `too-spicy` | Too spicy | `overcooked` | Overcooked |
| `burnt-bits` | Burnt bits | `undercooked` | Undercooked |
| `sauce-too-thin` | Sauce too thin | `too-much-smoke` | Too much smoke |

A fix is real cooking advice that works in most dishes: what to do first, in two or three short sentences. The two fixes
are two different ways in, not the same words twice. `too-much-smoke` starts with safety: heat down, pan off the heat,
window open.

### 3. Taste card

After a step that asks the cook to taste, a card asks "Taste it. What does it need?" with Salt, Something sharp, Heat
and Nothing. Each answer has 4 lines, said in turn.

2.30.0: which steps "ask to taste" is the step's words (a taste word, or "season" except on raw food, and not a doneness
check such as "Taste a grain"), unless a bundled recipe's step says `"taste": true` or `"taste": false` itself. The seasoning
lesson and the tomato sauce use `false` where the step already says what to add.

```json
"taste": {
  "salt": ["A pinch of salt, then stir and taste. Small pinches, so you can stop when it's right.", "...", "...", "..."],
  "sharp": ["A squeeze of lemon or a splash of vinegar. Just a little, and it brightens everything.", "...", "...", "..."],
  "heat": ["...", "...", "...", "..."],
  "nothing": ["Then leave it alone. You know when it's right.", "...", "...", "..."]
}
```

Say how much and how to add it (a pinch, stir, taste once more). Sharp means lemon, lime or vinegar; heat means chilli,
pepper or hot sauce. "Nothing" lines are praise for trusting your own palate.

### 4. Yes chef praise

The cook can say "yes chef" to move on. Every other time, the coach answers with one of these lines.

```json
"yesChef": ["That's the spirit.", "Love the attitude. On we go.", "Sharp as ever.", "Good answer.", "I like how you say that.", "Music to my ears."]
```

Write 16 short lines (two to eight words). 8 are for anyone. The other 8 are plain lines that the coach says one way to a
woman and another to a man: in `play.json` the line itself is neutral ("Good answer."), and its two takes go in
`coach_play.json` (below).

## The coach's takes: `coach_play.json`

One row per take, the shape the course's recordings use:

```json
{"for": "any", "orig": "Tell me something. Are you wearing an apron right now?", "coach": "[low voice] Tell me something. Are you wearing an apron right now?"},
{"for": "w", "orig": "Good answer.", "coach": "[low voice] Good answer... that's my good girl."},
{"for": "m", "orig": "Good answer.", "coach": "[low voice] Good answer... that's my good boy."}
```

- `orig` is the plain line, copied exactly from `play.json` (spaces and punctuation too).
- `for` is `any` for every line, except the 8 gendered yes chef lines, which have two rows: one `w`, one `m`. Nothing else
  may have a woman's or a man's take.
- `coach` starts with exactly one delivery tag and a space: `[warmly]`, `[low voice]`, `[seductive]` or
  `[chuckles softly]`. No other tag, no other brackets anywhere in the line. Mix the four tags.
- The coach keeps the plain line's meaning and its facts. A quiz reaction, a fix or a taste line keeps its instruction word
  for word; the flirt goes around it ("Easy now." before, "Slow and steady." after). A tease or a praise line can be
  rewritten more freely.
- Two more rows are already there for the code's own lines ("Taste it. What does it need?", "This is the last step.
  Nearly there."). Leave them.

## The register

The coach is for consenting adults: flirty and suggestive, **never explicit**. Warmth, teasing, innuendo, praise. No
anatomy, no sex acts, no crude words, nothing about bed or undressing. If a line would embarrass the cook when read out on
the phone's speaker in front of a friend, it is too much. The plain lines in `play.json` are cleaner still: warm and plain,
for anyone, never "girl", "boy", "babe", "darling", "sweetheart", "gorgeous", "handsome" or "sexy".

## Rules every spoken line follows

The parser (`CookPlay.parse`) and its tests refuse a line that breaks any of these, naming the field:

- One or more full sentences, ending in `.` or `?`. No exclamation marks.
- No dashes, slashes, brackets or symbols (`/ - – — · & % + = * # @`). Write "1 and a half", "salt and pepper".
- None of the words the cook says to the app: **next, done, finished, repeat, again, how long, help, what's next, yes
  chef, swap** (cook-two: "swap" gives a step to the other cook). ("Helps" and "helping" are fine; "help" is not.) The mic is paused while the voice talks, but the app must
  never be able to hear itself giving a command.
- A line is written once. Two kinds cannot share a line (they would share one recording), and no line may repeat a line
  the kitchen already says (a recipe's step or tip, a pace line).
- Ids: lowercase words joined by `-`, each used once in the file (`quiz-...`, `tease-...`, `dare-...` by habit).
- Short: a wait question is said in under 10 seconds (about 25 words), a reaction or a taste line under 6 (about 15
  words), a fix under 12. The card shows three lines of text.

## Checking your work

From the worktree (PowerShell, JAVA_HOME set as in CLAUDE.md "Commands"):

```
.\gradlew.bat -Psharpears.afterdark=true --max-workers=4 testDebugUnitTest --tests "*CookPlayTest*" --tests "*CoachPlayRowsTest*"
```

`CookPlayTest` reads `play.json` whole; `CoachPlayRowsTest` checks every row of `coach_play.json` against it. Then put
the new lines on Liam's recording list (CLAUDE.md "2.27.2"):

```
$env:COOK_LINES_OUT="$env:TEMP\cook_lines.json"
.\gradlew.bat -Psharpears.afterdark=true :app:testDebugUnitTest --tests "*CookingVoiceTest*" --rerun
python scripts/cooking_gap.py "$env:TEMP\cook_lines.json"
```

`CookingVoiceTest` fails until `cooking_gap.py` has listed the new lines in `scripts/liam_cooking_gap.json` (it fails on
the first run above, before the script; that run still writes the export). Until Liam records them, the lines are shown,
not said, with the coach on.
