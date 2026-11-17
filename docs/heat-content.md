# Heat: writing for the dial

Grown-ups with the coach voice on now choose how forward the coach is: **Sweet**, **Flirty** (today's tone, the default) or
**Spicy** (Settings > Playing, under the coach voice; and on a recipe page, under "While you cook"). The code is done. This
file tells you, the content writer, exactly what to write, where, and how many. Every file below already holds 3 real
samples of each new kind. Keep them (or rewrite them) and add the rest.

## What the three heats mean

The heat belongs to **what the coach says** (the tagged take Liam records), not to the plain words on screen.

| Heat | Name | The coach's take |
| --- | --- | --- |
| 1 | Sweet | Warm and kind. No innuendo, no pet names, nothing a colleague could not hear. Praise, care, encouragement. |
| 2 | Flirty | Today's coach: playful teasing and a little innuendo, "good girl" and "good boy", "for me", "just like that". |
| 3 | Spicy | Bolder innuendo and wanting: he likes watching you, wants you close, can't think of anything else. **Never explicit.** |

At every heat: no anatomy, no sex acts, no crude words, nothing about bed or undressing. Spicy is wanting and innuendo,
never a description. If a line would make the cook wince when read out on the phone's speaker in front of a friend, it is
too much at any heat. The plain words in `src/main` stay warm and plain for anyone, whatever the heat of their take.

## Two kinds of line

**Bag lines** are drawn from a bag (a shuffle: every line before any repeats, kept per profile). The dial picks among them:
Sweet draws heat 1 only; Flirty draws 1 and 2; Spicy draws 2 and 3, and reaches for a 3 more often than chance. A bag with
nothing at the setting plays its nearest heat instead of going quiet. Each bag line has a heat. The bag lines are:

- the praise moments of `app/src/afterdark/assets/coach/<voice>/lines.json` (Liam's 304; the other voices' 157 share his ids);
- the 10 pace and kitchen bags (`PaceBag` in `engine/praise/PaceBags.kt`, 15 lines each, plus the lines `play.json` adds);
- the wait moments (`play.json` "wait") and a tease's reactions when an answer has more than one;
- the yes chef praise (`play.json` "yesChef");
- the voice notes of both sets: `assets/coach/notes.json` (after a lesson, 30) and the `seq` notes of
  `assets/coach/cook_notes.json` (after a cook). 2.31.0: a note tied to its moment (a kitchen milestone's, and the four
  after-lesson notes that name a count: the 1st, 10th, 20th and 30th) is its one note, so it is never drawn: it plays only at
  a setting at least as hot as it (Sweet only a 1, Flirty up to 2), else that moment passes without it. Rate them gently.
  With the coach off or hushed (no setting), a bag never draws a heat-3 line while it has another.

**Fixed lines** are said as they come: a recipe step, a tip, a question, a rescue fix, a taste line, every lesson line of
every subject. They are not chosen, so they have no heat. Instead a fixed line may have up to three recordings:

| File | Played at | What it is |
| --- | --- | --- |
| `<key>.ogg` (or `<key>_w` / `<key>_m`) | Flirty, and whenever the others are missing | today's take |
| `<key>_s.ogg` | Sweet | `"[warmly] "` + the plain words. Made by the script, **you write nothing** |
| `<key>_h.ogg` | Spicy | a spicy take **you write** (task d) |

## The files

| File | What you change | Shipped? |
| --- | --- | --- |
| `app/src/afterdark/assets/coach/heat.json` | the heat of every **existing** bag line (task a) | afterdark builds |
| `app/src/main/assets/cooking/play/play.json` | new wait moments, reactions, yes chef lines, pace and kitchen lines, each with its `"heat"` | every build |
| `app/src/afterdark/coach/coach_play.json` | the coach's take of every new `play.json` line | no (recording list source) |
| `scripts/liam_heat_moments.json` | new praise moment lines, with their heat | no (recording list) |
| `app/src/afterdark/assets/coach/cook_notes.json` + `scripts/liam_cook_notes.json` | new after-dinner voice notes, with their heat | the first only |
| `app/src/afterdark/coach/coach_spicy.json` | the spicy takes of fixed lines (task d) | no (recording list source) |

An existing line's heat goes in `heat.json`; a **new** line carries its own `"heat"` where it is written (absent means 2).

## The tasks

Start by exporting every bag line with the coach's words and its heat now (PowerShell, from the worktree, JAVA_HOME set as
in CLAUDE.md "Commands"):

```
$env:HEAT_LINES_OUT="$env:TEMP\heat_lines.json"
.\gradlew.bat -Psharpears.afterdark=true testDebugUnitTest --tests "*HeatDialTest*" --rerun
```

