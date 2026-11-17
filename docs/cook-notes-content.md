# Cook notes: writing the kitchen's voice notes

After a cook reaches its finish screen, the coach leaves one voice note. The notes collect in the Cookbook tab, under
"Voice notes". The app's code for this is done. What it still needs is the words, and then Liam's recordings of them.

You write two files. Keep them in step: the tests fail when they disagree.

| File | What it holds | Shipped in the app? |
| --- | --- | --- |
| `app/src/afterdark/assets/coach/cook_notes.json` | What the screen shows: key, trigger, who it is for, caption | Yes, afterdark builds only |
| `scripts/liam_cook_notes.json` | What Liam says: the same rows with the delivery tag | No, it is the recording list |

## What is wanted

- 30 notes with trigger `seq`. The app gives these in file order, one per cook.
- 12 milestone notes, one for each trigger in the table below (cook-two added `first-dinner-together`, written). Each one is given once, the first time a cook meets it, ahead
  of the sequence.
- A few notes with a version for a woman and a version for a man (see "For a woman, for a man" below).

The file in the repo is written: 30 `seq` notes (3 with `w` and `m` versions) and the 11 milestones, all for anyone.
`CookNotesTest.theWritersFileIsComplete` checks for all 30 and all 11. Keep to it when you add or change notes.

## The milestones

The finish screen opens before the plate is rated, so a milestone is about the cook that just finished, never about the
future. If the coach was off at that cook (Liam not chosen, Only with headphones and no headphones in), the milestone passes
unheard and never comes back. A "first" note never arrives on the eighth cook. 2.31.0: the same when its note is hotter than
the cook's Heat setting (Sweet hears only heat 1, Flirty up to 2), so write a milestone warm unless it is fine to lose it at
Sweet; first-cook, five-stars and first-dinner-together are heat 1.

| Trigger | Met when the cook that just finished... | Write it as if... |
| --- | --- | --- |
| `first-dinner-together` | is the first dinner cooked with Cooking together on (cook-two, `docs/cook-two-content.md`) | the two of them cooked their first dinner together |
| `first-cook` | is the profile's first finished cook | their first dinner with him |
| `cook-3` | is the 3rd finished cook | three now |
| `cook-5` | is the 5th | five |
| `cook-10` | is the 10th | ten |
| `cook-20` | is the 20th | twenty |
| `first-dessert` | is a dessert, and no earlier cook was | they just made their first dessert |
| `first-date-night` | is on Tonight's Date night shelf, and no earlier cook was | they cooked a date-night dish |
| `first-skill` | is a skill lesson (knife work, searing...), and no earlier cook was | they learned a technique |
| `three-in-a-week` | makes three or more cooks in the same Monday to Sunday week | three dinners this week |
| `cooked-again` | is a dish they had cooked before | they came back to a favourite |
| `five-stars` | comes right after a cook whose plate was saved with 5 stars | "your last plate got five stars" |

Two things to know when you write them:

- When one cook meets several milestones, it gives the first one in the table. The others wait and come on the next cooks,
  still ahead of the sequence. So `cook-3` can arrive on the 4th cook. Do not lean on exact timing ("three, just now"):
  "Three dinners together" works either way.
- `five-stars` is always heard one cook late. Write it about the last plate, never "this one".

## The format

`cook_notes.json` is a list. One row per version of a note:

```json
[
 {"key": "937f156ba7700600", "trigger": "seq", "for": "any", "caption": "Leave the dishes for later. Put your feet up, you earned it. I'll be right here next time you're hungry. For dinner, I mean."},
 {"key": "eaed0ace610491aa", "trigger": "seq", "for": "w", "caption": "Watching you cook tonight, so sure of yourself... good girl. Save me a seat at the table next time."},
 {"key": "eaed0ace610491aa", "trigger": "seq", "for": "m", "caption": "Watching you cook tonight, so sure of yourself... good boy. Save me a seat at the table next time."},
 {"key": "8e7565b7680551d8", "trigger": "first-cook", "for": "any", "caption": "Your first dinner with me, and you saw it all the way through. I loved every minute in that kitchen with you. Same time soon?"}
]
```

