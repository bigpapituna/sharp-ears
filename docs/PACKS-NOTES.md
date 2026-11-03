# Packs wave 1: agent reports for the integrator

## content-strings (branch packs-content-strings, commit 32ee292a) — done
- COURSE_UKULELE (20 lessons, 3/5/4/4/4 per level, `uke-`) in engine/strings/CourseUkulele.kt; COURSE_GUITAR (24, 3/6/6/5/4, `gtr-`) in CourseGuitar.kt. ExerciseRangeTest green (5 tests). Not registered anywhere.
- Uke chords written once per pitch (re-entrant twins): Am = A4+C4+E4, F = A4+C4+F4, G = G4+D4+B4; only C is four notes (G4+C4+E4+C5). Shapes.kt must match a chord by its pitch SET, not by four strings; chordSlack only applies to C.
- Twins: uke G (E string fret 3) and A (G string fret 2) duplicate open strings; the lane draws the lowest fret; scenes say so.
- READ scenes use PopVisual and RhythmVisual only (no keyboard pictures); a fretboard visual is a later nicety.
- Songs: Twinkle, Happy Birthday, Oh Susanna, Amazing Grace (I-IV-V); Oh Susanna and Amazing Grace changes want an ear check.
- Up strums use the same chord token as down strums; `fingers` left empty: FretboardLane must ignore piano Fingering.