`HeatDialTest.theWritersTargets` writes `[{bag, id, plain, words, heat, for}]` (`words` is the coach's take; `id` is what
`heat.json` takes) and prints every target below with how far along it is. It never fails on a short file.

### (a) Set the heat of every existing bag line

Read each line's `words` and decide 1, 2 or 3. Write only the 1s and the 3s in `heat.json`; a line not listed is 2.

```json
{
 "comeback_t04": 1,
 "baf6386ecb44b282": 1,
 "run_03": 3
}
```

- A praise moment line: its id from `lines.json` (`"run_03"`, `"halfway_04_w"`). One entry covers every voice.
- A pace, kitchen or yes chef line, a voice note: the 16 hex digit key of its words (the export's `id`;
  `SpokenCatalog.key`: the first 16 of the SHA-1 of the plain line, spaces collapsed).
- A wait moment: its id (`"quiz-steak-rest"`). Its reactions go with it; rate them only on a tease with more than one.
- Only bag lines. A fixed line in `heat.json` fails `HeatDialTest`.

How many: Liam's 304 praise lines, 150 pace and kitchen lines, 60 wait moments, 16 yes chef lines, 30 notes and 30 `seq`
cook notes: **590 lines to read** (the samples already carry their heat). Most will stay 2. Quizzes and dares are usually 1.

### (b) Sweet is never thin: at least 4 heat-1 lines everywhere

After (a), every moment and bag must have **at least 4 heat-1 lines for anyone** (a `w` or `m` line does not count). The
targets test prints the ones short and by how many. That is the 25 praise moments, the 10 pace and kitchen bags, the wait
moments, the yes chef praise and the `seq` cook notes. Write the missing ones as new lines with `"heat": 1`, where that kind
lives (formats below). A heat-1 take is a calm tag (`[warmly]` mostly) and warm, kind words.

`notes.json` (after a lesson): if it has fewer than 4 sweet notes after (a), say so to Roy instead of adding rows. Its 30
notes are counted by `CoachRulesTest` and new ones need their own recording list.

### (c) New spicy (heat 3) lines

| Where | How many | Samples now |
| --- | --- | --- |
| praise moments, `scripts/liam_heat_moments.json` | about 60, spread over the moments that fire most: `step_passed` 8, `run` 8, `recovery` 6, `mistake` 5, `steady` 5, `finish` 5, `stars3` 5, `halfway` 4, `hard_passed` 4, `start` 4, `run5` 3, `run10` 3 | 3 |
| each of the 10 pace and kitchen bags, `play.json` "bags" | 4 each, 40 in all | 2 (`pace.on_time`, `dinner.done`) |
| yes chef, `play.json` "yesChef" | 12 takes: 4 lines for anyone, and 4 neutral lines each with a woman's and a man's take | 2 for anyone, 1 pair |
| a spicy reaction for each of the 24 teases | 24 (one each, to the answer it fits) | 3 |
| after-dinner voice notes, `cook_notes.json` `seq` | 12 | 3 |

### (d) Spicy takes of fixed lines

In `app/src/afterdark/coach/coach_spicy.json`, one row per line: the **first** fix of each of the 12 rescue problems, and
every line of the taste card (its question "Taste it. What does it need?" and the 16 answer lines): **29 rows**, 3 done.

```json
{"orig": "A pinch of salt, then stir and taste. Small pinches, so you can stop when it's right.", "coach": "[seductive] Slowly now. A pinch of salt, then stir and taste. Small pinches, so you can stop when it's right. I love watching you get it just right."}
```

- `orig` is the line exactly as `play.json` has it.
- `coach` keeps the plain words **whole and in order** (a test checks); the heat goes around them.
- The sweet takes of fixed lines are not yours to write: the script makes them.

## The formats

### play.json

A wait moment takes `"heat"` beside its id. A line of `"yesChef"`, of a tease's `"react"` and of `"bags"` is a string or
`{"say": line, "heat": 1 | 2 | 3}`. A tease's reaction to one answer may be a list of such lines; one is drawn at the dial.

```json
{"id": "tease-dance", "kind": "tease", "heat": 3, "say": "Be honest. Do you dance a little when you cook, or stand perfectly still?", "answers": ["I dance", "Perfectly still"], "react": ["I had a feeling you might. Keep moving.", "Perfectly still. I don't believe you for a second."]},
{"id": "tease-music", "kind": "tease", "say": "What's in the air in your kitchen tonight, music or quiet?", "answers": ["Music", "Quiet"], "react": [["Good. Food likes a little rhythm.", {"say": "Then I hope it's something slow.", "heat": 3}], "Quiet is nice. Then it's just you and me."]},
"yesChef": ["That's the spirit.", ..., {"say": "Say that once more for me.", "heat": 3}],
"bags": {"pace.on_time": [{"say": "Right on cue. I could get used to this.", "heat": 3}], "pace.check_in": [{"say": "Take all the time you need. I'm here.", "heat": 1}]}
```

