# Subject packs: ukulele, guitar, chess, cooking (2.20.0)

Roy, 2026-11-02: "start building it using chess, ukulele, and guitar. Also, I like the concept of cooking." One app, one set of
coach voices, several things to learn. Piano stays the base. This plan is the only brief the agents get beyond CLAUDE.md, so
it fixes every interface up front; agents in different worktrees must not need each other.

Ponytail applies: the smallest thing that works, `// ponytail:` on deliberate ceilings, one runnable check per non-trivial
piece. Kids and big kids never get coach content. Never touch emulator-5554. Never print or commit secrets.properties.

## What a subject is

A `Subject` is a top-level choice on Home, above Learn. Each has its own course (the same `CourseLevel > CourseLesson > Step`
shapes as piano), its own player for the interactive steps, and its own progress, namespaced by lesson id prefix so nothing in
storage changes: `uke-`, `gtr-`, `chess-`, `cook-`. Everything else is shared and untouched: coach voices and narration lookup
(SpokenCatalog keys the text), praise bags, cheers, streaks, Practice today, the step pop, the Learn screen.

```kotlin
// engine/subject/Subject.kt
enum class Subject(val id: String, val title: String, val prefix: String, val tabs: List<LearnTabs.Tab>, val mic: Boolean) {
    PIANO("piano", "Piano", "", LearnTabs.Tab.entries, true),
    UKULELE("uke", "Ukulele", "uke-", listOf(ROAD, THEORY, EAR), true),
    GUITAR("guitar", "Guitar", "gtr-", listOf(ROAD, THEORY, EAR), true),
    CHESS("chess", "Chess", "chess-", listOf(ROAD), false),
    COOKING("cooking", "Cooking", "cook-", listOf(ROAD), false);
    companion object { fun of(lessonId: String) = entries.lastOrNull { it.prefix.isNotEmpty() && lessonId.startsWith(it.prefix) } ?: PIANO }
}
```

- The current subject is a per-profile pref (`Prefs.subject`, default piano). Home shows a row of subject chips; Learn shows
  that subject's course and only its tabs. Kids see piano only (the other courses are grown-up and big-kid; chess for big kids
  is fine, cooking and the strings are grown-ups only in v1: `Subject.forProfile`).
- `COURSE` stays the piano course. Each subject exposes `val COURSE_<SUBJECT>: List<CourseLevel>` in its own file; a
  `Courses.of(subject)` function picks. `SpokenCatalog.all` adds every subject's lines so the normal voice and the coach render
  scripts see them without changes.