## content-chess-cook (branch packs-content-chess-cook, commit 58b58155) — done
- COURSE_CHESS (20 lessons, 8/4/6/2 per level, `chess-`) in engine/chess/CourseChess.kt; all 10 themes used; examples checked with python-chess. Scene pictures via one helper `sc()` (PopVisual): the chess agent's board picture can replace that function.
- 16 recipes in assets/cooking/ (8 skills serves 0; 8 dinners) + coach_cooking.json (190 rows, keys = SpokenCatalog.key). The cook loader MUST skip coach_cooking.json when listing assets/cooking/*.json.
- MERGE: this branch converted `Game` from an enum to a sealed class (engine/playground/Playground.kt) plus stub `when` branches in ui/playground/PlaygroundStage.kt and PlaygroundFlowTest.kt. Take core's Game and drop these; CourseChess.kt only uses Game.ChessPuzzle(theme=, rating=, count=) and Game.ChessReach(piece=, from=).
- CourseContentTest (6 tests, MiniJson) green.
- Open: ChessReach assumes the UI resets the piece after each move; the "check" lesson uses mateIn1 400..500 (no check theme); Lichess "endgame" at 400..1100 may not be K+Q; stock skill is 121 min, bolognese 87; coach lines mild, not heat-checked by Roy; "Nf3"/"d4" captions may need `say` overrides at render time.

## voices (branch packs-voices, commit 78003cf0) — done
- APK 199.5 MB (from 368.5): Claire/Sienna/Rory course folders AND their bank oggs stripped from merge*Assets in build.gradle.kts; previews (start_*), voice.json, lines.json stay. Zips by scripts/voice_packs.py: female_us 61.0, female_au 57.6, male_irish 50.4 MB. VoicePacksTest (5) checks the gradle list = PACKS in the script.
- afterdark/VoicePacks.kt downloads BuildConfig.VOICE_PACK_URL (default the voices-1 GitHub release; -Psharpears.voicepackurl= overrides) into filesDir/coach/<voice>/, .ok last; CoachHost looks in the pack first; ClipPlayer plays absolute paths. files/coach excluded from backup. Debug-only cleartext to 127.0.0.1/10.0.2.2 (src/debug/res/xml/network_security_config.xml); emulator test used `adb reverse tcp:8765 tcp:8765`.
- MARGIN: 0.5 MB under 200 MB. String samples (~6 MB) and puzzles.json will push it over: the integrator must find room (candidates: main/assets 63 MB, samples-long, Liam's bank) and measure on a CLEAN package (delete the APK first; incremental packaging reads ~368 MB).
- HOSTING IS A ROY DECISION: uploading the zips to a GitHub release publishes the trained voices publicly, and a private repo's release assets are not publicly downloadable. Needs Roy's pick (R2 bucket, or a private-repo token never). Until then the three voices cannot download on Roy's build.
- Existing Claire users go quiet until they tap her row to download. No delete-pack button; size label fixed "60 MB".

## cook (branch packs-cook, commit a9e426da) — done
- engine/cooking/{Recipe,CourseCooking,CookPace}.kt, engine/praise/PaceBags.kt (PACE_ON_TIME/EARLY/LATE, CHECK_IN via Praise.bags), ui/cooking/{CookSession,CookListener,PantryPicker}.kt, proof recipes proof-eggs/proof-pasta, afterdark/coach/coach_pace.json (29 rewrite rows, not shipped). Game made a sealed class here too with CookSession(recipeId).
- Strict loader: `cooking/<file>: <field>: <why>`; skips coach_*.json; all 16 content recipes parse. Recipes.BUNDLED must list the content agent's 16 ids (RecipeTest fails on unlisted files); drop the proof recipes and update RecipeTest.
- Recognizer on 5566: on-device model missing (error 13) → falls back once to the default recognizer, offline preferred. Voice commands untested by real speech; many phones beep on each recognizer restart (consider muting the stream during restarts).
- MERGE: take core's Game, keep CookSession; add `is Game.CookSession` branches in PlaygroundStage, StageTime, PlaygroundFlowTest. Replace COURSE_COOKING fallbacks in LessonScreen and MainActivity with Courses.of(Subject.of(id)). Wire PantryPicker into the Dinners level via core's per-subject Learn.
- Pace/session lines are NOT in SpokenCatalog (SpokenCatalogTest fails on unrecorded lines): phone voice until rendered.
- Piano wording leaks into cooking: "Skip to playing", the piano pose on the stage, the finish card's 3-star text, a sticker drop in the pup world. Integrator fixes per subject.

## chess (branch packs-chess, commit 5ebcdd5c) — done
- chesslib 1.3.4 via JitPack (settings.gradle.kts exclusiveContent for com.github.bhlangonijr); chesslib + commons-lang3 + Lichess puzzles in Licences.
- 600 puzzles (60 per theme over five 200-point bands, 400-1400) in assets/chess/puzzles.json via scripts/pick_puzzles.py (data in C:\dev\tools\lichess). Tag counts: mateIn1 173, mateIn2 137, fork 75, pin 63, skewer 60, discoveredAttack 60, backRankMate 60, hangingPiece 69, opening 69, endgame 271.
- engine/chess/Puzzles.kt (loader, band-then-nearest picker, no repeats per step, grading: any mate counts on the last move; reach via attack tables). ui/chess/Board.kt (tap-tap, per-square nodes), ui/chess/ChessStages.kt drawn from PlaygroundStage's when. Right → LocalCheers.right + reply after 400 ms; wrong → LocalCheers.wrong + slide back; second wrong → puzzle dealt again.
- Game signatures: `data class ChessPuzzle(val theme: String, val rating: IntRange, val count: Int) : Game()`, `data class ChessReach(val piece: String, val from: String) : Game()`; Game sealed, old cases data objects, keep `entries` and `name`.
- Chess steps carry a dummy middle-C exercise because LessonScreen only shows a stage for steps with one: the content agent's chess steps have exercise = null, so the integrator must either give them the dummy or make LessonScreen show a stage for any step with a game (prefer the latter).
- Proving lessons chess-knight / chess-mate-in-one / chess-forks (level chess-first): REPLACE with the content agent's 20 (keep the debug-route examples working). Stopgaps to replace with Courses.of: LessonScreen level lookup / lessonNumber / chess feedback branch; MainActivity route searches COURSE + COURSE_CHESS.
- docs/ART-REQUESTS.md also created on chess, cook, likely strings: union them at merge.
- No coach voice by default on a fresh profile (needs the gate): expected.

## core (branch packs-core, commit 8bc6850c) — done
- engine/subject/Subject.kt (Subject, Courses, forProfile: grown-ups all five, big kids piano+chess, little kids piano only and no chips), Prefs.subject, chips on Today, Learn per subject with "coming soon", ui/Lane.kt (`interface Lane { Notes(LaneNotes, Modifier); Surface(LaneSurface, Modifier) }`, `object KeyboardLane`, `PlayerScreen(..., lane: Lane = KeyboardLane)`), ui/Subjects.kt (`hasSubjectStage(step)`, `SubjectStage(step, lessonId, deps, onEnded: (Report) -> Unit, modifier)`), debug route `--es subject uke|guitar|chess|cooking|piano`. Piano course dump and voice catalog byte-identical to main; 2118 tests green but PopPrivateTest.
- GAME CONFLICT: core made Game a sealed INTERFACE with data objects and no `entries`; chess and cook made it a sealed CLASS keeping `entries` and `name`. Take core's; port chess's/cook's `is` branches into ui/Subjects.kt's SubjectStage (each subject replaces its own line there) rather than PlaygroundStage. Steps with a Game carry no exercise (core's hasSubjectStage) → drop chess's dummy middle-C exercises.
- Placeholder course files add/add-conflict with content branches: take the content versions. Chess proving lessons: drop for the content agent's 20.
- After content merges: SpokenCatalogTest (two tests) and CoachRulesTest.theCourseFilesAreTheCatalogsGrownUpLines fail until new lines are rendered; exempt via Courses.lessons() filtering (non-piano subjects not yet recorded), with a TODO tied to the render job.
- Today stays piano-only on other subjects; its Chords tile opens Learn with no chords on non-piano subjects (hide it there).
- Strings plug-in: pass FretboardLane from LessonScreen for uke- and gtr- lessons; strings built its own Lane in its worktree → reconcile to core's.
- Extra AVD Fold_PK_Core (4.5 GB) left on disk by core; can be deleted after the round.

## strings (branch packs-strings, commit 822bed97) — done
- engine/strings/{Instrument (adds range, stringName, ofLesson), Shapes (match, place), Fretboard (Placement, FretGrid), StringCourses}.kt; ui/Lane.kt, ui/strings/{FretboardLane (+ChordCard), StringsLesson (rememberStringsLane: sets sampler + mic preset per lesson, restores on leave)}.kt; touches PlayerScreen, LessonScreen, MainActivity, audio/Stage.kt, audio/Sampler.kt (instrument()), engine/stage/StageSound.kt (strings()), NoteMatcher.kt, AboutScreens.kt (FluidR3 MIT licence).
- LANE CONFLICT: strings' `interface Lane { Notes(frame: LaneFrame, m); Target(frame: LaneFrame, m) }` with `class LaneFrame(song, positionMs, playing, expected, lit, labels, dimmed, hideBefore, lights, wrong, onNoteOn, onNoteOff)` and `PlayerScreen(..., lane: Lane? = null)`; core's is `Notes(LaneNotes)/Surface(LaneSurface)` with `lane: Lane = KeyboardLane`. Take core's shape; adapt FretboardLane to it (it only needs the LaneFrame fields).
- Delete strings' placeholders COURSE_UKULELE/COURSE_GUITAR/object Courses in StringCourses.kt; point the MainActivity route, LessonScreen's level fallback and Instrument.ofLesson at core's Courses.of / Subject.of. Keep `rememberStringsLane(lesson.id, ...)` and `lane = stringsLane` in LessonScreen.
- MatcherConfig.strings(base): oddRatio 0.11, octaveCheckInChords = false (piano default true). Known gaps as test exceptions: G2 credited as G3, G2 re-pluck every 500 ms missed, notes under 500 Hz repeated within ~361 ms not heard again.
- Samples: samples-uke 22 files 295 KB, samples-guitar 40 files 527 KB (Opus 48k; Android 10+ only, Android 9 falls back to piano). Test banks 825 KB + 1.5 MB WAV in src/test/resources (not in APK).
- Content's ExerciseRangeTest can use Instrument.range (uke 60..81, guitar 40..79). Content's uke chords are pitch SETS (Am = A4+C4+E4 etc.): verify Shapes.match handles 3-note uke chords and draws all four strings.
- Not drawn on the fretboard: hint glow, pointing hand, ghost hand, octave arrow (waited-on dots pulse). RunReplay and the debug lane dump are keyboard-only. No mic walk, only scripted MIDI.