The bags are, by key: `pace.on_time`, `pace.early`, `pace.late`, `pace.check_in`, `dinner.start`, `dinner.done`,
`chat.start`, `chat.ask`, `chat.yes`, `chat.not_yet` (what each is for: the comments in `engine/praise/PaceBags.kt`). A line
already in its bag, an unknown bag, an unknown field and a heat other than 1, 2 or 3 fail the parser, naming the field.

Every new line needs its take in `coach_play.json` (`{"for": "any", "orig", "coach"}`; a gendered yes chef line a `w` and an
`m` row), exactly as `docs/cook-play-content.md` says. The plain line stays plain: never "girl", "boy", "babe", "darling",
"sweetheart", "gorgeous", "handsome" or "sexy" (the take may say them).

### scripts/liam_heat_moments.json (praise moments)

```json
{"id": "step_passed_h01", "moment": "step_passed", "for": "any", "heat": 3, "caption": "Mm. Just like that. You have no idea what that does to me.", "coach": "[seductive] Mm. Just like that... you have no idea what that does to me."}
```

- `id`: `<moment>_hNN`, numbered on from the last in that moment; a woman's and a man's version `<moment>_hNN_w` and
  `_hNN_m` (two rows, `for` `w` and `m`). The moments are `CoachBank.MOMENTS` (CoachRules.kt).
- `caption` is `coach` without its tag (it is shown in the cheer bubble). These lines are about playing the piano, not
  cooking; `lines.json` is the piano's praise.
- Once Liam's render of a row is in, it joins `male_us/lines.json` as `{id, moment, for, caption, ms, heat}` (the
  `coach_tones.py` way; rerun after `coach_bank.py`, which rewrites `lines.json`).

### cook_notes.json (after-dinner voice notes)

As `docs/cook-notes-content.md` says, with `"heat"` (both rows of a `w` and `m` note alike):

```json
{"key": "c537bbc1b0f4728f", "trigger": "seq", "for": "any", "heat": 3, "caption": "Dinner was lovely, but I kept watching the cook. Come back soon. I'll be counting the hours."}
```

and its row in `scripts/liam_cook_notes.json` (one tag, a space, the caption). A note the dial does not draw stays unearned
for another setting, so a cook at Sweet never uses up the spicy ones.

## Rules every spoken line follows

The rules of `docs/cook-play-content.md` hold for every new line: whole sentences ending in `.` or `?`, no exclamation
marks, no dashes, slashes, brackets or symbols, numbers and fractions as words ("one and a half", "seventy four degrees"),
no brand or celebrity names, and none of the words the cook says to the app (**next, done, finished, repeat, again, help,
how long, what's next, yes chef, swap**; "finished with" counts). A take is one of `[warmly]`, `[low voice]`, `[seductive]`,
`[chuckles softly]` and a space, then the words, nothing else in brackets. Mix the tags; Spicy leans on `[seductive]` and
`[low voice]`, Sweet on `[warmly]`.

## Checking your work

```
.\gradlew.bat -Psharpears.afterdark=true --max-workers=4 testDebugUnitTest --tests "*HeatDialTest*" --tests "*PlayHeatTest*" --tests "*CookPlayTest*" --tests "*CoachPlayRowsTest*" --tests "*CookNotesTest*"
```

Then put the new lines and takes on Liam's recording list (CLAUDE.md "2.27.2"; the 2.30.0 section has the folders):

```
$env:COOK_LINES_OUT="$env:TEMP\cook_lines.json"
$env:COOK_RECIPES="D:\ai\sharp-ears-media\recipes;C:\Users\roy_y\OneDrive\Desktop\Claude Code\trending\2026-W45"
.\gradlew.bat -Psharpears.afterdark=true :app:testDebugUnitTest --tests "*CookingVoiceTest*" --rerun
python scripts/cooking_gap.py "$env:TEMP\cook_lines.json" "D:\ai\sharp-ears-media\recipes"
```

`cooking_gap.py` lists every new line, every `_h` take and every `_s` take not yet recorded in
`scripts/liam_cooking_gap.json`. `scripts/liam_heat_moments.json` is its own list. Until Liam records them, a new bag line
is not drawn (the dial draws only lines he has recorded) and a fixed line plays its ordinary take.