- `key`: 16 lowercase hex digits, the first 16 of the SHA-1 of the caption with its spaces collapsed (SpokenCatalog.key).
  For a note with `w` and `m` versions, both rows share the key of the `w` caption. Change the words and the key changes.
  That is on purpose: the recording is named after the key, so new words need a new recording.
- `trigger`: `seq` or one of the 11 milestones above. One note per milestone at most.
- `for`: `any`, `w` or `m`. Leave it out and it means `any`. A note is either one `any` row, or one `w` row and one `m` row.
  Never all three.
- `caption`: the words shown on the card once the note plays. Trimmed, never empty, no tag, no dashes (no em or en dash, no
  " - "), no `·` or `*`.

The app reads the file strictly (`CookNotes.parse`). A bad row stops the whole file, and the error names the row. In the app,
a bad file means no cook notes at all (it logs `coach: cook_notes.json: ...`), so run the tests before you hand it on.

`scripts/liam_cook_notes.json` has one row for each row of `cook_notes.json`:

```json
 {"key": "8e7565b7680551d8", "for": "any", "orig": "Your first dinner with me, and you saw it all the way through. I loved every minute in that kitchen with you. Same time soon?", "coach": "[warmly] Your first dinner with me, and you saw it all the way through. I loved every minute in that kitchen with you. Same time soon?"}
```

- `orig` is the caption exactly.
- `coach` is what Liam says: one delivery tag, a space, then the caption exactly. The tags he knows are `[warmly]`,
  `[low voice]`, `[seductive]` and `[chuckles softly]`, and only at the start. One tag per note, nothing else in brackets.
  Liam's soft tags are most of his lines (2.24), so mix in `[warmly]` and `[chuckles softly]`.

A one-liner for the keys (Python):

```python
import hashlib; key = lambda t: hashlib.sha1(" ".join(t.split()).encode()).hexdigest()[:16]
```

## For a woman, for a man

The coach already talks to the player as a woman or a man (Settings, "How should your coach talk to you?"). A note with `w`
and `m` versions is recorded twice, as `<key>_w.ogg` and `<key>_m.ogg`, and each player hears their own. A player who chose
"Just use my name" never hears a `w`/`m` note: the app skips it and gives them the next one. So:

- Keep `w`/`m` notes few, and only where the words truly differ ("good girl", "good boy").
- Write every milestone as `any`, unless you accept that players by name never hear it.
- The `any` version must not assume a gender.

## The voice

The coach is for consenting adults: flirty and suggestive, never explicit. Warmth, teasing, innuendo, praise. No anatomy,
no sex acts, no crude words. A wink about being hungry is fine; spelling it out is not. Kids never see any of this
(cooking is grown-ups only), but write as if a partner might read the card over a shoulder.

These are notes left after dinner, so look back on the cook: the timing, the mess, the smell, the plate, the company. Each
one 1 to 3 short sentences, about 6 to 12 seconds spoken. The first words are the note's title in the Cookbook (up to the
first pause after three words, at most six words), so make them stand alone: "Leave the dishes for later" lists well;
"Mm, so" does not.

The app's own writing rules apply too: no dashes, no symbol glyphs. Ellipses ("...") are fine, Liam's lines use them.

## After the words: the recording

Not done by the app or the tests. When the file is final:

1. Render `scripts/liam_cook_notes.json` in Liam's voice like the other course lines (the 2.29 Qwen3 pipeline, or
   `course_render.py` with `COACH_JSON` set). Watch the variants: `course_render.py` names a file by `key` alone and makes
   `_w`/`_m` itself from "good girl" in the text. It does not read `for`. Flatten each row to
   `file = key + ("_" + for if for != "any")` first, or the `m` row overwrites the `w` row.
2. Copy the `.ogg` files into `app/src/afterdark/assets/coach/male_us/course/`.
3. Run the tests. `CoachRulesTest` accepts course files named after cook note keys. Until a note is recorded, the app skips
   it: no card, nothing in the Cookbook.

Other voices (Rory, Claire, Sienna) get cook notes only when their pack has the recordings. They do not narrate the kitchen
yet, so nothing shows for them.