- Progress, stars, Practice today, Comeback: they key on lesson id already; the prefix is enough. `Subject.of(id)` is for the
  few places that must route to the right player (LessonScreen's step host).
- Steps that are not piano exercises use `Step.game` (the Playground precedent): the step's screen draws itself, the lesson
  runner (READ scenes, Next, step pop, cheers, end of lesson) is shared.

## Ukulele and guitar (strings)

Same notation, same Transport, same grading. A string instrument is a map from (string, fret) to midi plus a way to show it.

```kotlin
// engine/strings/Instrument.kt
enum class Instrument(val title: String, val open: List<Int>, val frets: Int, val sampleDir: String) {
    UKULELE("Ukulele", listOf(67, 60, 64, 69), 12, "samples-uke"),      // G4 C4 E4 A4, re-entrant
    GUITAR("Guitar", listOf(40, 45, 50, 55, 59, 64), 15, "samples-guitar"); // E2 A2 D3 G3 B3 E4
    fun midi(string: Int, fret: Int) = open[string] + fret
    /** Every (string, fret) that sounds [midi]; the course picks the lowest fret unless a shape says otherwise. */
    fun positions(midi: Int): List<Pair<Int, Int>>
}
// engine/strings/Shapes.kt: named chord shapes, "C" -> frets per string, low to high, -1 = muted. Uke: C G Am F D7 G7 Em A Dm E7 C7.
// Guitar: Em Am E A D G C Dm F(easy) B7 D7 A7 E7. A chord token in an exercise ("C4+E4+G4+C5:2") is drawn as its shape when one matches.
```

- `Exercise` gains nothing. Lessons write notes in midi names as now. Chords are `+` stacks; a strum is one group, and
  Transport's `chordSlack` (1 for 4+ notes) already forgives one missed string for the mic.
- Player: `ui/strings/FretboardLane.kt` replaces the keyboard lane: strings horizontal, frets as columns, notes falling onto
  (string, fret) dots, the chord's shape as a diagram card above. The embedded player (`PlayerScreen`) is parameterised by
  a `Lane` interface that the keyboard lane and the fretboard lane both implement; Perform/Wait/Listen logic unchanged.
- Mic: a `MatcherConfig` preset per instrument (`MatcherConfig.strings`): plucked strings have a strong fundamental and a
  soft attack on nylon, so `oddRatio` can rise and `attackDb` drop; start from the piano values and tune on synthetic
  fixtures rendered from the samples (the JVM fixture test pattern in NoteMatcherTest). `// ponytail: tuned on synthetic
  plucks; real-uke fixtures when Roy records some.`
- Demo sound: per-note ogg samples like `assets/samples`, produced by `scripts/gen_string_samples.py` from a free SF2
  (FluidR3_GM: program 24 nylon guitar for the uke, 25 steel guitar for the guitar) via FluidSynth, 2 s, Opus 48 kb/s, one
  file per midi in the instrument's range. Keep each set under 3 MB.
- Range: uke C4..A5 (the 12th fret), guitar E2..G5.

## Chess

No engine. Lessons are explainers plus `Game.ChessPuzzle` steps graded against a known solution, and `Game.ChessReach`
steps ("move the knight to every square it can reach") graded by legal-move generation. Legal moves, check and mate come from
`com.github.bhlangonijr:chesslib:1.3.4` (Apache 2; a correct move generator is 600 lines nobody should write again).

```kotlin
// engine/chess/Puzzles.kt
data class Puzzle(val id: String, val fen: String, val moves: List<String>, val rating: Int, val themes: List<String>)
// moves: UCI, the first is the opponent's move that sets the puzzle (Lichess convention), then player, opponent, player...
// assets/chess/puzzles.json: [{"id","fen","moves":["e2e4",...],"rating":600,"themes":["mateIn1","fork"]}], about 600
// puzzles, rating 400-1400, picked by scripts/pick_puzzles.py from the Lichess puzzle database (CC0,
// https://database.lichess.org/lichess_db_puzzle.csv.zst): the themes the lessons name, 40 per theme, spread over ratings.
// A lesson step asks for a theme and a rating band: Game.ChessPuzzle(theme = "mateIn1", rating = 400..800, count = 5).
```

- Board: `ui/chess/Board.kt`, Compose, tap a piece then a square (drag later), legal targets dotted, last move tinted,
  flipped when the player is black. Pieces: Unicode glyphs in v1 (`// ponytail: glyphs; a piece set when Roy picks one`).
- Grading: the player's move equals the solution's move → `InputResult.CORRECT` to the lesson runner's praise path, the
  opponent's reply plays after 400 ms; a wrong legal move → WRONG (the mistake bag, the piece slides back); the last move
  → the step pop. A puzzle step passes when `count` puzzles are solved with at most one wrong move each; the runner's
  pass/retry wording is reused.
- Coach reactions use the shared bags. Chess-specific narration lines live in the lesson texts only.

## Cooking

Nothing to grade: the phone cannot see the pan. So cooking is a guided session, not a graded course. The earned part is
pace and presence: each step has a duration, the coach reacts to you coming back on time, early, or late, and checks in
when a long step goes quiet. Hands are busy, so the session is driven by voice ("next", "done", "repeat", "how long") via
Android's `SpeechRecognizer` (on-device where the phone has it), with a big Next button as the fallback and the only path
when the mic is denied.

```kotlin
// engine/cooking/Recipe.kt — assets/cooking/<id>.json, one per recipe
data class Recipe(val id: String, val title: String, val serves: Int, val minutes: Int, val ingredients: List<String>,
                  val steps: List<CookStep>, val skill: Boolean = false)
data class CookStep(val text: String, val seconds: Int = 0, val timer: Boolean = false, val checkIn: Int = 0)
// seconds: expected time at the step (0 = untimed). timer: the step runs a kitchen timer the coach announces at the end.
// checkIn: seconds of silence before the coach asks whether you're still there (0 = never).
// Coach lines for a step come from the step's text as narration (SpokenCatalog keys it) plus the shared bags for
// on-time / early / late / check-in, a new small bag each in engine/praise (PraiseBags): PACE_ON_TIME, PACE_EARLY,
// PACE_LATE, CHECK_IN, 6 lines each, grown-up and coach wording.
```

- Two levels (Roy, 2026-11-02): **Skills** first (knife grip and the four cuts, pan heat, eggs three ways, a pan sauce, a
  stock, a vinaigrette, rice, searing), each a short session with the same step shape and no shopping; then **Dinners**, the
  recipes. A skill is a `Recipe` with `skill = true` and no serves. Both read as `cook-<id>` lessons.
- "What have you got?": a picker on the Dinners level with a dozen pantry chips (chicken, eggs, pasta, rice, tomatoes...)
  that filters the bundled recipes by their `ingredients`. `// ponytail: bundled recipes only; web search or suggestions
  need a server and a key, add when the bundled set runs out.`
- A recipe is a lesson (`cook-<id>`) with one READ step (ingredients, as scenes) and one `Game.CookSession(recipe)` step.
  Finishing the session passes the lesson; stars: 3 when no step ran over double its time, 2 when one did, 1 otherwise.
- The session screen: the step text large, the timer, the mic state, Next/Repeat buttons. The coach's narration of the step
  text plays on entering the step; "repeat" says it again.
- `SpeechRecognizer` and the note matcher must never hold the mic at once: the session owns it; piano's `MicInput` is not
  started on this screen. Recognition restarts after each result (it stops itself); errors fall back to the buttons
  silently and log once.

## Voice packs (Roy: Liam default, the rest downloadable)

- The APK ships only `coach/male_us`. `female_us`, `female_au`, `male_irish` course folders are excluded from the build
  (`androidResources.ignoreAssetsPattern` or a sourceSet exclude; verify with `unzip -l`) and zipped by
  `scripts/voice_packs.py` into `app/build/voicepacks/<voice>.zip` (the `course/` folder plus the voice's bank files).
- Download: `afterdark/VoicePacks.kt`: base URL from `BuildConfig.VOICE_PACK_URL` (secrets.properties key
  `VOICE_PACK_URL`, default `https://github.com/bigpapituna/sharp-ears/releases/download/voices-1/`; R2 later, same code).
  `HttpURLConnection` + `ZipInputStream` into `filesDir/coach/<voice>/`, a `.ok` marker when complete, a progress state the
  picker shows, resume by re-downloading (`// ponytail: no range requests; packs are ~60 MB`).
- Lookup: `CoachGate.narrationOf` and the bank loader look in `filesDir/coach/<voice>/` first, then assets. The voice picker
  shows all four with their previews (the 5-second previews stay in the APK); choosing an undownloaded one starts the
  download and keeps the current voice until it finishes. A voice with no pack and no assets is "Download, 60 MB".
- Target: the keyed APK under 200 MB.

## Agents

Worktrees in `C:\dev\piano-wt\pk-<name>` off `main`, each with `local.properties` copied from `C:\dev\piano-app`. Build with
`JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"` and `-Psharpears.afterdark=true`; PopPrivateTest fails in every
worktree (no keys), nothing else may. Emulators: core 5562, strings 5564, chess 5568, cook 5566; never 5554. Content agents
do not build; they run the one JVM test that parses their files.

| Agent | Model | Worktree | Builds |
|---|---|---|---|
| core | Opus, xhigh | pk-core | `Subject`, prefs, Home chips, Learn per subject, `Courses.of`, `Subject.forProfile`, `Lane` interface in PlayerScreen (keyboard lane behind it, no behaviour change), `Game` hooks for ChessPuzzle/ChessReach/CookSession as no-op stubs so other branches compile against them, SpokenCatalog per subject. Tests: SubjectTest, LearnTabs per subject, a LessonScreen walk on 5562 that the piano course is unchanged (run `scripts/qa-audit` on three lessons). |
| voices | Opus, high | pk-voices | Voice packs section, end to end: exclusion, zip script, download, lookup, picker. Verify the APK size and that Claire plays after a download from a local `python -m http.server` (set `VOICE_PACK_URL` for the run). |
| strings | Opus, xhigh | pk-strings | Instrument, Shapes, FretboardLane, matcher preset with synthetic fixtures, `gen_string_samples.py` and both sample sets, one proving lesson per instrument wired through `Courses.of` (the real courses come from content). Walk it on 5564 with the MIDI script harness (`scripts/qa-audit/walk.py` pattern). |
| chess | Opus, high | pk-chess | chesslib, Puzzles loader, `pick_puzzles.py` and `puzzles.json`, Board, ChessPuzzle and ChessReach step screens, grading into the lesson runner, three proving lessons. Walk on 5568 by debug route. |
| cook | Opus, high | pk-cook | Recipe loader, CookSession screen, SpeechRecognizer driver with button fallback, pace bags, one proving recipe. Walk on 5566 with buttons; note in the report whether the emulator's recognizer works at all. |
| content-strings | Sonnet, high | pk-content-strings | `engine/strings/CourseUkulele.kt` (20 lessons: holding, the four strings, first notes on each, C/Am/F/G, strums, first songs from the public-domain set), `CourseGuitar.kt` (24 lessons: same arc, six strings, Em/Am/D/G/C, power chords, first songs). Notation exactly as `Course.kt`; each lesson 3 to 6 steps; READ steps with scenes. Test: every exercise parses and sits in the instrument's range (ExerciseRangeTest, written by this agent). |
| content-chess-cook | Sonnet, high | pk-content-chess-cook | `engine/chess/CourseChess.kt` (20 lessons: the board, each piece, check, mate in 1, mate in 2, fork, pin, skewer, discovered attack, back rank, openings in three rules, endgame K+Q), each with READ scenes and puzzle/reach steps named by theme and rating band. `assets/cooking/*.json`: 8 skills (knife cuts, pan heat, eggs, a pan sauce, a stock, a vinaigrette, rice, searing) and 8 "date night" dinners, 6 to 15 steps each, realistic times, every dinner tagged with its `ingredients` for the pantry picker, written in the clean register (the coach rewrite comes later in coach_cooking.json alongside, same key scheme as `C:\dev\tools\elevenlabs\course\coach_*.json`: `{"key","orig","coach"}`). Test: every recipe and lesson parses. |
| integrate | Opus, xhigh | pk-merge | After all of the above: merge in the order core, voices, strings, chess, cook, content; resolve conflicts; version 2.20.0 / versionCode 40; full tests and lint; QA walk of three lessons per subject on 5562; CLAUDE.md section; report. |
| cleanup | Haiku | pk-merge | Lint warnings, dead stubs, naming, after integrate. |

Done means: tests green but PopPrivateTest, lint 0 errors, the walk done, a 20-line report at the end of the agent's output
with what was skipped and why. Each agent commits on its branch with a message that starts with `packs:`.

Not in this round: coach voice rendering for the new lines (a GPU job in `C:\dev\tools\tts-bakeoff\voices`, run after the
content is approved), drag on the chess board, a chess engine for free play, downloadable subject packs, piano-only kids.

## Art

Roy generates images on his Google plan (Gemini / Flow, the pup-clip workflow). Agents ship with placeholders (glyphs, flat
colour tiles, no photos) and append what they want to `docs/ART-REQUESTS.md`: one line per image with the file path it will
be read from, the pixel size, and the prompt, written so Roy can paste it. Nothing waits on art.
