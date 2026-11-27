# Sharp Ears — Android piano learning app

Read PLAN.md first, then DESIGN-video-mic-chords.md. Implement one phase per session. Stop when its done-when list passes.

Package: com.bigpapituna.sharpears · Device: Samsung Galaxy Z Fold7 (Android 16) · Input: microphone first, USB-C MIDI optional.

## Commands (PowerShell)
- Unit tests: .\gradlew.bat testDebugUnitTest
- Build + install + launch + screenshot: .\scripts\dev.ps1
- Build + install: .\gradlew.bat installDebug
- Launch: adb shell am start -n com.bigpapituna.sharpears/.MainActivity
- Screenshot: adb shell screencap -p /sdcard/s.png; adb pull /sdcard/s.png out\screen.png
- Logs: adb logcat -d -s AndroidRuntime:E SharpEars:D
- Jank: adb shell dumpsys gfxinfo com.bigpapituna.sharpears | findstr Janky
- WAV inject (debug): adb shell am start -n com.bigpapituna.sharpears/.MainActivity --es wav <path> --es song <id>
- Lint: .\gradlew.bat lint

## Debug routes (2.10.1: keyed builds)
Every `--es`/`--ez`/`--ei`/`--ef`/`--el` launch extra the sections below list (`--es screen ...`, `seed`, `simple|layout`,
`today`, `midi`, `say`, `kidseed`, `--ez gate`, the demos' extras) acts only on a debug build and only when
engine/DebugRoutes.kt lets the launch through (security review 2026-10-22, finding 1). MainActivity asks it in onCreate and
onNewIntent (`routesAllowed`) and strips a refused launch's extras before anything reads them (`withoutDebugExtras`; only the
weekly brief notification's `brief_profile`/`brief_period` stay), so TheoryScreen and the demos (EmailDemo, BriefDemo,
PupDebug, SkinDemo, WorldDemo) never see them. DebugRoutesWiringTest fails if a new file reads intent extras.
- Keyless builds (no `DEBUG_ROUTE_KEY` in secrets.properties: every worktree and emulator build agents make): as before,
  `adb -s emulator-5558 shell am start -n com.bigpapituna.sharpears/.MainActivity --es screen settings` (2.16.1: add `--es tab playing|look|sound|family|about`).
- Keyed builds (Roy's, and the ones he gives testers): `.\scripts\set-debug-key.ps1` once (a random 24-character key into
  secrets.properties, never shown; it prints "Saved."; `-Remove` takes it out), rebuild, then every route through
  `.\scripts\adb-route.ps1 -Serial <serial> --es screen settings` (it adds `--es dk <key>` from secrets.properties without
  printing it; the serial is required, `-Serial` first or `$env:ANDROID_SERIAL`). Without the key the app opens as a plain
  launch and logs `debug routes: extras ignored (no_key): screen` (`wrong_key` for a wrong one).
- Never, keyed or not: a VIEW intent (a `sharpears://` link, a browser's `intent://`), any action but none or MAIN, a launch
  from the launcher (its category, source bounds or a shortcut id) or a browser (BROWSABLE), a release or profile build.
  Logged as `extras ignored (action)` / `(launcher)`.
- BuildConfig holds `DEBUG_ROUTE_KEY_SHA256` (the key's SHA-256), never the key. To try a keyed build without touching
  secrets.properties: `.\gradlew.bat installDebug -PdebugRouteKey=test123`, then `--es dk test123` (the property is read
  before the file); install again without it to go back to keyless.
- 2.19.0 notes (QA 2026-11-02, B-10): `--es screen sight --ei level 1|2 --es midi "<script>"` now reaches the falling-note
  pieces too (before, only `--es inject`); `--es screen practice --es tab arpeggios` opens the Arpeggios view in the Full layout
  only: the Simple layout has no arpeggios, so it shows Scales (by design). `--es midi` is a pretend MIDI keyboard, so the coach
  behaves as with MIDI (lines play at once); to see the mic rules (the held reaction) use `--es inject synth:...` with the mic on.

## Rules
- Stdlib and platform APIs first. New dependency only if PLAN.md names it.
- engine/ has no Android imports. Test it on the JVM.
- One test per non-trivial logic piece. JUnit only.
- Log every NoteEvent and transport state change with tag SharpEars at debug level. Assert on logs, not pixels, when possible.
- Mark deliberate shortcuts: // ponytail: <ceiling>, <upgrade path>
- Commit once per phase: "P<n>: <summary>". Never commit keys or signing files.

## Key paths
app/src/main/java/com/bigpapituna/sharpears/{engine,audio,ui,data} · assets/songs/index.json · scripts/dev.ps1 · out/screen.png

## Phase status
- P0 bootstrap: done 2026-10-07. Build, unit test, lint (0 errors), emulator screenshot all pass.
- P1 song model + SMF parser: done 2026-10-07. 6 JVM tests; Für Elise (Mutopia, PD) parses to 905 notes, 2:10, both hands.
- P2 keyboard + sampler: done 2026-10-07; Roy confirmed sound on the Fold7. 10 JVM tests + 1 multi-touch instrumented test (connectedDebugAndroidTest). Samples: VSCO 2 CE upright, CC0, scripts\samples.ps1.
- P3 falling notes + listen mode: done 2026-10-07 on the emulator. 18 JVM tests; lane positions within 1 px at 3 timestamps (scripts\lanecheck.py); 0.11% janky frames. Fold7: p95 frame 12 ms, 1.8% janky (emulator p95 23 ms is emulator overhead).
- P4 wait mode, loop, hands: done 2026-10-07. 28 JVM tests. Emulator E2E via adb: wrong key -> WRONG + redFlash, no advance; 14 groups walked; chord A2+A4 needs both; A-B loop wraps (fixed: B at playhead); Left-hand mode waits only for left notes, right notes dimmed and auto-played. Notes outside the keyboard range are auto-played (Transport.playable).
- P5 MIDI input: done 2026-10-07. 6 parser tests (34 JVM total). Verified with Roy's Yamaha digital piano (USB, "Yamaha Corporation Digital Piano") on the Fold7 over Wi-Fi adb: notes parse, active sensing ignored, wait mode advances and flags wrong notes. Open: hot-plug (unplug/replug adapter) check. MIDI notes do not play through the sampler (the piano sounds itself). The Yamaha also exposes USB audio capture, a possible clean input for P6 experiments.
- P6 mic matcher: done 2026-10-07. Verified on Roy's Yamaha via the Fold7 bottom mic with MIDI as judge (session-155837, local only): 33/33 scale notes heard, 0 false strikes, median 113 ms key-to-detection (includes capture latency). Profile build on the Fold: mic thread 6.5-9% of a core, 0 janky frames. Emulator injection: 13/13 groups.
  Design notes: decimated bands (12/24/48 kHz, 2048-sample windows), cached "before" windows, taper 0.25, per-partial fresh rise, semitone/neighbour/sub/odd/sharpness checks, chord-aware probes (group from Transport.listenGroup).
  Fold quirks: capture path is VOICE_RECOGNITION (no UNPROCESSED); AudioRecord.getTimestamp framePosition is offset (put MIDI truth 1.5 s early), so MicInput maps MIDI to audio with its own read clock.
  Mic wrong-note flashes were OFF by default here (on by default since 2.1, see below; MicInput.wrongFlash, switch in Microphone setup): Roy's room has talking/TV and loudness jumps cannot be told from wrong notes (57 false flashes in 54 s). Upgrade path: name the wrong note via a semitone-grid search.
  Open: back mic vs bottom mic comparison; labelled fixtures (scale-left etc.) never recorded, only the live session with truth.
- P7 chords: done 2026-10-07. engine/Chords.kt (15 types x inversions x 12 roots, fingering, 4 progressions in C/G/F/D/A with voice leading; 4+ note chords drop the right-hand root), ChordDrill, ui/ChordsScreen.kt (Dictionary with fingering labels + Play, Practice by touch/MIDI/mic with streaks, Progressions -> player in wait mode). Mic: octave doublings inside a chord are credited from the lower note; Transport.chordSlack = 1 with the mic (4+ note chords pass with one note unheard). Emulator: practice by touch 4/4 with a correct miss, by injected audio 3/3; progressions by injected audio 4/4, 4/4, 12/12. Debug extras: --es screen chords --es tab practice|progressions, --es song prog:<i>:<key>.
- Mic chord fix (2026-10-07, from Roy's chord-practice session session-163012, no MIDI): the "two partials must jump" rule rejected real chord notes on his piano (only the fundamental clears once chord-mates' shared overtones are set aside). Now one fresh partial counts if it is the fundamental, a hammer attack (>= 3 dB broadband jump) came within 180 ms, and the note's total power is not falling (that last guard stopped a false C4 in the scale recording). Chord practice listens in the shown octave and the octave below via NoteMatcher.groups (one group per octave; a single group buried upper notes in their lower octave); strikes that began before the chord appeared are ignored. Replay of Roy's session: Bb 18.5 -> 7.8 s, Em 23.2 -> 3.6 s, F#m 13.9 -> 10.8 s. Fold: mic thread 9-11% of a core in chord practice (profile build).
- False-green fix (2026-10-07, from session-164847: 14 notes marked green with nothing played): faint wobbling leftovers from the previous chord and room-noise flukes passed every relative check because the fixed floor (-66 dB) sat far below Roy's room (-45..-60 dB). Final gate in NoteMatcher: the lowest partial must jump >= 18 dB (a fresh note out of quiet) or the strike must rise >= 10 dB above the room background (quietest 5% of the last 20 s of hop loudness; a 5 s window measured the music itself and dropped real notes). Replay: 14/14 false greens rejected, all real strikes kept, scale 33/33. Test notesBuried... replaced by faintRingingNoteWobblingInARoomDoesNotCount (210 false strikes without the gate, 0 with).
- UI redesign + icon (2026-10-07): ui/Theme.kt (SharpEarsTheme: dark stage, orange right hand/primary, blue left hand/secondary, green good), adaptive icon res/drawable/ic_logo.xml (concept A, sharp inside an ear; B and C are in the OneDrive piano-app folder). Library is the home screen.
- P8 library + tutorials + import: done 2026-10-07 (emulator; Roy's phone was away). 12 bundled songs in assets/songs (Mutopia PD MIDIs; Twinkle, Ode to Joy, Happy Birthday, Amazing Grace, Canon written by scripts\gen_songs.py; Moonlight is CC BY-SA 2.5). Gymnopedie No. 1 is not on Mutopia: replaced by Chopin Prelude Op. 28 No. 4. Clair de Lune is the full piece (hard), not simplified. index.json: 2 oEmbed-checked tutorial videos per song (checkedOn 2026-10-07) + the Alicia entry (file user/alicia.mid, locked until imported). Import: SAF OpenDocument -> files/user/ (+ files/user/index.json for new songs); a broken file shows "Could not import" (LibraryContentTest truncates fur-elise.mid). Tutorial panel (ui/Tutorial.kt, android-youtube-player core 13.0.0): video follows the song once aligned with "First note" (anchor in prefs per song+video), pauses while wait mode holds, seeks on drift > 0.4 s, muted while the mic listens without headphones, Open in YouTube intent. Emulator: aligned at 7.17 s, song seek -> one video seek 15.48 -> 26.16 s.
- P9 polish: done 2026-10-07. data/Prefs.kt: resume position, played flag, best Perform score per song; key labels (off / C keys / all white keys), app sound; Settings screen with attributions. Survives force-stop ("prefs restored" log line). Every key has a TalkBack node (Keyboard KeySemantics; uiautomator dump lists C2..C5 and all controls). lint: 0 errors. Profile APK 22.9 MB (debug 30.5 MB).
- Fold tabletop: done 2026-10-07. ui/Posture.kt (androidx.window 1.5.1): HALF_OPENED + HORIZONTAL fold -> lane (+ video) above the hinge, bar + keyboard below, keyboard under the lane so columns line up. Verified on Fold_API37 (adb emu posture 2 with the display rotated: hinge at y=1038) and with --ez tabletop true. Android 16 ignores the landscape lock on large screens, so on the inner display the player follows the phone's rotation.
- Chord lessons: done 2026-10-07. engine/Lessons.kt (Leitner boxes 0..5 at 0/1/2/4/7/14 days, due queue, unlock at average box 3, chord labeler per bar, song packs), assets/lessons/*.json (6 packs, scripts\gen_lessons.py), data/LessonStore.kt (mastery prefs, session), Chords > Lessons tab. Every library song gets a "Chords of <song>" pack. Deviation: no inversion level (DESIGN 4.4 level 2). Emulator: 5/5 chords by injected audio in a session.
- P10 Perform mode: done 2026-10-07. engine/PerformScore.kt (good ±150 / ok ±300 / miss, bias, longest streak; mic latency = Strike.delayMs moved back), Transport Mode.PERFORM with a 2 s lead-in, recap dialog, best score saved for runs from the top. Emulator: Twinkle right hand by injected audio 42/42 good (bias -56 ms); with two notes left out 40/42, 95%, streak 22.
- Learn course (2026-10-07): engine/Course.kt holds 27 lessons in 4 levels (Basics, Beginner, Intermediate, Advanced) as data: text plus an exercise in token notation (C4:1 r:1 C4+E4+G4:2) or a library song. Exercises play in the player; wait-mode ones finish at the end, Perform ones at their pass mark (Prefs lesson:<id>). Learn is a bottom-bar tab; the chord SRS tab is now called Daily. Debug: --es screen learn, --es lesson <id>.
- Guidance batch (2026-10-07, emulator only; Roy's phone not reachable). 120 JVM tests, lint 0 errors.
  1. Voice: audio/Voice.kt (platform TextToSpeech, lazy, released in onDestroy; Prefs voice, Settings > Voice). While the mic listens without headphones, lines wait in engine/SpeechQueue (bounded, 30 s expiry) and are spoken when MicInput stops (onStopped); the player's mic waits for Voice.holdsMic. Manifest needs the TTS_SERVICE <queries>. Evidence: "voice: held while the mic listens" then "voice: mic stopped, speaking 1 held line(s)" with an injected mic; voice off logs "voice: (off)". SpeechQueueTest.
  2. Step lessons: engine/Course.kt lessons are 3 to 5 steps (Read, Listen, Play, FromMemory, Perform); song lessons hear and try the opening phrase (written in token notation) and end on "Open the song". ui/LessonScreen.kt embeds PlayerScreen(embedded = Embedded(...)): no orientation lock, one row (play/pause, fixed hand and mode, mic), labels hidden from memory; a step starts itself once the voice finishes; the mic listens only while the step runs. Evidence: fingers-right walked Listen -> Play (injected mic, 9/9) -> FromMemory (touch) -> "lesson fingers-right done"; beat Perform failed at 0% and stayed, passed at 100% with injection. CourseTest. Deviation: the embedded row also has the mic toggle (otherwise lessons could not turn the mic on).
  3. Feedback: engine/Feedback.kt (RunLog in Transport, Report, feedbackLine, spokenNote). Evidence: touch F for F# x3 -> "You missed F sharp three times. Try that bar slowly."; Perform early -> "A little rushed: you were 143 ms early on average." (spoken as milliseconds). FeedbackTest. Limit: the mic matcher cannot name a wrong note (MicEvent.Wrong has no pitch), so only touch and MIDI mistakes are named.
  4. Chord games: engine/ChordGames.kt + ui/ChordGamesScreen.kt, Chords > Play (first tab, now the default). Prompt and chord play with the mic off, then the mic listens. Evidence: Build it 9/10 by touch, "New best" saved (Prefs game:build:0); Hear it answered by injected mic (E minor, octave below); Major or minor right and wrong answers explained. ChordGamesTest.
  5. Metronome and backing: engine/Metronome.kt (+ clickSamples), audio/Clicks.kt (SoundPool, two synthesized WAVs in cache). Metronome pill on every song (Perform gets a one-bar count-in), Backing pill on prog- songs (right hand required, left root played by the app, one-bar count-in). Evidence: click accent every 4 beats at 72 and 100 bpm; no clicks while an injected mic listens. MetronomeTest.
  6. Tempo ramp: engine/TempoRamp.kt; Transport reports each loop pass (lastPass/passes). Speed button: 0.25x, 0.5x, 0.75x, 1x, Ramp. Evidence: Twinkle loop by touch 50 -> 60 -> 70%, held at 70% on passes with a wrong key, "Faster: 60 percent." spoken. TempoRampTest.
  7. Song chords: labelBarsAligned + ChordTrack (LessonStore.songChords, computed with the song packs). Chords pill (library songs with a pack, off by default) shows the bar chord top-left, next chord dimmed. Evidence: Minuet in G labels G, C, G, D7, Cmaj7 as it plays. LessonsTest.
  8. Practice stats: Prefs practice:<yyyy-MM-dd> seconds (60 days), engine/PracticeStats.kt; Songs header "This week: 42 min, 4 days in a row" (omitted at zero); Progress reset clears it. Evidence: 22 s played + seeded days -> 42 min, 4 days; reset removed the keys and the line. PracticeStatsTest.
  9. Two-anchor sync: engine/VideoSync.kt; "Last note" button once synced (Prefs anchor2:<song>:<video>); title "Synced" / "Synced, two points"; a rate outside 0.5x..2x is ignored. Window is at least 360 dp wide. Evidence: Twinkle video, last note at 36.12 s -> rate 1.0367, follower seek target 30.31 s instead of 29.50 s. VideoSyncTest.
  Also: Listen mode no longer mutes the sampler just because the mic toggle is on (the mic never listens in Listen).
- Feature batch (2026-10-08, emulators only: Pixel7_API37 emulator-5554, Fold_API37 emulator-5556; Roy's phone not reachable). 171 JVM tests, lint 0 errors, profile APK 23.8 MB.
  1. Lead-in and count-in: Transport.runFromMs/anchorMs/fresh/preview(). A fresh run (top or after a seek) starts 2 beats before its first group (Wait, Listen), 1 bar with the backing, 2 bars in Perform with clicks on every beat (metronome or not) and a "1 2 3 4" counter at the hit line; count-in keys are IGNORED and never graded; the timeline holds at the run start (shownMs). Before Play the first notes sit 0.75 x LOOKAHEAD above the line with "Press play". Evidence: TransportTest +5; Twinkle wait "lead-in ... from -1875 ms", held at 0 after ~1.9 s; Perform 8 clicks, beats 1..4 twice, counter screenshot.
  2. Feedback light: ui/HitLights.kt drawn by NoteLane in the draw phase (a clock ticks only while a light lives). Correct note: flash up its column (hand colour, white core); wrong: soft orange-red glow along the hit line (WrongGlow). No green keys, no red border. Settings > Falling notes > Feedback light (default on; off = old flashes). Evidence: touch hit/wrong screenshots with --ef lightSlow 12-15; injected mic run logs "light hit" per note; toggle off logs "redFlash" with the red border back (the border was removed later; off now flashes the keys).
  3. Trouble spots: engine/TroubleSpots.kt (+TroubleLog in Transport, PerformScore onMiss). Wait: seconds held past 1.2 s plus 1.5 s per wrong key; Perform: misses. Recap and a new wait-mode "Played through" sheet show "Hardest bars: 3, 5" with "Loop bar N" (A-B loop, wait, 50%, lead-in); Prefs trouble:<id>; library row "Work on bar 3". Evidence: TroubleSpotsTest; Twinkle by touch with 2 wrong keys in bar 3 and a 4 s hold in bar 5 -> "bar 3, bar 5"; Loop bar 3 -> loop 4800..7200 at 0.5x.
  4. Practice today: engine/DailySession.kt planner (up to 6 chords from the Daily queue, next lesson, worst bar looped 2 min or the Continue song in wait mode; "About 10 min" rounded to 5). Panel above a Continue row on Songs; one-line interstitial "Next: chords" (spoken) with Skip and End for today; summary row "Done today: ... N min." Chord time added to practice minutes; a song or loop part counts after 60 s; nothing done writes no summary. Evidence: DailySessionTest; --ez daily true walked chords (1 answered by touch), lesson, bar 11 loop that ended itself at 120 s; song part -> "Done today: Minuet in G. 1 min."
  5. Hear my run: engine/RunRecording.kt (RunRecorder, JSON via engine/MiniJson.kt), data/RunStore.kt files/runs/<id>.json, ui/RunReplay.kt (sampler at the run's speed, song dimmed, played notes thin and bright). Button in the recap and the wait-mode sheet. Evidence: RunRecordingTest; Perform by touch -> "run saved twinkle: 11 notes", replay screenshot. Wait-mode notes are timed at the hold point, so drift shows mainly in Perform runs.
  6. Smart speed: engine/SmartSpeed.kt. Speed button: 0.25x, 0.5x, 0.75x, 1x, Ramp, Auto. Auto = song time over real time of the last Wait or Perform run (holds count, lead-in not; the same ratio as notes per minute played against the song's), +5 points on each day with 85%+ (Perform accuracy, or groups against wrong keys), Prefs auto:<id>. Evidence: SmartSpeedTest; slow wait run "managed 56% ... accuracy 100% -> 61%", button "Auto 61%".
  7. Hands apart: Prefs hands:<id> (hands each song was played through with), handsTip(); one line above the lane on two-hand library songs: right hand first, then left, then "Hands together"; dismissable per song and stage (handsTip:<id>). Evidence: HandsTipTest; Ode to Joy screenshot, "Right hand" set hands=RIGHT.
  8. Rhythm level (6 lessons, after Beginner): Read, Listen, Perform on C4 alone (count-in, 80%), Perform as a tune. Beat lines (Settings > Falling notes, off by default, forced on by Exercise.beatLines). Evidence: CourseTest (one-key eighths 11/11, misses counted); rhythm-eighths step 3 by injected mic 11/11 good, passed.
  9. Keys level (G, F, D, B flat, E minor, D minor): scale (book fingering via Song.fingering), I IV V chords, scale from memory, 4-bar tune Perform. Song.preferFlats from a 0x59 key signature or the lesson; lane "Bb", voice "B flat" (spokenNote/feedbackLine flats). Evidence: NoteNamingTest; key-f scale by injected mic; key-bb screenshot (Bb, finger 4).
  10. Left-hand patterns (4 lessons appended to Intermediate): waltz bass, root-fifth-octave, octaves, broken tenths. Evidence: CourseTest; lh-waltz left hand alone by injected mic, clean.
  11. Technique level (last): five-finger C, G, F, D, A; Hanon 1 (4 bars); contrary-motion C scale. StepKind.RAMP: Perform from 50%, +10 per pass at 90%+, replays itself, done at 100%. Evidence: CourseTest (caught an octave-wrap bug); five-c first pass 100% -> "Faster: 60 percent", replayed at 60%. The full climb to 100% was not run on the emulator.
  12. Pedal and dynamics (MIDI only): MidiParser control changes, MidiDevices.pedal (CC 64). "The sustain pedal" (PedalGrader: a fresh press within 300 ms of each chord, down at its middle, 80%; strip under the keys) and "Soft and loud" (DynamicsGrader: under 50 then over 90, per note). No keyboard: an explanation and "Skip (needs MIDI)". Evidence: PedalDynamicsTest; skip path; pretend keyboard (--es midi) pedal 100% passed, soft and loud 80% passed. Not tried with real hardware.
  13. Ear games (Chords > Play): engine/EarGames.kt (EarGame interface; ChordGame implements it), Intervals (3 levels) and Play it back (C, G, D positions; 3 then 5 notes; a wrong note restarts; 2 failed tries show the notes). Bests game:int:<l>, game:back:<l>. Evidence: EarGamesTest; both played by touch.
  14. Sight-read (a row in Learn, not a game: it needs the lane and player that Learn embeds): engine/SightReading.kt (seeded, I IV V I tones, steps and thirds; level 2 eighths and a bass, in C, G or F), wait mode with names hidden, score seconds plus 2 per wrong note, best per level (sight:<l>). Evidence: SightReadingTest (600 pieces in key, in range, whole bars, fingered); seeded level 1 by touch: 17 s, 1 wrong, new best.
  15. Songs: 6 of the requested tunes (Scarborough Fair, Auld Lang Syne, Silent Night, Jingle Bells, When the Saints, Oh! Susanna) plus Brahms' Lullaby and Frere Jacques in place of Danny Boy, House of the Rising Sun and Shenandoah, whose melodies could not be written note-accurately from memory. gen_songs.py takes ids. All written from memory and checked by bar count and parsing only: Roy, check them by ear. LibraryContentTest: 23 bundled.
  16. Easy versions: Für Elise (easy), Minuet in G (easy), Greensleeves (easy); index.json pairWith both ways, shared videos; rows show "Easy version" or "Full version". Evidence: LibraryContentTest pair check; the link opened minuet-g.
  17. Reminder: Settings > Reminder (switch, TimePicker dialog); POST_NOTIFICATIONS asked on switch-on; reminder/Reminder.kt sets one setAndAllowWhileIdle alarm (no exact-alarm permission), the receiver posts and reschedules, boot and app start reschedule. Evidence: ReminderPlanTest; set 2 minutes ahead -> posted at 00:45:17, shade screenshot, cmd notification list.
  18. Transpose: three-dot "More options" at the end of the bar's second row (-6..+6, "Back to the written key"); Song.transposed() moves everything; chord names relabelled (flats in flat keys); Prefs transpose:<id>. Evidence: TransportTest transposed song; Minuet up 1 shows Ab, Db, Eb and chord "Ab". Fixed a crash on the way (the keyboard kept a stale layout when the range changed).
  19. Export and import progress: Settings > Progress; engine/ProgressBackup.kt (typed values, refuses foreign files), data/ProgressFiles.kt (SAF, replace, recreate). Evidence: ProgressBackupTest; exported 1157 bytes to Downloads and imported it back after the confirm.
  20. Polish pass (both emulators, light and dark, uiautomator label check): key labels kept inside edge keys, mic setup switches labelled, ellipses removed, "Sus and dim", Back from a game or a Daily session, Progress section order.
- TODO: curate videos for the 8 new songs (2026-10-08 batch, two oEmbed-checked tutorials each: Scarborough Fair, Auld Lang Syne, Silent Night, Jingle Bells, When the Saints, Oh! Susanna, Brahms' Lullaby, Frere Jacques). They have "videos": [] in index.json; LibraryContentTest.TO_CURATE allows that until each gets two oEmbed-checked tutorials.
- Personal MIDI files (Alicia, the Clair Obscur medley and its 18 parts) live in OneDrive piano-app/personal-midi, never in the repo; scripts\add-user-song.ps1 installs them (Alicia: -Slot alicia).
- Debug extras (guidance batch): --es lesson <id> [--ei step <n>] [--es inject ...] (inject feeds the first step opened; the mic starts when the step plays, about 0.4 s later, so Perform injections start near ~1600), --es screen chords --es game build|hear|mm [--ei level n] [--es inject ...] (seeded when injecting), --es tab play|daily|dictionary|practice|progressions, --es say "<text>".
- Debug extras (2026-10-08): --ef lightSlow <n> (stretch the hit-line lights for screenshots), --ez daily true (start Practice today), --es screen sight [--ei level 1|2] [--es inject ...] (seed 1 when injecting), --es lesson <id> --es midi "8150:p1,12010:p0,2100:60/40" (a pretend MIDI keyboard into the first step: ms after Play, p1/p0 pedal, key/velocity; commas, adb splits on spaces), --es screen chords --es game int|back [--ei level n].
- Injection timing since the count-in: a Perform run from the top starts 2 bars before its first note (Twinkle at 100 bpm: 4800 ms); Wait and Listen start from the preview, about 1.9 s before. In lessons the mic starts about 0.4 s after Play, so a Perform step's first note is at 2 bars minus 400 ms (rhythm-eighths at 66 bpm: ~6870). For library songs the debug play() starts with the injection, but emulator start-up jank can shift that by seconds; seek near the end (--el seek) for quick recap checks.
- Debug extras added: --es mode perform, --ez tabletop true, --es screen settings, --es tab lessons|dictionary|practice|progressions, inject rests and start time: synth:60,r,62@600~2000.
- Build types: debug (all debug tools), profile (release-optimized, debug-signed: .\gradlew.bat assembleProfile, then adb install -r app\build\outputs\apk\profile\app-profile.apk) for CPU/frame measurements. Debug builds run ~2x slower.
- APKs are arm64-v8a only (2026-10-20, audit-arobust; app/build.gradle.kts abiFilters): the Fold's ABI. The x86_64 emulators (Pixel7_API37, Fold_API37) run them through their ARM translation (ro.product.cpu.abilist x86_64,arm64-v8a); Kotlin runs natively, and the only native code, sherpa-onnx, loads only with the Kokoro model installed. Debug APK 147 -> 116 MB. A Play release goes out as an App Bundle (docs/publishing.md).
- Mic session (Roy, phone on the music stand, MIDI connected, debug build): home -> Microphone setup -> Allow microphone -> for each mic (Bottom, Back) record: Right-hand scale, Left-hand scale, Chords, Für Elise opening, 30 s of silence (tap the label, play, tap Stop). Then: .\scripts\pull-fixtures.ps1 ; .\gradlew.bat testDebugUnitTest --tests *FixtureTest*
- Live mic check: home -> "Mic check: C major scale" (mic on, wait mode, MIDI = judge). Then: adb logcat -d -s SharpEars:D > out\miccheck.log ; python scripts\miccheck.py out\miccheck.log
- Debug injection: --es song fur-elise --es mode wait --es hands right --es inject 'synth:76,75,76@700' (or a WAV path on the device, 48 kHz PCM16 mono).
- Input path: Keyboard (touch), MidiDevices.events and MicInput.events (SharedFlow, emitted on a binder thread, collected on main) -> PlayerScreen.keyStruck -> Transport.noteInput. P6 (mic) feeds the same keyStruck.

## 2.0 revamp (integrated 2026-10-13, branch `integration`; see REVAMP.md)
All six teams' work merged and wired (Theory last). Emulator only (emulator-5556); not on Roy's phone yet. 361 JVM tests, lint 0 errors.
- Tabs: Songs, Learn, Practice, Chords, You (HomeShell, rail when 600 dp or wider). Settings is a pushed screen
  (Screen.Settings) from the gear on You. Screen changes animate (ui/motion/Transitions.kt screenTransitions: curtain into
  and out of the player, forward/back by depth); AnimatedContent keys on the screen class only, HomeShell cross-fades tabs.
- Progress (Team B): data/ProgressStore.kt (prefs file "profile") made in MainActivity, catchUp() once at start, provided
  as ui/profile/LocalProgress. Events are recorded at the call sites in ui/profile/INTEGRATION.md (practice flushes, song
  runs, lesson steps and lessons, chord rounds and games, ear rounds/games/workout as "ear:<kind>" / "ear:workout",
  Practice today, sight-reading, first mic, import, scales/warm-ups/metronome/tuner). ProgressOverlays (level-up, toasts)
  sit on the root but never on the stage: a level-up earned mid-song waits until the player closes, and one earned with a
  Celebration waits until it closes (celebrationsShowing in ui/Celebrate.kt, ProgressOverlays holdLevelUp). Lesson, chord
  game, ear game, workout and theory celebrations show +XP and the level bar (xpBarFor in LocalProgress.kt).
- Onboarding (ui/onboarding): first run only; anyone with XP after catchUp() counts as onboarded. Ends in the suggested lesson.
- Practice tab (Team C, data/PracticeStore.kt "practice"): scales, arpeggios, warm-ups open in the full player, wait mode,
  at the exercise tempo (id "practice-" + title.hashCode()); metronome; tuner (needs the mic).
- Learn: (2.18.3: four tabs, Road | Theory | Ear training | Sight reading, see "2.18.3 Learn tabs" below; before it:) the
  course path (70 lessons, 10 levels, Team F) with three rows above it: Theory (Team A, TheoryCard, one
  TheoryStore "theory" in MainActivity shared with Screen.Theory/TheoryScreen; lessons record TheoryLesson, units
  TheoryUnit, a lesson's seconds count as practice), Ear training (Team D, Screen.EarTraining, data/EarStore.kt "ear")
  and Sight-read. The theory stage panel is sized by the lesson's scenes (Explainer stageRatio), centred on tall phones.
- Player (Team E): ghost hand over the keys (Prefs.ghostHand, Settings > Falling notes; hidden when labels are), Perform
  grades on the lights, combo counter following the Perform streak, haptics on touch keys (Prefs.haptics, Settings > Sound).
- Home: goal line ("3 of 10 min today") over the weekly line, streak-aware greeting, the pup answers taps and dozes after 30 s.
- Settings > Reset progress also clears EarStore, PracticeStore and TheoryStore; XP and achievements stay. Export/import carries
  progress, mastery, mic, profile, ear, practice, theory.
- Debug routes (debug builds): --es screen practice [--es tab scales|arpeggios|warmups|metronome|tuner],
  --es screen ear [--es game rhythm|melody|pitch|degree|prog --ei level 0-2 | --ez workout true], --es screen profile,
  --es screen onboarding, --es screen settings (now a pushed screen over You), --es screen motion [--es demo celebrate|cheer|pup|keys],
  --es screen theory [--es theory <lesson id> [--ei scene n | --es part quiz [--ei question n] | --es part done|unit]].
- Voice lines: engine/SpokenCatalog.kt also lists the theory scene lines, quiz prompts and explanations (as the voice reads
  them, engine/theory spokenTheory: "4/4" said "4 4", sharps and flats by name), the cheers (CHEER_TITLES) and the ear
  training lines with fixed words (prompts, note, step and progression answers, melody prompts per key and length).
  1789 lines; 844 recorded in Kokoro speaker 3 on 2026-10-13. After changing spoken copy: gradlew :app:testDebugUnitTest
  --tests "*SpokenCatalogTest*" --rerun, then python -I scripts\render_voice.py --check (what a run would record and delete), then
  C:\dev\voice-tools\venv\Scripts\python -I scripts\render_voice.py.
- Jank (emulator-5556, 10 s twinkle wait run with injected mic): 76 to 87% janky, p50 61 ms, but a still Learn screen and the
  motion demo measured the same that afternoon (two emulators on one host, the composer at 65% CPU), so it says nothing
  about the player. Measure on the Fold with the profile build before release.
- Practice redesign (2026-10-14, branch practice-redesign, emulator-5554 only): Scales and Arpeggios one screen (toggle), round key picker with practised counts, one row of type pills, a dark keyboard panel drawn for the screen (ui/practice/ScaleKeyboard.kt: flat keys, real black-key offsets, hand-colour wash, finger numbers on every lit key, left row above right, glow and a gliding finger dot during Play it, Loop), the pup's key line from engine/practice/KeyLines.kt, drag-to-change bpm, stat tiles with a 12-key ring, a nudge bar after the demo. Warm-ups: 5/10/15 pills, level segments, routine panel with animated mini keyboards (RoutinePreview.kt). Metronome: huge drag number in a ring of beat dots, round Tap, trainer and mute under More. Tuner: arc gauge with glowing needle, pup and Allow when the mic is off.
- Ear and chords redesign (2026-10-14, branch fix-ear-chords, emulator-5558 only, from docs/DESIGN-AUDIT.md): guessing games never light the answer while it plays (KeysPlay playSteps lights only melody memory and a key's intro; the pup's headphones ripple pings per sound instead); both hubs are grids of game cards (ui/ear/GameCards.kt: animated picture or mini keyboard, stars per level at 7 of 10, best ring, round Play, a sheet with the how-to and level) with the daily workout as a hero panel; chord games use the ear GameHeader, a green burst and cheer bar per round and neutral miss lines (no red border); the progressions game has beat slots across the top and big answer cards (ui/ear/ProgressionParts.kt, also melody dots); Chords > Dictionary pins the chord in the Practice tab's ScaleKeyboard panel with key and quality strips; Chords > Progressions are chord tiles that light as they play.
- Songs, recap, path, between parts (2026-10-14, branch fix-songs-player, emulator-5554 only): song rows lead with a falling-notes tile drawn from the file's opening (engine/SongArt, parsed once off the main thread in ui/SongTiles.kt), stars, length and a best-score ring; a song run ends on ui/RunRecap.kt (pup by result, accuracy ring, stat chips, +XP and level bar, coaching line from engine/RunWords, Loop bar and Hear my run as secondary); Learn stops show their title and a kind icon (engine/LessonKind); the Practice today interstitial is centred with the pup's quoted line (engine/SessionWords), part chips and a Go ring that still auto-advances. Open: MainActivity's Interstitial call needs parts = s.plan.parts, index = s.index, done = s.done for the chips.
- Open: skipped ear rounds still earn the 5 XP of a round (Team D reports every round); onboarding and the pup's tap lines
  are shown, not spoken, so they are not in the voice catalog.
- Painted hand (2026-10-17, branch painted-hand, emulator-5556 only): the owner's Gemini hand frames (art/hand, README there)
  cut by scripts/cut_hand.py to res/drawable-nodpi/hand_*.webp plus ui/motion/HandAnchors.kt (hand-measured nail centres);
  presses for fingers 2 and 4 are made from the resting frame; the left hand rests on right 3 mirrored. ui/motion/PaintedHand.kt
  (HandPose, drawPaintedHand, handTip, PaintedHand with spring and cross-fade) draws it in the HandShape and FingerNumbers
  scenes and the player's ghost hand (60%, drawn hand as fallback); Posture and Pedal use the soft realistic figure and foot
  (ui/theory/SoftFigure.kt, from art-styles). Practice tab keeps its dot only (the hand muddied the lit keys).

## 2.0.1 engaging lessons (2026-10-14, branch `engaging-lessons`)
Roy: "I don't like areas that have just text." Every Learn reading step is now a short animated explainer, like Theory.
- Model: Step.scenes (engine/theory Scene); read(scene(...), ...) builds a READ step, text = the captions joined (kept for
  the voice catalog and TalkBack). Builders in engine/LessonScenes.kt. 85 read steps in 70 lessons, 2 to 4 scenes each
  (232 scenes): FingerNumbers 52, SongMap 31, Phrase 30, Keys 29, Dynamics 22, Rhythm 17, Chord 13, Lane 10, Pedal 8,
  Articulation 5, Staff 4, Interval 3, Posture 2, HandShape 2, Midi 2, ValueTree 1, Pop 1 (repertoire lessons preview their
  phrase; Technique 2 uses Articulation, Dynamics and Pedal).
- New visuals (engine/theory/Theory.kt, drawn in ui/theory/LessonScenes.kt, pure functions of the clock): Posture, HandShape,
  FingerNumbers (FingerStep presses, spread for stretches; the hand glides, thumb under), Pedal (late = blur), Dynamics,
  Articulation, Phrase (token notation, grand staff + keys, passes per hand, look-ahead), Lane, SongMap (loop, speed), Midi.
- Player: Explainer.kt is shared (rememberScenePlayback, SceneStage, SceneBar, SceneControls, ScenePreview). LessonScreen
  plays a read step's scenes (voice says each caption; Back/Pause/Watch again/Next through the scenes, then the steps).
  Exercise instructions are the pup's bubble.
- Sweep: MIDI-needed step (pup + MidiVisual), Chords progression item (progressionVisual playing), Today panel empty
  line, Chords all-caught-up, sight-read and mic intros, interstitial: all the pup's, not plain text.
- Debug: --es lesson <id> --ei step n --ei scene n; --es screen chords --es pack 06-progressions; --ez emptyToday true.
- Voice: SpokenCatalog adds every scene caption (spokenTheory(say)); 1989 lines. CourseScenesTest checks scenes, ranges
  and captions. emulator-5556 crashed in host GPU mode once on 2026-10-14: start it with -gpu swiftshader_indirect
  -crash-report-mode disabled.

## 2.1 family (FAMILY.md; stage 1 foundation done 2026-10-18, branch family-foundation, emulator-5558 only)
### 2.1.0 status (integrated 2026-10-18, branch `family`, versionCode 7; emulator-5558 Fold only, not on Roy's phone yet)
- Shipped and wired: profiles, picker, parent gate, family wall (latest sticker, crown of the day); a new kid lands in playground-1. Learn per profile (engine/CoursePath): a kid's Playground first, drawn as the pup's world (PlaceScene with lesson stops), big kids pointed at BIG_KID_LESSONS; a grown-up's Basics first and the Playground an "Extra" unit that is never their next lesson (Learn, Practice today, the new-kid open). Grown-up mode is offered once after Beginner (card on the kid's Learn, through the gate); a change of kind reopens the app as them.
- Kid skin everywhere: colour notes with animals (grown-ups: Settings > Falling notes > Colour notes), every white key labelled for kids, big keys fitted to the hand played, bites at Exercise.phraseEnd, stars on every recap, kid words, no numbers on home, Learn, Practice today (lesson + whole song, no chords or loops), recaps or celebrations, no level-up screens; goodbye after a lesson, a song or a Practice today part at the goal, then lessons sleep; paw calendar on You.
- For everyone: wrong keys yellow/red from touch, MIDI and mic (MicInput.wrongFlash on by default, painting resumes for a new player), hint escalation, octave hint, noise sheet; juice on every note (Juice.onStrike with the sampler's sound rule, treat jar crumbs); sticker drops, egg and "one more" on lesson finishes and song recaps; Send to someone; Duet pill in the full player (2+ profiles, library songs, partner credited); Pup's quest under Practice today; Play row (Jam, Pup says, Clap along; first on a kid's home); You: world card and Screen.World (World, Album, Dress up, Records).
- Hooks: LocalWorld and LocalPupOutfit from MainActivity; Modifier.wakesPup on the root; one MicInput.rawFrames fan-out (Jam, Clap along, Playground stages), one ClapCounter (engine/playground), one colour table (engine/skin); PlayerScreen(onWrongKey, anyOfLessons, PlayerStart.duet); LessonScreen(onDone returns the Reward, next, onSongs, onJam); RunRecap(songTitle, run, nextDrop, say); QuietWrongKeys on chord and ear screens; quest events SongFinished (PlayerScreen), LessonDone, ChordReviewed, LoopDone, PupCopied (MainActivity).
- Tuned on synthetic audio only (no room or kid has played them): ClapCounter, PitchHeight (high and low, key hunts), SoftLoud thresholds, the Jam's ChordEar, the kid +3 dB mic offset. Tuned on Roy's recordings: wrong-key detection and the noise watchdog (FixtureTest session-155837 33/33, 0 false strikes, 0 would-be wrong flashes), the overtone-credit fix (724032d).
- Voice: 2315 catalog lines, all recorded (Kokoro speaker 3; 318 kid lines at 0.85). Lines with a name are made on the phone (the emulator falls back to the platform TTS).
- Jank (emulator-5558, debug build, swiftshader; relative only): World tab 60 frames in 10 s, p50 200 ms before the scene bitmap fix, about 280 frames, p50 57 ms after (album 53 ms); player in Listen p50 65 ms; kid Learn map p50 57 ms. Measure on the Fold with the profile build before release.
- Debug routes, one `--es screen` switch: world [--es tab world|album|dress|records], jam|pupsays|clap [--es hint "<line>"], worlddemo --es part ... (a demo world, ui/world/WorldDemo.kt), skin --es view ..., motion, plus learn, you, settings, practice, ear, theory, sight, chords; `--es profile <id>` with any of them; Playground stages through `--es lesson playground-N [--ei step n] [--es inject synth:...|claps:...|dyn:...]`. The old play and playground demo routes (PlayDemo, PlaygroundPreview) are gone; the teams' INTEGRATION.md files still describe them.
- Tests: 672 JVM tests, lint 0 errors (26 warnings, mostly UseKtx in older stores). Emulator walk-through screenshots in app/build/screens/int-*.png (not committed).
- Profiles: data/Profiles.kt ("profiles" file, rules in engine/family/Roster.kt: up to 8, owner "Roy" id "owner" keeps the plain progress files), picker on launch with 2+ profiles, Songs shows the family wall, Settings > Family adds, renames, deletes (asks twice) and switches a kid to grown-up mode. A switch rebuilds the app for the new profile (MainActivity.openApp).
- Every ProgressFiles.NAMES file but "mic" is per profile (ProgressFiles.fileFor: "progress.p3"); backup carries all profiles and the roster. Parent gate (hold the pup 3 s, then a sum) guards Settings and Mic setup for kids, profile management and the report token for everyone; open 10 min. How to use all of it: ui/family/INTEGRATION.md.
- Detector (stage 2, branch family-detector, JVM and Roy's recordings only, no device): MicEvent.Wrong names the key (midi, nearest expected, distance; slip within 2 = yellow) and fires only on a confident piano strike checked at two moments; other unexplained jumps go to NoteMatcher.noise. Would-be wrong flashes: session-155837 57 -> 0 (still 33/33, 0 false strikes), 160604 119 -> 0, the no-truth room sessions 134..176 -> 0..10. So wrong keys show by default now (MicInput.wrongFlash true); the room-noise watchdog (engine/hints/NoiseWatch, ui/hints/NoiseSheet) offers once per session to stop painting them.
- Hints in wait mode (engine/hints/HintPlan, profile hintSeconds 6/12/18 or 4/8/12): key glow, painted hand points, app plays it with the mic deaf ("Your turn."); octave hint (engine/hints/OctaveHint from NoteMatcher.candidates, fires 2.0 s after Roy's A5-for-A4 in the together-4 clip); MicInput.forProfile(kid, micOffsetDb) (+3 dB kids, room margin floor 7.5 dB) and profile=kid|adult on every saved report; MicInput.rawFrames for the clap counter. Wiring left for the integrator: ui/hints/INTEGRATION.md.
- Play corner (stage 2, branch family-play, JVM only; wired in 2.1.0): Jam, Pup says (1 to 3 players, turns gated in engine/play/PupSays.kt), Clap along (60/90/120 bpm, own ClapCounter), Send to someone (run replayed with the piano samples to a WAV plus a Canvas card, via `Share.files`), Pup's quest (3 daily tasks per profile in data/PlayStore.kt, file "play"), Duet (full credit to both). Wiring, events and decisions: ui/play/INTEGRATION.md.
- The note matcher does not transcribe: the Jam listens to C4 to C5 plus every C from C2 to C6 (16 keys, one per group; 37 keys cost about 34% of a desktop core), and engine/play/ChordEar.kt finds a chord's other notes in the raw audio around each heard onset. 502 JVM tests.
- Skin (stage 2, branch family-skin, emulator-5558): Boomwhacker colour notes on the lane and keys (Profile.colourNotes; black keys striped in their neighbours' colours, animals for pre-readers), wrong keys lit yellow (2 semitones or less) or red with a shake via ui/skin/WrongFlash, stars on every recap (no numbers for kids), kid bites and one button in LessonScreen, the goodbye at a kid's daily goal and the paw card. Rules in engine/skin (JVM tests, 480 total); wiring left for the integrator in ui/skin/INTEGRATION.md (PlayerScreen feed, wrongFlash default on, big keys, phraseEnd, Settings switch).
- Debug: --es screen skin --es view lane|wrong|recap|goodbye|asleep|paws|bite [--ez kid --ez reader --es tone --ef slow --ei stars --es lesson]. The emulators share one host: under load swiftshader frames crawl and the system shows "isn't responding"; tap Wait.
- World (stage 2, branch family-world, emulator-5556 only; wired in 2.1.0, see ui/world/INTEGRATION.md): the living pup (ui/Pup.kt: 31 poses, cross-fades, idle acts after 10 s, asleep at 60 s, PupController react/mood, hops with every note via ui/motion/Juice.kt), sticker drops with rarities and the rare floor, the mystery egg, album, dog house stages, scenes with anchors for the Playground path, treat jar, records shelf, dress-up, drop reveal and "one more" (ui/world, rules in engine/world, per-profile data/WorldStore.kt "world"). 490 JVM tests.
- World art and sound are generated: scripts/gen_stickers.py (30 placeholder stickers; Gemini art replaces them under the same names), scripts/gen_jingles.py (res/raw). Debug: --es screen worlddemo --es part album|world|map|screen|card|jar|egg|dress|reveal|shelf|idle|onemore [--ei stage 1-3] [--es theme light|dark].
- Pup's Playground (stage 2 playground team, branch family-playground, emulator-5554 only): engine/playground/Playground.kt is the unit "playground", first in COURSE (now lazy), 12 game lessons in the Scene/Exercise model, places, CONCERT_SONGS, CONCERT_PASS 60. Exercise notation has any-of groups ("C#4|D#4:2", "C6|C#4..C8:2"; OnsetGroup.anyOf, Transport.listenGroups/hintKeys, mic set capped at 12 keys) and Exercise.phraseEnd + bite() for kid bites. Android-free ClapCounter, PitchHeight (onset + YIN, no expected keys) and SoftLoud, all on PianoSynth/synthetic audio in JVM tests (489 tests, 444 before).
- Playground stages (ui/playground: the pup flying with pitch, the dog-house and fence hunt, the drum and claps, the sleeping pup, the concert) hook in through Step.game and PlaygroundStage; LessonScreen wiring, mic notes and matcher findings for the detector team: ui/playground/INTEGRATION.md. Debug: --es lesson playground-N [--ei step n] [--ei scene n] [--es inject synth:...|claps:400,1150|dyn:60/-20,60/-8@1600~1500].

### 2.1.1 fixes (2026-10-18, branch `fixes-2.1.1`, versionCode 8; emulator-5558 Fold only, not on Roy's phone yet)
From Roy's first go with the kids: in Pup's Playground level 2 "sometimes playing the notes doesn't lead to anything",
and the Jam's chord confetti came with no sound and no words.
- Stages hear through the note matcher (ui/playground rememberStage, engine/playground StageEar.kt): StageKeys per
  stage (high and low: C2 E2 G2 C3 E3 G3 + C5 E5 G5 C6 E6 G6; dog houses C#4 D#4 C#5 D#5; fences F#4 G#4 A#4 F#5 G#5
  A#5; Cs C2 to C6; soft and loud A3 to G4 with C#4 D#4), each its own group, `NoteMatcher.strictKeys` on. A key
  outside the set is named by the wrong-key search (a dog house in another octave counts; a white key gets "That one's
  white. Try the black ones here." with the place glowing); the pitch tracker only adds a sure guess. The hunts show
  the two octaves from middle C. The exercise any-of groups name the same keys.
- Strict keys (NoteMatcher, off for the player): an accepted strike must show its two lowest partials (10% of the
  rise), have no fresh lower note whose 4th to 9th partial it is (all of that note's first partials rising, 25%,
  probed only at accept time), take no single-partial slack, and carry the sound (within 12 dB of its window's
  loudest hop); the wrong-key search gets the same checks. PianoSynth, every key at two levels against each stage set
  and the Jam (1056 cases): 104 credited a key that was not struck before, 0 now; Roy's scale through each stage: every C, D#4 and soft-loud key heard,
  0 keys found that were not it, 0 wrong-side highs and lows; FixtureTest strict: 33/33, 0 false strikes.
- I heard you: every sound shows within a frame (StageFx: a ring at the key heard or guessed, sky blue for a sound
  with no key, gold for a find, yellow or red for a wrong piano key against the round's keys; the pup's ears flick;
  "I heard you!" for a sound with no key). The player and lessons make every pup hop for a sound with no key
  (Juice.onHeard).
- No dead ends: RoundCoach (demo, listen, three tries or 7 s quiet stretches, then "Good try, let's keep going" and a
  small star); the drum shows a bar first and asks again by itself (ClapTries); the concert plays the song's start
  first; a Playground lesson's wait mode lets a group go after three tries (PlayerScreen letGo, 9 s stretches: about
  27 s per note with nothing played) and a Perform step after its third failed try (StepRetry). PlaygroundFlowTest walks
  all twelve lessons to the end with a silent kid and with one who plays only wrong keys (1 to 10 min of simulated
  time each).
- Voice: Voice.speakOverMic says call-outs between rounds and over a demo while the mic is deaf (MicInput
  deafWhileSpeaking, 300 ms tail, 8 s cut-off), without stopping the mic; a line that cannot start now is dropped.
  23 new kid lines (2338 recorded).
- Sounds: stage_pop, stage_ding, jam_whoosh (scripts/gen_jingles.py, shaped noise, bands wider than a semitone);
  StageSoundsTest: no strike and no wrong key at 0, -12 and -24 dB with every key expected (strict) and with each
  stage's and the Jam's set.
- Jam: captions for every event (JamWords: "C!", "the red cat key" before reading, "Two notes together!", "Three notes!
  A chord!", "Up the rainbow!") big over the pup for about a second, said to a kid when they pause; two notes pop, a
  chord and a rainbow whoosh; only confirmed notes (matcher strikes, touch, MIDI) make two-together, a chord or a run,
  the chord ear and named keys only burst; strict keys; the pup's ear pulses by "Listening"; "Play any key" for the
  first ten seconds.
- Clips for tuning: a stage with 3+ sounds and no key for 8 s saves its stretch (StageClipWatch), the Jam one 20 s clip
  a session at 10+ sounds (JamClipWatch); both via MicInput.saveStall (files/stalls, 250 MB cap, the Reporter), reports
  carry stage/lesson and profile=kid|adult, never a name.
- Debug: `--ef fxSlow n` (stretch rings, call-outs, captions), `--es screen jam --es midi "6000:60/90,6000:67/90"` (a
  pretend keyboard into the Jam). Screenshots: app/build/screens/fix-*.png (not committed).
- Tests: 702 JVM (672 before), lint 0 errors (25 warnings, all older).
- Still unproven on real audio: strict keys on more than Roy's one scale recording with MIDI truth (no black keys or
  bass in it, no kid, no room with several kids); the deaf windows (a line said over the mic costs the kid about 1 to
  1.5 s of listening, measured on the emulator); the 7 s and 9 s quiet stretches; the noise-onset threshold for "I
  heard you" in a loud room (talking makes the pup's ears twitch); the pitch tracker's 0.9 clarity gate; the drum and
  soft-and-loud thresholds (still synthetic only); the Jam's chords from the mic (on PianoSynth the matcher confirms 1
  of a C-E-G chord, so mic chords will mostly show as keys bursting, not confetti); the sounds' pitchlessness through
  the Fold's speaker and mic. The clips Roy's next session saves are meant for exactly this.

## 2.2 pages: the pond and the concert hall (2026-10-18, branch `pages`, emulator-5554 only; version not bumped)
The kids' path: the garden's twelve, then the pond's twelve, then the concert hall's twelve, then the big kids' road
(Basics). Built alongside the kid home (branch kidhome: the world map, stars on stones, the finale); merge notes in
ui/playground/INTEGRATION.md, "2.2".
- Contract: engine/playground/Pages.kt `PLAYGROUND_PAGES` (garden, pond `POND_ID` "playground-pond" `pond-1..12`,
  hall `HALL_ID` "playground-hall" `hall-1..12`), `PLAYGROUND_LEVELS`, `pageOf`, `isPlaygroundLesson`,
  `isPlaygroundLevel`. COURSE: garden, pond, hall, Basics... (106 lessons). CoursePath: kids walk all three pages then
  Basics; readers get the garden's short list, then the pond and the hall whole; grown-ups see all three as Extra units.
- Content: engine/playground/Pond.kt and Hall.kt, the garden's model (READ steps of one to three scenes, game steps,
  bites). Songs the course has are reused note for note and cut at their first phrase (Twinkle, Row, Old MacDonald,
  London Bridge, Ode to Joy, Lightly Row, Yankee Doodle, the Rhythm unit's bars, fingers-left, five-c, "together"); the
  shared phrases moved to engine/Exercises.kt. engine/playground/Concerts.kt: the shelf of nine songs (a start to warm
  up on, a version with the band at a kid's tempo, CONCERT_PASS), the pond's three, the recital (`Recital`, kept per
  profile in the "play" file, data/RecitalStore.kt), `concertPlan(lessonId, step, recital)`.
- Games: new `ECHO` (copy the pup: frogs on lily pads, spotlights in the hall), `CHORD` (C E G, the pup settles on
  it), `SOFT_LOUD_TUNE` (Ode's phrase usual, soft, loud, soft, graded per phrase), `SET_LIST` (pick three from the
  shelf, warm up on each); grown: `CLAP` (rhythms with ta, ti, ta-a and shh under the paws; pond and hall backdrops),
  `KEY_HUNT` (letters C to G, each round's letter said, badges with the letter or the animal), `CONCERT` (the plan:
  pond picks with frogs and ducks watching, the recital plays the kid's three with the collected animals).
- Hearing: StageRounds phrases (a phrase a round, notes as progress, a let go plays the rest), StageEar(chords),
  StageKeys.FIVE / letter(pc) / C_CHORD (one group), NoteJudge, ChordJudge, TuneLoudness. NoteMatcher strict keys skip
  a lower note of the key's own group (G4 under C4 in a chord): a simultaneous C E G on PianoSynth gave C and E only
  before. Every key at two levels against each new set, the chord rolled 0 to 150 ms, other chords and single keys
  never passing, Roy's scale (session-155837) through the letters and the C position: all as expected.
- Fixed in the garden: the "whole song" steps of Hot Cross Buns and Mary were cut back to the bite for kids.
- Voice: 239 new kid lines (2577 recorded). Lines: PlaygroundLines.PageLines.
- Tests: 730 JVM (702 before): PagesTest, PhraseGamesTest, PlaygroundChecks (the garden's checks on every page),
  PlaygroundFlowTest over all 36 lessons (silent and wrong-keys kids), StageHearingTest and StageSoundsTest on the new
  sets. Lint 0 errors. Time model: 104 to 181 s a lesson (the garden's 107 to 139). Screenshots of every new lesson's
  main stage or scene: app/build/screens/pages-pond-N.png, pages-hall-N.png (not committed).
- Still unproven: everything on a real piano and a kid (the emulator has no piano); the chord on a real piano (one
  group, strict); phrase copy timing (a kid playing a tune faster than the matcher's refractory); the soft and loud
  tune's per-phrase grade (synthetic only, like the garden's nap).
## 2.2 kid home (2026-10-18, branch `kidhome`, emulator-5558 Fold only; version not bumped, the integrator does)
Roy, after 2.1 with the kids: the kid experience was "all over the place" (the grown-up app with a skin). A kid now gets
one screen; grown-ups keep 2.1 unchanged. How it fits together and what to check after merging the pages branch:
ui/kid/INTEGRATION.md.
- One screen for kids (ui/kid/KidHome.kt, chosen in MainActivity's `Screen.Home` by `isKid`): the Playground's pages one
  under the other as their scenes, a stone per lesson on a winding trail, the pup standing on the next stone with "Let's
  go!" (tap him, the bubble or the stone), the egg and the jar in the garden, Pup's quest as a signpost he points at,
  the gate to the big kids' road at the end of the last scene. Three big buttons: Play (a sheet: Jam, Pup says, Clap
  along), Songs (only colour songs: easy, the app's own, white keys only; 19 of 39; big tiles, no stats), My stickers
  (album, dress-up, records, paws as pages). A small whistle top right asks the parent gate, then: who's playing,
  Settings, Microphone setup. Grown-up mode is still offered once after Beginner, at the top of the map.
- Stars on every stone: a lesson's stars from its graded steps (engine/kid/LessonStars over engine/skin/Stars; a step let
  go counts one), the best kept per profile (data/KidStore.kt, file "kid", in ProgressFiles.NAMES); a kid's lesson
  finish shows them over the drop. Stones ahead of the pup sleep ("This one first!"), skipped ones behind him stay open.
- The finale (ui/kid/Finale.kt, Certificate.kt): a page's last lesson finished the first time leads ("Hooray!") to
  night and fireworks, the pup bowing, "<Name> finished the garden!" said on the phone, the page's album page, a
  certificate sent through Share.files, and where the path goes on. The map then rolls to the next page's first stone;
  after the last page the pup says "You're ready for the big kids' road!", the road opens below the gate and Basics'
  first lesson is the next stone (kid skin as before). All from PLAYGROUND_PAGES (engine/kid/KidMap, Finale).
- Pages: CoursePath treats every page's level as the Playground (kids walk them in page order before Basics, grown-ups
  have them as extras); BIG_KID_LESSONS shortens only the pages it names. WorldAnchors.lesson(n)/stops follow the pages,
  twelve stops per scene in three winding rows (engine/world/Trail.kt; the pond's trail is a boardwalk); a lesson drops
  its page's place's sticker (Place.ofPlaygroundLesson is unused now).
- Goodbye on the kid home: once today's goal is reached the pup yawns and sleeps on his stone ("Zzz. New games
  tomorrow!"), Play, Songs and My stickers stay open, a stone opens the asleep screen (a grown-up's one more). A page's
  finale holds the goodbye until after it.
- Voice: 16 new kid lines recorded (2354); lines with a name are made on the phone.
- Debug: `--es screen kidsongs | kidstickers [--es page album|dress|records|paws] | finale [--es page garden]`,
  `--es kidseed <page>:<n>|road|reset`, `--ez sleepy true`, `--ez awake true` (with `--es profile <id>`), and
  `--es screen worlddemo --es part trail` (every scene's twelve stops numbered).
- Tests: 728 JVM (702 before; ProfilesStoreTest's file list gains "kid"), lint 0 errors. Screenshots:
  app/build/screens/kid-*.png (not committed).
- Not proven: no kid has seen it; the pond and the hall exist only as layouts until the pages branch lands; frame time of
  the map on the Fold (emulator only, swiftshader).

### 2.2.0 status (integrated 2026-10-18, branch `release-2.2`, versionCode 9; emulators only, not on Roy's phone yet)
`pages` and `kidhome` merged: a kid's home is the map of the garden, the pond and the concert hall (36 stones, stars,
a finale per page), then the big kids' road; grown-ups keep 2.1 with the three pages as Extra units on Learn.
- Merge checks (ui/kid and ui/playground INTEGRATION.md): every place lookup is the lesson's page (`pageOf`,
  KidPages.dropPlace); `Place.ofPlaygroundLesson` is gone. lessonDone and LessonScreen's "one more" drop and preview the
  page's place (pond-12 dropped pond-10, hall-12 concert-3 on the emulator). Learn shows the pages as Extra, never an
  adult's next lesson. KidMap.next is CoursePath.next: a pre-reader walks all 36, a reader the garden's short list then
  the pond and the hall whole (KidMapTest walks both on the real pages). "kid" and "play" (the recital) are in
  ProgressFiles.NAMES.
- Fixed in the merge: collected stickers sat on the trails' stones (garden bottom row, the pond's boardwalk, the hall's
  carpet); they sit in the gaps now and MapAnchorsTest keeps them clear. Stones ahead of the pup were see-through (planks
  and carpet showed through); solid now. The hall's audience stood in the bottom row's stars; seated lower.
- Redraw: the kid home drew a second full-screen paper over MainActivity's; the concert hall repainted at the 20 Hz
  scene clock with nothing moving (`rememberSceneClock(running = false)`); the next stone's ripple recomposed it every
  frame (read at draw now). Fold emulator, map idle 10 s: p50 200 ms (85 to 100 frames) before, 150 ms (100 to 104)
  after; scrolling p50 150 ms; the adult Learn tab measures the same 150 ms on this host. All GPU (swiftshader issue
  and swap about 100 ms a frame, UI thread under 5 ms): measure on the Fold itself before trusting any of it.
- Voice: 2597 catalog lines, all recorded (583 kid lines at 0.85); 4 new for the pond's and the hall's finales; no
  recording deleted.
- Emulator walk (5558 Fold, 5554 phone; Mia pre-reader p1, Leo reader p2): the map's three scenes and the gate, stones to
  lessons, pond-1/3/9/12 and hall-1/6/11/12 by route, the garden's encore let go after three silent tries (one star),
  every finale rolling on (garden to pond-1, pond to hall-1, hall to the road with the gate open), Play, Songs, My
  stickers, the grown-ups' corner, asleep, dark mode, the adult home, Learn and world. No crash or ANR. Screenshots:
  app/build/screens/r22-*.png (not committed).
- Tests: 759 JVM, lint 0 errors (25 warnings, all older).
- Still open: everything on a real piano with a kid; the map's frame time on the Fold; a finale's "Next stop" names the
  next page even when that page was already walked (only reachable through debug seeds).

### 2.2.1 QA (2026-10-18, branch `qa-2.2.1`, versionCode 10; emulators only, not on Roy's phone yet)
A sweep for small errors of the kind Roy found (the hint hand pressing finger 2 on a Mary note marked 4, 959be29). Each
class of error now has a JVM test that fails if it comes back:
- What a lesson says vs what it shows: scenes and copy named fingers the falling notes, ghost hand and hint hand did not
  use (left-hand "little finger on C" under a 1, bites fingered apart from their line, Practice-tab book fingering only
  in the right hand, trills in the wrong hand, contrary F, progression triads under other fingers than the dictionary).
  Exercise.leftFingers / Song.leftFingering, Exercise.withFingers. FingersAgreeTest, PaintedHandTest, ChordsTest.
- Note spelling: chord tones by pitch class (E major "E, Ab, B"; C minor "D#"), progression pictures (C7 with A#), a
  scale's black keys by one flats switch (D harmonic minor's C# drawn Db), D flat mixolydian "six sharps", F#7 and G#dim7
  arpeggios and the E flat minor warm-up in the wrong accidentals, a dim7's seventh called "a sixth". Chord.spell /
  toneName, Song.spellings, blackKeySpellings. SpellingTest.
- Colour notes: lesson scenes lit keys in the accent while the words said "red cat C", Ode to Joy's card wore A's and B's
  colours, white letters on yellow keys. SceneColoursTest, ColourWordsTest.
- The voice: hints dropped while the mic listened (now speakOverMic), lines missing from the catalog, theory quizzes,
  progression blurbs and a lesson title read as "V7 to I", "Bb" and "maj7" read as written. spokenNumerals.
  SpokenCatalogTest (everyFixedLineAScreenSpeaksIsRecorded, theVoiceReadsNotesAndNumeralsAsWords).
- Copy: kid lines with "wrong", numbers or "1 notes"; bubble lengths (kids 110 characters, grown-ups 150, kid home 40);
  "1 days", "1 times", "every 1 bars", "+1 cents", "1 chords"; "an octave up" for a tenth; two screens with different
  workout minutes; "c position"; ". Best run" for imported songs; "to start" mid-goal; the kid record shelf's counts; a
  three-star line claiming every note right. KidCopyTest, CopyCountsTest, LibraryContentTest (Twinkle's spelling).
- Settings that did not reach their screens: Reset progress kept the goal ring, streak, calendar and sight-reading best;
  App sound off left the Chords tabs and Practice keys sounding; Vibration off still buzzed chord games (and for mic
  notes); Spoken guidance off let the current line finish; Show wrong keys stayed on after the noise offer; a kid's
  reading switch left a stale course path. ProgressStoreTest, SettingsWiringTest.
- Layout: dense phrases drew notes over each other on a phone (PhraseLayoutTest); the finale's "Keep going" scrolled out
  of sight on a phone; the waiting keys pulsed with animations off; the pup scratched through listening steps and sat at
  his piano on clapping steps. ProgressFilesCoverageTest guards backup and profile delete for every per-profile file.
- Voice: 2618 lines recorded. Tests: 797 JVM, lint 0 errors (25 warnings, all older). FixtureTest session-155837 33/33,
  0 false strikes, 0 wrong flashes. Screenshots: app/build/screens/qa-*.png (not committed).
- Not fixed, noted: on rows two and three of a kid map page the pup's head covers the middle star of the walked stone
  above (the pup is taller than the row gap; needs a stars-over-pup layer or a design call); with micAddress unset the
  "Bottom" chip shows selected while start() takes the first built-in mic the phone lists; C# and F# diminished 7
  arpeggios mix sharps and a flat, so the plain names stand in on the notes; Ab/Eb dim and C#/F#/B aug chords show a
  plain key where a double accidental belongs; library songs' DP fingering may change finger on repeated notes; a 2.0
  backup also clears the owner's 2.1+ world, play, skin and kid files; the theory explainers and the tuner's A sound
  with App sound off by design.

## 2.3 part A: the workshop and the fair (2026-10-18, branch `k40a`, emulator-5558 Fold only; merged in 2.3.0 below)
Roy asked for forty more kid lessons: which finger plays, how to sit and hold the hands, basic ways to use the piano,
and games. Part A is the workshop's twelve (sitting, hand shape, finger numbers, hand positions, wrist, arm weight,
touch, pedal) and the fair's four games, plus the place work for all four new places (workshop, treehouse, night sky,
fair). Part B wrote the treehouse's and the night sky's lessons. ui/playground/INTEGRATION.md, "2.3", has the games.
- Path: garden, pond, hall, workshop, treehouse, night sky, fair, then Basics (engine/playground/Pages.kt `PAGES`).
  Workshop: `WORKSHOP_ID` "playground-workshop", `workshop-1..12`, Workshop.kt. Fair: `FAIR_ID` "playground-fair",
  `fair-1..4`, Fair.kt. Readers walk both whole (BIG_KID_LESSONS names only the garden); grown-ups see them as Extra
  units. COURSE is now the pages' levels then Basics (`PLAYGROUND_LEVELS + ...`).
- The lessons (time model 104 to 159 s each):
  - workshop-1 Sit like a pianist: posture scenes (tall, room to move, feet flat), `PICK` the right sitter from a
    sloucher, a too-close one and tucked feet, then one long middle C and three Cs.
  - workshop-2 The bubble hand: hang, hold a bubble, curl, tips; `HAND` with the painted hand and a bubble under it on
    C, then D and E; C D E D C.
  - workshop-3 Finger numbers: both hands numbered; `HAND` twice, the pup calls a finger ("Finger three!"), the kid
    plays the key under it (the mic hears the key; the finger is the kid's).
  - workshop-4 Right hand home: thumb on middle C to G with numbers; `HAND` home keys, listen, play, from memory.
  - workshop-5 Left hand home: little finger on C3 up to the thumb on G3; the same in the left hand.
  - workshop-6 Thumbs meet: the middle C position (both thumbs on C4, left F3 to C4, right C4 to G4), hands taking
    turns out from the middle; listen, play, memory.
  - workshop-7 Wrist like a bridge: arm scenes (level, sagging, poking up, the bridge dashed over the arm); `PICK`
    the level wrist; a slow walk up to G and back.
  - workshop-8 Heavy arm, soft arm: arm scenes (heavy, soft), `SOFT_LOUD` with six rounds (loud, soft, three times;
    `SoftLoud.roundsFor`), then C E G with a heavy arm.
  - workshop-9 Short and long: touch scenes; `PICK` by ear (the pup plays C short or long); a bouncing tune and a
    smooth one, Perform.
  - workshop-10 The pedal: the foot and the ringing chord; `PICK` by ear (pedal down or not); `PEDAL`: the kid plays
    C E G and the pup plays it back with the pedal down. The pedal itself is never graded (the app cannot tell).
  - workshop-11 Two hands take turns: left C D E, right answers C D E; listen, play, memory.
  - workshop-12 The workshop concert: Mary with book fingers (3 2 1 2 3 3 3, 2 2 2, 3 5 5) at 80, the bite, the
    phrase, then `CONCERT` with the band (concertPlan WORKSHOP, Mary only).
  - fair-1 Balloon pop: `BALLOONS` twice, a balloon called by colour (pre-readers) or letter (readers), its key pops it.
  - fair-2 The carousel: `CAROUSEL`, C to G and back three times; every smooth run spins it faster (carouselSpeed).
  - fair-3 The strongman: `STRONGMAN` twice, three swings of middle C; any key counts, the louder the higher the puck
    (StrongmanJudge, against the first swing), the bell at the top. Never a miss.
  - fair-4 The photo booth: `PHOTO`, pick a song from the shelf, play its start three times (a photo each), the takes
    play back, a photo card to share; a closing scene.
- New games: `PICK` (engine/playground/Picks.kt, ui/playground/PickStage.kt; taps, no mic: sitting, wrists, short or
  long, pedal; picture rounds take a tap while the question is still being asked, listening rounds after their sound),
  `HAND` (HandStage.kt: the painted hand on the keys with numbers, bubble or home look; StageEar on its keys), `PEDAL`
  (PedalStage.kt), `BALLOONS`, `CAROUSEL`, `STRONGMAN` (FairStages.kt), `PHOTO` (PhotoStage.kt). Every one uses
  rememberStage / RoundCoach (shown first, a quiet stretch shows it again, three tries let it go).
- Scenes: `ArmVisual` (engine/theory/Theory.kt `ArmMove`, LessonScenes `arm(...)`, ui/theory/SoftFigure `softArm`),
  posture's CLOSE and FEET cues (softFigure `close`, `tucked`). FingersAgreeTest covers every exercise's book fingers
  against the words.
- The world: four new places (engine/world/Stickers.kt `Place.WORKSHOP, TREEHOUSE, NIGHT_SKY, FAIR`, the Playground's
  `Place` likewise), forty stickers (six common, three rare, one shiny each; webps from scripts/gen_stickers.py
  `--place`), four map scenes (ui/world/MorePlaces.kt: a workshop with a piano being built and a tape trail, a treehouse
  with a log trail, a night sky with a glowing trail, a fair with carousel, strongman and a midway), their trail rows
  (engine/world/Trail.kt; a short page is one row, its gate at its end: `WorldAnchors.gate(place, count)`), album
  colours, finale lines for every page ("You finished the workshop!", "Next stop, the fair!"). The new stickers are not
  audience animals (the hall's nine seats stay). A full album now takes about 114 drops (78 to 186 over 60 seeds).
  Stage backdrops: Scenery.kt `placeBackdrop(place, t, floorFrom)` for every place; the echo game uses lanterns in the
  treehouse and the night sky.
- Voice: 221 new lines (2839 recorded, none deleted), rendered at 0.85 after the catalog was complete.
- Tests: 828 JVM (797 before): WorkshopTest, FairTest, PickRoundsTest, and the pages-generic PagesTest, KidMapTest,
  PlaygroundFlowTest (52 lessons, silent and wrong-keys kids), PlaygroundChecks, StageHearingTest and StageSoundsTest on
  the new key sets, DropsTest, MapAnchorsTest, CourseScenesTest, FingersAgreeTest, KidCopyTest. Lint 0 errors (25
  warnings, all older).
- Emulator walk (5558 Fold; Mia pre-reader, Leo reader): the four scenes light and dark with every sticker, the
  workshop and fair map pages with stones and gate, every lesson's scenes and stages, picks by tap (right and not it),
  the hand stage hearing an injected key, the photo booth through by touch (three takes, playback, card), both finales
  (workshop to "Next stop, the fair!", fair to the big kids' road), recorded voice playing. Screenshots:
  app/build/screens/k40a-*.png (not committed).
- Debug: `--es lesson workshop-4 --ei step 1`, `--es kidseed workshop:<n>|fair:<n>`, `--es screen finale --es page
  workshop|fair`, `--es screen worlddemo` (every sticker of the seven places).
- Not proven: everything on a real piano with a kid. Thresholds tuned on PianoSynth only: the strongman's height, the
  carousel's smooth run, the balloons' timing. speakOverMic's deaf window can swallow a note played over the pup's call
  (the coach waits for the line first). `HAND` cannot see fingers by design: it hears keys and trusts the picture. A kid
  who had reached Basics before 2.3 is sent back to workshop-1 by CoursePath (the road opens again once every page is
  walked); their Basics progress is kept.

## 2.3 part B: the treehouse and the night sky (2026-10-18, branch `k40b`, emulator-5554 only; merged in 2.3.0 below)
Roy asked for 40 new kid lessons: which finger to use, basic ways to use the piano and hand placement, and lessons that
keep kids engaged. Part B is 24 of them on two new Playground pages; part A (branch `k40a`) owns the places, the world
and its two pages (Workshop, Fair).
- Treehouse (`TREEHOUSE_ID` "playground-treehouse", treehouse-1..12, engine/playground/Treehouse.kt): fingers that move.
  Finger walk (1 2 3 and back), the left hand's walk (little finger five on C, the thumb's walk down from G), the thumb
  tuck (1 2 3, thumb under to F, three over on the way back), fingers four and five, skips (1 3 5), five fingers in G,
  five fingers in F (finger four on B flat), the same tune in the other hand, copy my fingers (the pup calls "Two,
  three, four!"; the second game by ear), the left hand echo, which finger (tap the number the painted hand used, then
  play the key), and a concert (Hot Cross Buns with both hands; Twinkle with the band singing the tune and the left hand
  on the low notes).
- Night sky (`NIGHT_SKY_ID` "playground-night", night-1..12, NightSky.kt): rhythm and listening. Steady beat (clap,
  then C on every beat at 60, 80 and 100: a star a beat), ta ti-ti ta-a (say, clap, play), rests, the metronome game
  (on the click, every other click), then a tap game and a play-it game each: up or down (then a note higher or lower),
  same or different (then copy the tunes), louder (then loud and quiet), fast or slow (then your usual pace, fast and
  slow), long or short, happy or sad (then the happy chord: the sun comes out), a black-key jam with the band (every
  note a star, the tune drawn across the sky), and Twinkle under the stars with the band.
- Fingers agree everywhere: every exercise writes out the fingers of the hands the child plays, so the falling notes,
  ghost hand, hint hand, scenes, the copy stage's painted hand and badges and the pup's calls all say the same finger
  (TreeSkyFingersTest, and FingersAgreeTest over COURSE). The app hears keys, not fingers: no line says it saw a finger.
- Stages (ui/playground): CopyStage (treehouse: the painted hand plays each phrase, finger badges on the keys, the pup
  calls the fingers; night: stars sing the tune), TapStage (TapQuiz: the pup's example, three tries then he shows the
  answer; pictures with words for readers; which finger uses the painted hand and then the mic for the key),
  BeatStarsStage (drum or metronome, the matcher's own delay taken off a strike), HigherLowerStage, LoudQuietStage,
  TempoStage, SkyChordStage, StarJamStage (band in the black keys' key, the mic deaf 300 ms at each band note),
  TreeSkyConcertStage, the drum game under the stars; backdrops and the painted hand over a stage in TreeSkyStages.kt.
  Rules: TapGames.kt, BeatGames.kt, ListenGames.kt. (Merged, each is a `Game` value: see 2.3.0 status.)
- Voice: TreeSkyLines.fixed() (steps, scenes, the stages' lines) in SpokenCatalog.kidLines; 336 new lines recorded (314 at
  0.85), 2954 in the catalog; render_voice.py deleted nothing.
- Tests: 832 JVM (797 before): TreeSkyTest (shape, copy, bubbles, no digits in kid lines, no finger claims, stage marks,
  games, concerts, beats, jam, any-of), TreeSkyFlowTest (24 lessons, a silent and a wrong-keys kid; merged into
  PlaygroundFlowTest), TreeSkyHearingTest (every set on PianoSynth: positions, higher or lower, the jam, middle C; the
  drum, the clicks and the band never a key), TreeSkyFingersTest, TapGamesTest, TreeSkyGamesTest. Time model 114 to 180
  s a lesson. Lint 0 errors (25 warnings, all older). Screenshots of every lesson's main stage (pre-reader Mia p1,
  reader Leo p2): app/build/screens/k40b-*.png (not committed). Debug: `--es lesson treehouse-N|night-N --ei step n --es
  profile p1 --ez awake true`.
- Not proven: everything with a real piano and a child (emulator only); the beat stars' window (250 ms) and delay
  correction on a real phone; the fast and slow grade when the matcher drops a fast note; the jam's band on a phone
  speaker. On the emulator the stages hear the host's room and speakers (the demo comes back late through the host
  mic), so rounds there get found or let go by themselves; emulator-5554 (Medium_Phone_API_37.0) froze once under the
  host's memory pressure (0.5 GB free) and was restarted.

### 2.3.0 status (integrated 2026-10-19, branch `release-2.3`, versionCode 11; emulators only, not on Roy's phone yet)
`k40a` and `k40b` merged: forty more kid lessons on four more pages, so a kid's path is the garden, the pond, the
concert hall, the workshop, the treehouse, the night sky and the fair (76 Playground lessons, 146 in COURSE), then the
big kids' road. Grown-ups see all seven pages as Extra units on Learn, never as the next lesson ("0 of 70 lessons").
- Merge: COURSE is `PLAYGROUND_LEVELS + the course`; part B's two levels came off the end of COURSE and into Pages.kt as
  `page("treehouse", TREEHOUSE, Place.TREEHOUSE, "The treehouse")` and `page("nightsky", NIGHT_SKY, Place.NIGHT_SKY,
  "The night sky")` (part A's ids, places and titles; part B's notes said "night"). Three voice files both branches
  recorded ("Finger two!", "Finger three!", "Finger four!", both at 0.85): part A's kept.
- One Game registry: part B's stages are `Game` values now (`COPY`, `TAP`, `BEAT`, `HIGHER_LOWER`, `LOUD_QUIET`,
  `TEMPO`, `SKY_CHORD`, `JAM`) drawn by PlaygroundStage next to part A's; `hasPlaygroundStage` is `step.game != null`
  again. What a stage needs besides its exercise is kept by step text in engine/playground/StageGames.kt (as the
  workshop's pick rounds are); `Step.on(StageGame)` sets the Game and keeps the data; part B's `Backdrop` enum is part
  A's `Place`. The night sky's drum steps are plain `CLAP` (ClapStage draws the page's backdrop through `PlaceBackdrop`,
  the twinkling stars). The treehouse's and the night sky's concerts are `CONCERT`: concertPlan plays each step's own
  song (`TREEHOUSE_CONCERT`: Hot Cross Buns with both hands, Twinkle with the left hand under the band; `NIGHT_CONCERT`:
  the shelf's Twinkle, then "Twinkle all the way"), and ConcertStage hands them to TreeSkyConcertStage (their place, the
  step's practice, lanterns or shooting stars). placeBackdrop draws part B's treehouse and sky for those places (part
  A's simpler deck and hill went), so every stage on those pages looks the same.
- Fixed on the walk: the beat stars arced over the moon (the seventh star on the Fold, the seventh and eighth on a
  phone): the beat stage's sky has no moon now (`SkyBackdrop(moon = false)`). The fair's ticket booth stood under the
  photo booth stone, its stars on the roof: lower on the lawn now.
- Switched on by the pages: StepRetry's let go after three tries (Perform steps, concerts), PlayerScreen's `letGo`,
  `ANY_OF_LESSONS` = playground-1, 2, 3, hall-1, night-5, night-11 (the octave hint off there). Checked by PagesTest,
  CoursePathTest, TreeSkyTest and PlaygroundFlowTest (the concerts let go after three tries in the walk).
- Voice: render_voice.py on the merged tree: 3172 catalog lines (1115 kid lines at 0.85), all recorded, 0 new, 0
  deleted.
- Tests: 862 JVM (part A 828, part B 832, from 797; TreeSkyFlowTest folded into PlaygroundFlowTest, which walks all 76
  lessons with a silent kid and a wrong-keys kid, part B's stages modelled; TreeSkyTime folded into PlaygroundChecks:
  part B's lessons 114 to 180 s). FingersAgreeTest now checks the stages' exercises too. FixtureTest session-155837
  33/33, 0 false strikes, 0 wrong flashes; StallReviewTest, StageHearingTest green. Lint 0 errors (25 warnings, all
  older).
- Emulator walk (5558 Fold: Mia pre-reader p1, Leo reader p2; 5554 phone: Mia p1, made with the new-kid flow): the map's
  seven pages and the gate, treehouse-1, 3, 7, 9, 11, 12, night-1, 2, 5, 10, 11, 12, workshop-1, 3, 12 and fair-1, 4
  opened from their stones with their stages (the other night stages by the debug route, dark); workshop-12 finished by
  its steps, its finale ("Next stop, the treehouse!") rolling on to treehouse-1; the treehouse's finale to night-1, the
  night sky's to fair-1, the fair's opening the road (Sit next); dark mode; the adult Learn with the seven Extra units.
  No crash or ANR. Screenshots: app/build/screens/r23-*.png (not committed).
- Not proven: everything on a real piano with a kid; part A's and part B's thresholds are tuned on PianoSynth only.
  workshop-3 and Basics' fingers-right are both titled "Finger numbers" (left as part A wrote it).

## 2.3.1 audit (integrated 2026-10-21, branch `release-2.3.1`, versionCode 12; emulators only, not on Roy's phone yet)
Four audit teams went over 2.3.0 plus the bedtime change (b061572) on their own branches; their reports are
docs/AUDIT-ENGINE.md, AUDIT-ROBUST.md, AUDIT-ADULT.md and AUDIT-KID.md. 142 fixes (engine 28, robustness 37, adult 45,
kid 32), about 131 distinct bugs: eleven were found and fixed by two teams and are kept as one implementation each.
- Engine and content (JVM only): the matcher's late wrong-key report, Practice-tab thumbs on black keys and the chromatic
  fingering, Row Row Row's and the hall's Ode fingers, chord reviews due on their calendar day, one streak on the home,
  a 2.0 backup no longer wiping later files, damaged MIDI files, backwards A-B loops, Locale.ROOT for every number the
  app formats, 340 game and Practice-today lines that had no recording. The suite went from 23 min to about 2 (the
  hearing tests run on all cores, test/engine/playground/Parallel.kt).
- Robustness (emulator): singleTop (one activity), the screen kept on while playing, stages letting go of the mic on
  Home, the open screen saved as a route and reopened after a recreate or process death (a lesson at its step, a song at
  its place, a kid's gated screens as their back screen, the picker asking again), mic hand-over between overlapping
  screens (LocalLeaving), ForegroundClock (time off screen is never practice), a voice with no TTS engine, Kokoro released
  while loading, the import index written whole, the debug build's Compose activities unexported, a cold-start fingering
  memo (onCreate CPU 1567 -> 879 ms traced), backup rules (token, recordings, clips and the model stay home).
- Adult (emulator-5554): the onboarding placement and mic permission, Listen and empty runs earning nothing, Practice
  today's Back and recaps, games of skips earning nothing, mic and notification refusals explained, TalkBack (key names
  "F sharp 4", panes, the week row), imported songs renamed or deleted, the A-B loop's swapped marks, landscape scrolls.
- Kid (emulator-5558): stage time counts toward the goal, the goal's cheer after a lesson, a missed finale played on the
  next open, a kid's song bar (no times, loop, speed, chords, video, Hear my run or combo), the mic on for kids and asked
  for when a kid is made, no achievement banners for kids, sharing behind the gate, the gate shutting with the corner and
  holding three real seconds with animations off, skipped and let-go games one star, the octave hint in colours.
- Merge decisions (in the merge commits): crash reports keep robust's once-per-process hook and roster-name lambda with
  one `StallWatch.scrubNames`; the stalls budget is robust's whole-report `overBudget` ordered by the engine's
  `OLDEST_FIRST` stamps; imported song ids are the engine's ASCII ids with a code for names with no Latin letter;
  robust's route restore replaces the kid audit's lesson-only saver (same behaviour, checked: "screen restored:
  home:LEARN/lesson:1:playground-4" after `am kill`). The kid agent's unfinished let-go star cap was committed first.
- Build: APKs are arm64-v8a only (the note under "Build types" above); the x86_64 emulators run them through ARM translation. Debug
  APK 120.9 MB (120,877,029 bytes; 3514 voice files).
- Voice workflow: after changing spoken copy run SpokenCatalogTest, then `python -I scripts/render_voice.py --check`
  (no model needed; lists the lines a run would record and the files it would delete, says whether the list is older
  than the code, exit 1 when a run is needed); a run refuses a stale list unless --force. Merged tree: 3514 lines (1117
  kid at 0.85), all recorded, nothing to record or delete.
- Tests: 931 JVM, green twice with --rerun (about 2 min each). FixtureTest session-155837 33/33, 0 false strikes, 0
  wrong flashes (strict 33/33); StallReviewTest, StageHearingTest, SpokenCatalogTest green. Lint 0 errors (23 warnings,
  9 hints, all older).
- Emulator walk (5558 Fold, fresh install of the 2.3.1 APK): onboarding as Roy (mic asked and allowed, notifications
  refused), Basics lesson 1, Twinkle in wait mode by touch to its recap, every Settings section with Microphone setup,
  Privacy and Licences, Mia added through Settings > Family (gate), the picker, Mia's map, playground-1 to 3 from their
  stones to their recaps (three stars each), the Play sheet and the Jam, My stickers, the goal's cheer with lessons
  staying open, "Bedtime after the goal: on" then the asleep map and the goodnight, a kid's song bar, back to Roy through
  the corner, backup export (3997 bytes, both profiles), dark mode home for both (a dark-mode recreate reopened
  Settings). No crash or ANR in logcat (only the platform's codec queries). Screenshots: app/build/screens/r231-*.png.
- Still open from the reports' "found, not fixed" lists:
  - Engine: loud broadband noise can pass for a key (needs Roy's room recordings); a transposed song keeps its old
    black-key spellings; the lesson time model's floors; "today" goes stale across midnight while the app stays open;
    "This week" is the last seven days while the goal and paws run Monday to Sunday; the player's 60-day log is pruned by
    date; one recording per text whatever the speed (kid lines heard by grown-ups at 0.85 and back); about 700 recordings
    never played; near-duplicate lines and two lesson titles used twice ("Finger numbers", "Broken chords"); authored
    chord spellings lost ("Db" shown as C sharp); 9 and add9 chords span a ninth in one hand; a last note played late can
    miss when the song's tail is short; bar numbers from the first tempo; hand_l_3 decoded and never drawn; "Hear my run"
    files never read back or deleted with a profile; an unreadable roster resets to the owner and reuses p1; a
    hand-edited backup can carry a wrong type; the fingering solver can move the hand inside a five-key tune.
  - Robustness: debug routes reachable by any installed app on the debug build (#38); a session WAV left without a
    header after a kill (#39); the Jam header squeezed at font size 2.0 (#40); a debug route with `--es profile` opens
    the app twice (#41).
  - Adult: none open; mic detection, MIDI hot-plug, TalkBack speech, frame times, notifications and Google backup need a
    real phone, piano or keyboard.
  - Kid: none recorded (its agent was cut off; the 76-lesson walk table in AUDIT-KID.md was never filled in).
  - Seen on this walk, not fixed: the pup's bubble on the kid map covers the stone to its left (its stars stay visible);
    a clean wait-mode run at a slow touch pace still names a "hardest bar" (holds past 1.2 s count) and Practice today
    then loops it; the onboarding says "Nothing is sent anywhere" (true until a review token is set on a debug build).
- Not proven: everything on a real piano with a child, and frame times on the Fold with the profile build.

## 2.4.0 parent brief (integrated 2026-10-21, branch `release-2.4`, versionCode 13; emulator-5558 Fold only, not on Roy's phone yet)
docs/PARENT-BRIEF-PLAN.md, built in four steps and merged here: step 1 the event log and insights engine (on main,
engine/brief/INTEGRATION.md), `brief2a` the AI writer (engine/brief/ai/INTEGRATION.md), `brief2b` the template writer
(engine/brief/templates/INTEGRATION.md, SAMPLES.md), `brief3` the screens (ui/brief/INTEGRATION.md). The merge combination
compiled and its 1156 tests passed as merged; this step wired the pieces into the app.
- What shipped: a brief for grown-ups about each child (Session, Today, Week; a one-minute read with three facts, two
  or three things to try with buttons, one thing to praise; the full report with the seven-day paw strip, every lesson
  with stars and tries, songs, skills over four weeks, toys, time of day, the room and the hints, and what a grown-up did);
  Refresh, Send (PNG and PDF to the share sheet), Ask (typed or dictated on the phone); "My week" for grown-ups on the You
  tab; the pup's own card for the child after a lesson or a song played to its end, spoken, with Show Mum (a light gate,
  then the session note); the weekly notification at the day and time chosen when the kid was added (Settings > Family
  or the launch picker), whose tap opens that child's week.
- Doors: the kids' whistle corner ("Parent brief", behind the gate it already asked; closing it shuts the gate), Settings >
  Family ("Read the brief"), You > My week, the finish screens, the notification. The brief's dialogs draw the parent gate
  in their own window (it used to open under them).
- The writer chain (data/BriefAi.kt, ui/brief/BriefEnv.kt): per person, `WriterChain(AiWriter(OpenRouterTransport(...)),
  TemplateWriter(CourseTitles.lookup(songs), seed = id hash))`. The AI writes only when the build has a key and the parent
  corner's "AI briefs" is on (default on with a key); without either every call goes straight to the templates. The day
  and the week show the template brief at once and swap in the AI's when it comes ("Written by AI", a line under the brief
  says the AI saw numbers only); a cached AI reply (400 ms) shows without the swap. The session note and the pup's card
  wait 3 s (the AI's own limit, the screen's guard 3.5 s), a day 12 s, a week 12 s plus one retry. Refresh goes past the
  AI's cache. The weekly notification is written by the chain in the alarm's job; its headline is the notification text
  and opening it reads the cache. "Write briefs on mobile data" (off by default): otherwise the AI writes only on an
  unmetered network (data/Network.kt, shared with Reporter).
- The key: `secrets.properties` at the repo root (gitignored) -> `BuildConfig.AI_KEY` at build time; read only by
  data/BriefAi.kt (the transport's keyProvider at call time, and `hasKey`). Never logged: the AI's lines are `ai: ...`
  (times, sizes, kinds, decisions). This PC has no key, so every brief here was written by the templates; logcat over the
  walk had no "sk-or-" or "Bearer". The quota and reply cache (ai-brief.xml) stay out of Android backup and go with a
  deleted profile. `scripts/set-ai-key.ps1` writes the key into secrets.properties without showing it (`-Remove` takes it out).
- Turning AI briefs on (Roy): 1. at openrouter.ai give the key a spending cap (a few dollars), turn off prompt logging,
  check `anthropic/claude-haiku-5.5` has a provider that keeps nothing (the app asks `data_collection: deny`). 2. Run
  `.\scripts\set-ai-key.ps1` (paste the key at the hidden prompt; never in chat), then `.\gradlew.bat installDebug` with
  the phone on Wi-Fi. 3. Settings > Family shows "AI briefs" on. 4. Run the manual check in
  engine/brief/ai/INTEGRATION.md, "Manual check on Roy's phone" (log: `adb logcat -s SharpEars:D | Select-String "ai:"`):
  a kid's lesson finish gives a pup card `ai: reply in ... ms`; Family > the kid > Week says "Written by AI", reopening
  says `ai: WEEK from the cache`, Refresh writes anew; Ask "What should we practise tomorrow?" and "Is she better than her
  brother?" (a kind refusal); airplane mode gives "Written on the phone" and `ai: NETWORK`; mobile data without the switch
  `ai: NOT_ALLOWED`; OpenRouter's Activity shows one request per AI brief. HTTP 401 wrong key, 402 credits or cap, 404
  "data policy" no zero-retention provider (fix the account setting, or build with privateProvidersOnly = false and change
  the privacy paragraph). Rotate the key when the beta ends; before people Roy does not know, the relay (Option A).
- The seven actions (engine/brief/PathEffects.kt, pure, one JVM test each; ui/brief/AppEffects.kt over the child's own
  KidStore and Prefs; MainActivity's BriefNav for screens): Set as next pins a lesson for a day (KidMap, Practice today and
  a grown-up's Learn start read engine/kid/Pace.kt; finishing it clears the pin); Replay opens the lesson; Practise together
  opens the song as a duet with the open grown-up, else the owner, on the left hand (Duet.grownUpFor), a lesson with the
  grown-up sitting in, or the child's songs to pick one ("Pick a song to play with Roy!"); a grown-up's own week opens the
  duet picker; Fresh start forgets a page's stars and done marks after two confirmations (stickers and the finale stay);
  Focus hides the later pages and the road and keeps the pup on the page; Open the next page walks the path past the
  current page as if its finale had played; Teacher mode puts the song on top of the kid's shelf (three at most) with the
  note, first on the kid's Songs ("From your grown-up", tap the note to hear it); the five settings as brief3 built them.
  Undo where the card offers it (60 s or until the brief closes); an action for another child switches the app to them
  first; a lesson opened from the brief after today's goodnight is the grown-up's one more lesson.
- Privacy: Settings > About > Privacy has "The parent brief" (findings only, never a name, a recording or a typed note;
  the zero-retention routing; the checks; when the phone writes instead), and its first and Internet paragraphs name the
  AI brief on a build with a key. The onboarding's "Nothing is sent anywhere" stays only on a build without a key.
  docs/privacy-policy.md and docs/publishing.md have the public-app versions (with the relay), and the Children section
  is flagged for review.
- PlayerScreen split (its own commit, d02d998): the composable's screen-long state moved into `PlayerVars` read through
  `with(v)`, and its parameters into `PlayerArgs` with the body in `PlayerStage` read through `with(args)`. dexdump: the
  body 275 -> 106 registers, Lane 130 -> 74, Bar 122 -> 72, Keys 118 -> 88. Behaviour unchanged (the whole suite with
  FixtureTest and the audits; on the emulator a library song in Listen with its video, Wait and Perform to their recaps,
  adult and kid lesson steps, a Playground stage, the mic check, a kid's duet and a grown-up's duet picker). The largest
  method in the app is now LessonScreen (324 registers): the same split applies there if D8 ever misbehaves.
- Fixed on the walk: an open session read as no practice in every session note and pup card (the provisional end was
  stamped after the findings' clock); "My week" asked "How much should they practise?"; the templates said "the piano
  came out seven times" for visits with no practice; the export's log line named the person; Replay and Practise together
  after goodnight landed on the asleep screen.
- Tests: 1187 JVM (1156 merged, 31 new: BriefServiceTest, PathEffectsTest, KidMapTest's pace, KidStoreTest, DuetTest,
  BriefsTest, AskBriefTest), green. Lint 0 errors (28 warnings, 9 hints: UseKtx style ones, five of them in brief3's files).
- Emulator walk (5558 Fold, the debug APK over 2.3.1's data, Roy owner, Mia p1 pre-reader; Theo and Noor added): My week
  short and full, Refresh, Send (the share sheet with a PNG and a PDF, cancelled), a typed question; Settings > Family's AI
  switches (off, "no AI key"); Theo added in Settings (Friday at 6 pm) and Noor from the launch picker (Tuesday at 6 pm);
  as Mia, Pup's steps and Hot Cross Buns to their finish, the pup's card spoken and shown, Show Mum's light gate and the
  session note ("three minutes this session"); every action card performed through the debug samples door (below) and
  undone where it can be (Set as next moved the pup to stone 8, Fresh start emptied the garden's stars after two
  confirmations, Focus hid the pond and the road, Open the next page, Teacher mode's Ode to Joy with its note on Mia's
  shelf, the duet on Twinkle as "Duet with Roy", the song pick, Replay, Bedtime); the real full report (lessons with
  stars, songs, toys, time of day, hints, "What you did"); dark mode (the brief reopened after the recreate, behind the
  gate); the cover screen (`emu fold`); the weekly notification posted with its headline and tapped (the gate, then Mia's
  week over the picker). No crash or ANR (crash buffer empty). Screenshots: app/build/screens/r24-*.png (not committed).
- Debug (debug builds): `--es brief_profile <id> --es brief_period SESSION|DAY|WEEK` is the notification's door (any
  build); add `--ez brief_samples true` for the real cards and stores over findings that offer every action
  (ui/brief/BriefDemo.kt, sampleActionsEnv). The brief3 demo route (`--es screen brief`) is unchanged.
- Open:
  - Nothing ran against the real model (no key on this PC): wording, the 3 s card on the phone and zero-retention routing
    for Haiku 5.5 wait on Roy's manual check above. Gemini Nano on the Fold7 (plan's open item) not tried.
  - A session's practice comes from its end event: a process killed mid-session (an install, a crash) loses that
    session's practice in the brief (the daily goal's own count keeps it). A periodic checkpoint would fix it.
  - On the cover screen held sideways the brief's header and tabs take half the height (they do not scroll away), and the
    parent gate's pad needs a scroll; portrait is fine.
  - My week's action cards ask the parent gate like a kid's (brief3's rule); for a grown-up's own week the gate could be
    skipped (guardForKids).
  - Pins, focus and pages opened early have no screen of their own to see or clear them (only the card's Undo, then they
    expire: a pin after a day; focus stays until Open the next page).
  - Dictation is code-reviewed only (nothing spoken to the emulator); the share sheet was opened, no app picked.
  - Kid profiles and the AI brief need the Play Families policy and children's privacy rules checked before a public app.

## 2.5.0 wardrobe, trail stickers and the brief by email (integrated 2026-10-21, branch `release-2.5`, versionCode 14; emulator-5558 Fold only, not on Roy's phone yet)
Three branches merged: `wardrobe` (ui/world/INTEGRATION.md 10 to 12, ui/kid/INTEGRATION.md), `mail-engine`
(engine/brief/email/INTEGRATION.md) and `mail-ui` (ui/brief/email/INTEGRATION.md). The merge compiled and its 1291 tests passed
as merged (no conflicts left in ProgressFiles.NAMES, the corner sheet, My stickers or CLAUDE.md); this step wired what the three
left to the integrator, fixed what the walk found and released.
- The wardrobe (Roy: outfits "that kids could earn the more they play", not too hard, not too easy): 60 items in four slots that
  combine (head 23, face 9, body 22, feet and back 7), each with a kid's name and a first-worn line, ten full costumes as sets,
  drawn in code over pup_wear_base (ui/world/Outfit.kt, WearHead/WearFace/WearBody/WearBack.kt), base pose only. Earned from the
  practice ledger (`Ledger` in WorldState, rates at the top of engine/world/Wardrobe.kt): sparkles for minutes (1), days with a
  minute (5), a lesson's first three stars (4), songs to the end (2, five a day), page finales (20); commons along a practice
  track (12, 42, 87, 147, 237, 337, 447, then +120 each; one a day at most), rares on milestones, shinies on big ones. Never
  bought, never lost. Typical kid: item 1 at session 1, 15 items after month 1, 48 by month 6 (WardrobeTest).
- Shown: dress-up by slot with rarity borders; the next outfit as a ring for pre-readers and a bar for readers (no numbers),
  also round My stickers' Dress up tab; the next finish screen reveals a new item ("Keep it on?" Yes / Not now, said by the pup).
  A dressed pup sits in his base pose on the map, the dress-up screen, a kid's song recap after a good run and the first bow of
  a finale (the last two added here; ui/world/INTEGRATION.md 10).
- Trail stickers (Roy: stickers "which they can place around the trail themselves"): a sticker per Playground and Basics stone
  (82, engine/world/LevelStickers.kt, placeholders), earned on the stone's first finish, a shape on a white disc on the stone
  until then; the drops and the egg stay as bonus stickers. The album goes page by page in stone order. Decorate mode
  (ui/kid/Decorate.kt): a tap in My stickers' tray (it wiggles) or a long press on a spot; tap a sticker then a spot, or drag;
  12 to 14 named spots per scene (engine/world/Decor.kt, DecorTest keeps them off stones and stars); placements persist per
  profile (WorldStore) and show on the map, the world tab and the finale. Old worlds keep their items and the pup asks for new
  homes once. 147 new kid lines recorded (3661 voice files).
- The brief by email (docs/PARENT-BRIEF-PLAN.md, design D): each child's brief to a grown-up's address through Brevo, daily
  (30 minutes after the day's last session, 20:30 at the latest), weekly at the weekly slot, both or off, chosen after the
  first email; the first email carries a six-digit code that confirms the address (typed in the app). Quiet 21:30 to 07:00, two
  a day and ten a week at most. Nothing in the email can act: every suggestion says where to tap in the app. Design D as table
  HTML with inline styles (engine/brief/email/EmailHtml.kt, snapshots in app/src/test/resources/email), the full report as a
  PDF. One family alarm (reminder/EmailJob.kt, EmailReceiver: alarm, boot, time zone, clock; request code 70001). Settings per
  child behind the gate (ui/brief/email/EmailSettingsScreen.kt) with a preview (WebView, no network) and "Send me a test email
  now"; doors: the kids' corner > Family > the child > Email the brief, Settings > Family, the brief's own Email button. The
  buttons' deep link `sharpears://brief/<profile id>/<day|week>` opens that child's brief behind the parent gate. Privacy page
  and onboarding say it only on a build with an email key. "Send emails on mobile data" (off by default).
- Keys: `BuildConfig.EMAIL_KEY`, `EMAIL_FROM`, `EMAIL_FROM_NAME`, `EMAIL_IMAGE_BASE` from secrets.properties (gitignored), read
  only by data/BriefEmail.kt; `scripts/set-email-key.ps1` writes them without showing the key (`-Remove`; `-ImageBase <https>
  -PicturesOnly` sets the pictures' address alone and keeps the key). Logs say `email: <KIND> <day> for <profile id> ...`, never
  the key, the address, a name or a body. This PC has no key: every send was refused `NO_KEY` and the screen says "Email is not
  set up on this build." in plain words.
- Wired at integration: every session's end (`Briefs.onSessionEnd`) syncs the open profile's ledger, then plans the email job
  (the app start runs it, the boot receiver too); a kid's lesson finish reads in order: stars, the stone's sticker (its shape
  turning into the sticker, `LevelStickerEarned`), the drop, the rest, something new to wear last (the reveal scrolls itself into
  view), then the pup's card before whichever way on, "One more" included; the email pictures ready to host (below); the
  privacy page names the pictures' host on a build with one (`EmailImages.hostOf`); `world: n level stickers` logged 0 (fixed).
- Hosting the email's pictures (Roy, once): Gmail does not show pictures inside an email, so until they are hosted the alt
  text shows ("The blue pup dancing"). The 27 PNGs are in `hosting/email/` with hosting/README.md: a public GitHub repo with
  Pages (or raw.githubusercontent.com), then `.\scripts\set-email-key.ps1 -ImageBase https://<you>.github.io/<repo>/email
  -PicturesOnly` and `.\gradlew.bat installDebug`. Each picture is then `<base>/<file>.png` exactly (EmailHtmlTest checks it and
  that hosting/email matches app/src/main/assets/email). Empty base: inline pictures, as before. Brevo's image library renames
  files, so it only works if its addresses keep the names.
- Manual checks Roy must run with his keys (phone on Wi-Fi, `adb logcat -s SharpEars:D | Select-String "ai:|email:"`):
  1. AI brief: 2.4.0 above, "Turning AI briefs on", and engine/brief/ai/INTEGRATION.md's manual check.
  2. First email: `.\scripts\set-email-key.ps1` (Brevo key at the hidden prompt, then the verified sender), install; a kid >
     Email the brief, Roy's own address, "Send the first email": within a minute an email with the code in large digits
     (`email: FIRST ... sent`); a wrong code once (one try fewer), then the right one; choose Both.
  3. Test email: "Send me a test email now" ("Sent. Check your inbox.").
  4. Design D in Gmail (app and web) and Samsung Email, light and dark: postcard, In one minute, What I'd do next with its
     where-to-tap lines, the five sections, the slip keys, bars, the gold star, the footer, the PDF; tap a "Do this in the app"
     button with the app installed (Gmail may refuse a non-web link: then the where-to-tap line is the fallback); not clipped.
  5. The rest of ui/brief/email/INTEGRATION.md's list: the daily 30 minutes after play, the weekly at its slot, airplane mode,
     mobile data, a reboot, "Stop these emails"; `Select-String "@"` and `"xkeysib"` over the log show nothing.
- Tests: 1292 JVM (1291 merged, 1 new: EmailHtmlTest.hostedPicturesAreTheBaseThenTheFileName), green. Lint 0 errors (28 warnings,
  9 hints, as before).
- Emulator walk (5558 Fold, the debug APK over 2.4's data; Roy owner, Mia p1 and Noor p3 pre-readers, Theo p2 reader):
  Noor's first 2.5 open (ledger 11 sparkles after `--ei practice 6`), High and low's last stage to its finish: three stars, the
  See-saw's shape turning into the sticker, a tulip drop, the ledger crossing 12 on that finish and the bow tie revealed, "Keep
  it on?" Yes, worn on the map; My stickers: the album in stone order, the tray, the ring "Just started!"; decorate mode by tray
  tap on the garden (roof, flower bed) and on the pond in dark mode, all three kept after a force stop; Two black, three black:
  sunglasses revealed and scrolled into view; a session with two minutes of stage time: the pup's card before "One more", then
  the next lesson; Hot Cross Buns to its end (three stars, rare butterfly) with the dressed pup on the recap; the garden's finale
  bowing in the outfit over the decorated scene; dress-up and the map in dark; Theo's reader bar, his first Black keys sticker,
  the card's Show Mum (the light gate, the session note); the email settings in every state on this keyless build (no address,
  a bad one, the first email refused kindly, code, code gone, unchosen, verified, daily, held, the test email refused), the
  preview's day and week, the corner's one Family row > Noor > Email the brief, the deep link cold (the gate, then Theo's week;
  within the gate's ten minutes it opens straight), `dumpsys alarm` shows EmailReceiver, every session end logs
  `wardrobe: ledger ...` then `email: planned (session ended)` and the alarm's run `not sent: NO_KEY`; the parent brief: Mia's
  week with action cards (Set as next, then Undo), My week for Roy. Logcat over the walk: no app exception, no ANR, crash buffer
  empty, no "sk-or-", "xkeysib" or "Bearer", no address from the app. Screenshots: app/build/screens/r25-*.png (not committed).
- Debug: wardrobe `--es wardrobe all|<ids>`, `--es wear <ids>`, `--es fresh <ids>`, `--es decor <key>@<slot>+...|clear`,
  `--ez homes true`, `--ei practice <minutes>` (added today, for the ledger); email `--es screen email --es child <id> --es seed
  none|waiting|code|gone|unchosen|verified|daily|held [--es view preview --es period day|week]`.
- Open:
  - Nothing reached Brevo or OpenRouter (no keys here): the real emails, Gmail's handling of the deep link and the hosted
    pictures wait on Roy's checks above. The stop line is a `mailto:` handled by hand.
  - A keyless build plans an email look at every session end and refuses it (one log line); harmless, gone with a key.
  - Android delivers BOOT_COMPLETED when a force-stopped app is started again, so the job runs twice on such a start (it is
    locked; nothing doubles).
  - The outfit is drawn on the base pose only; the lesson celebration, the pup's card and Pup says keep their own poses.
  - Decorate mode is kids only; dragging cannot scroll the map; spots on pages not reached stay shut; in decorate mode on the
    Fold the next page's heading shows faintly through the bar.
  - All sticker and outfit art is placeholder (GEMINI-BRIEF B2 and C2); nothing seen by a child yet.
  - The Family list shows "Change" on each child, which also holds Read the brief and Email the brief (the emails say
    "Family > Mia > Email").

## 2.6.0 songs by chords, placement and tester analytics (integrated 2026-10-21, branch `release-2.6`, versionCode 15; emulator-5558 Fold only, not on Roy's phone yet)
Four branches merged: `popc` (the chord charts, docs/CONTENT.md), `popp` (the chord-mode screens and the band,
ui/chords/INTEGRATION.md), `place` (the placement step, ui/family/INTEGRATION-PLACEMENT.md) and `posthog` (tester analytics,
analytics/INTEGRATION.md). The merge compiled and its 1414 tests passed as merged; this step wired what the four left to the
integrator, fixed what the walk found and released.
- Songs by chords (Roy: "give these specific chords for these popular songs so they can learn them"): 107 popular songs as
  chords only (engine/chords/PopSongs*.kt): key, tempo, section order and the chords of each bar, never a melody, a lyric or a
  recording. The legal line, the lyric guard and how to add a song: docs/CONTENT.md, "Popular songs by chords". By the
  numbers (a song counts under each of its styles): greatest hits 24, yacht rock 8, 80s 23, pop 40, rock 18, country 10, soul
  and ballads 35, kids 13, holiday 5, worship 6; difficulty 34 at 1, 40 at 2, 11 at 3, 22 at 4; 6 CHECKED, 78 LIKELY, 23
  SKETCH (every tile and page says "checked", "close enough" or "a sketch"); 31 four-chord songs.
- Where it shows: Chords > Songs (style chips with their counts, "All 107"; Easiest first, Newest, Songs I can play, One new
  chord away; lazy tiles of chords, difficulty bars and the confidence note); the song page (the chart by section, transpose
  -6 to +6, tempo in steps of 4, seven patterns with a feel line, Hear the band lighting the chart bar by bar, Play along: the
  player in Wait with the right hand, the app on the left hand, the Band toggle for drums and bass); "You can play N songs"
  under the Chords tabs (known = Leitner box 3; a tap opens Songs I can play); the Songs tab card for grown-ups; "Songs that
  use these chords" after a Chords > Daily session (the known chords plus the session's; "See all the songs you can play");
  and for kids a "Songs by chords" tile on the kid's Songs (letters for a reader, animals for a pre-reader) that opens the
  Kids-style list and the kid page (colour blocks, no numbers, a tap plays the chord).
- One rule each (wired here): the four-chord badge is the content's `PopSongs.isFourChord` (major key, every chord its I, IV,
  V or vi, colours allowed; popp's stricter copy was deleted), Easiest first is `PopSongs.beginnerOrder` (difficulty,
  four-chord songs, newest, title), the chords a song needs and what known chords play are `PopSongs.chordsOf` and
  `playableWith`, keys move with `PopSongs.transposed`; `PopPlay.toSong` is the one `toSong`. PopSamples.kt is gone.
- Pop runs are kept like library songs (ui/PlayerScreen.kt `popRunEnd`): a Wait or Perform run that played something logs
  the brief's SongRun under `pop-<id>` (stars from the Perform accuracy, or the wrong keys in Wait), keeps a best from the top
  and a first completion (`best:pop-<id>`, `done:pop-<id>`), records the SongRun progress event (XP) and shows the recap;
  Listen keeps nothing. No sticker, quest, trouble bars or auto speed (those belong to library songs). A kid's run to the end
  shows the pup's card first. The brief's three title lookups answer `pop-<id>` with the song's title (My week says "Wagon
  Wheel"), a brief action on a pop run opens its page, and opening a page is `FeatureUsed("popsongs")`.
- Placement (Roy: "ask what their current piano level is, so we don't have to show them all the introductory stuff"):
  grown-ups say Never, A little, Some or A lot (Basics, Beginner, Intermediate, Keys; Learn shows "You skipped these. Open
  any time." over what was passed by); a parent answers for a kid (first time: the garden; has played a bit: the pond; has
  had lessons: the workshop, with the hall's recital as a come-back stone). Skipped lessons are done for the path and never
  for credit: no XP, stars, stickers, finales or brief events. "Let's hear you play" (find a C and C D E F G for A little,
  plus Twinkle's phrase with the band for Some and A lot; never for Never) follows the onboarding's "You're all set" and,
  when a parent tapped "Let them try the check", a kid's first open; it only ever makes the start gentler, shows no mark, and
  counts as a first lesson once (the XP event, three stars, a sticker drop, sparkles at the next ledger sync; no brief
  event). Family > the person > Piano level changes it later and re-plans in place. Added here: the check's id has a title
  for the brief ("Let's hear you play", `Placement.CHECK_TITLE`), and only a check played through moves the level.
- Tester analytics (Roy tests with friends and family; he gets their consent and removes it before any public release):
  "Help Roy test", one phone-wide switch behind the parent gate (the kids' corner and Settings > Family), with an accent dot
  on the kids' whistle while on (on by default since 2.13 where the row shows, a one-time notice to a grown-up; see 2.13); PostHog session replay (all text and pictures masked, no sound, kids recorded masked, as
  "kid") and app events only on a build with POSTHOG_KEY; "Email Roy a daily diary" only on a build with DIARY_TO (hidden on
  this PC); "Something felt off" (one line kept with the screen) while a switch is on. The keyless APK has no PostHog class:
  dexdump over all 19 dex files of the 2.6.0 debug APK finds 0 `Lcom/posthog/` among 22,746 classes; `-Psharpears.posthog=true`
  compiles the SDK in. EmailJob calls `Briefs.init` in both `run` and `plan` (the alarm can wake a process with no screen).
  Details: analytics/INTEGRATION.md.
- Roy's PostHog setup: 1. posthog.com, sign up (free plan), create a project (US or EU cloud), Settings > Project > Project
  API key (phc_...); Settings > Session replay: "Record user sessions" on; Data retention 30 days. 2.
  `.\scripts\set-posthog-key.ps1` (the key at the hidden prompt; `-ApiHost https://eu.i.posthog.com` for EU; it also asks for
  the diary address, Roy's own). The diary needs the Brevo key too (`.\scripts\set-email-key.ps1`). 3. `.\gradlew.bat
  installDebug` to each test phone (never paste the key in chat). 4. On the phone: Help Roy test is on by default (2.13; a
  grown-up sees the notice once and taps OK); a phone where someone turned it off: the kids' whistle (or Settings > Family) >
  the gate > Help Roy test on; the dot shows. 5. Replays: PostHog > Session replay (a few minutes after a session, on Wi-Fi or
  data); events in Activity; filter by `profile_kind`. 6. End of the beta: the switch off on each phone,
  `.\scripts\set-posthog-key.ps1 -Remove`, rebuild, and in PostHog Settings > Project > Danger zone, Delete project (that
  deletes every recording and event).
- Manual checks Roy must run (phone on Wi-Fi, `adb logcat -s SharpEars:D`):
  1. First replay masked: with the PostHog key in and Help Roy test on, play a lesson as a kid and a song as Roy; in PostHog >
     Session replay every text and picture is a grey box, the corner, the brief and the names are masked whole, and there is
     no sound. If anything shows, turn the switch off on every phone before anyone else plays.
  2. Diary email: with DIARY_TO and the Brevo key in, Settings > Family > "Email Roy a daily diary" on, play, keep a
     "Something felt off" note; the diary comes once a day between 20:30 and 21:30 (or the next morning from 07:00), plain
     text, people as "kid p1", never a name; `Select-String "@"` over the log finds nothing from the app.
  3. Band sound balance on the Fold: a pop song's page > Hear the band with "Piano with it" on and off, then Play along with
     Band on, in Wait and in Perform: the drums and bass sit under the piano, on the speaker and on headphones (the band is
     silent while the mic listens, unless headphones are on).
  4. A pop song with the mic: Play along on the Yamaha (Wait, right hand, mic on): each chord heard as one group and the song
     moving on; then a Perform run to the end: the recap's stars and `pop: run pop-<id> mode=PERFORM accuracy=...` in the log.
  5. The earlier ones still stand: 2.4.0 "Turning AI briefs on" and 2.5.0's email checks.
- Fixed at integration: the style chips had no counts; the tile and the page put a middle dot between artist and year (the
  design rules forbid it) and their badge rows did not wrap on a narrow screen; nothing opened chord songs for kids or after a
  chord session; a pop run kept nothing and showed no recap in Wait; "Let's hear you play" said "Lovely playing!" over
  "Lovely playing." when it agreed (the title is now "Thanks for playing!"); a skipped or left check stored the level it was
  opened with (only the debug route could tell); a kid's placement line read "The garden, The pond and The concert hall stay
  open".
- Tests: 1415 JVM (1414 merged; PopFindTest lost its own four-chord tests to the content's rule and gained chip counts and
  the content's order, PopPlayTest gained run ids and the content's transposition, PopTitlesTest 3 new (a pop run and the
  check titled in every lookup, a week of a pop song named and never its id), PlacementTest and TesterRulesTest new
  assertions), green.
- Lint: 0 errors, 28 warnings, 9 hints (as 2.5.0; popp's song page read the window height from the configuration, the one
  new warning, fixed). `:app:compileDebugKotlin -Psharpears.posthog=true` compiles the PostHog door (quote the argument in
  PowerShell 5.1: `"-Psharpears.posthog=true"`, or it splits at the dot). APK: app/build/outputs/apk/debug/app-debug.apk,
  128,275,170 bytes (122.3 MiB), versionCode 15, 2.6.0.
- Emulator walk (5558 Fold, the debug APK over 2.5's data, then `pm clear` for a first run; touch keys, no mic):
  over 2.5's data as Roy, the Songs tab's "Songs by chords" card, Chords > Songs (All 107, the chips with counts, Kids 13,
  each sort), Wagon Wheel (difficulty 1, four chords) transposed up 3 to C with the Whole pattern, Hear the band (`pop:
  hearing wagon-wheel C WHOLE at 148 bpm`, `band: kick hat bass36` cues), Play along in Wait by touch through nine bars with
  the Band toggle on (the band's cues in the player), then the last 14 bars after a seek to the recap (three stars, +50 XP,
  `brief: owner {"e":"song","song":"pop-wagon-wheel",...,"stars":3}`, `pop: run pop-wagon-wheel mode=WAIT ... xp=50`), back
  to the page in C and Whole; as Mia (pre-reader) the kid Songs tile with animals, the kid chord list, Row, Row, Row Your
  Boat as animals; the corner's Testing rows (no diary row), Help Roy test on (`tester: help Roy test on`), the whistle's
  dot, a "Something felt off" note (`tester: note on home:SONGS (33 chars)`), no PostHog file and no device id. Fresh data:
  the onboarding's four levels, A little, touch keys; "You're all set" with "Let's hear you play"; the microphone refused;
  find a C and C D E F G by touch: the first time one task was let go (the start went gentler, Basics; the reward: three
  stars, the red tulip, `kid: placement-check 3 stars`, a StickerDrop with no lesson, no LessonDone), the second played
  through (`began at A_LITTLE (said A_LITTLE, 2 of 2)`, no second reward); Learn opening at Beginner with Basics "Skipped" and
  "You skipped these. Open any time."; Settings > Family's Piano level (the gate first), Lea added from Family (reader) and
  set to "Has had lessons" there (the workshop next, the hall's recital open as the come-back stone), Sam added (reader, "Has
  played a bit"): the pond next, the garden "passed by, open to play", the kid Songs tile with letters, the kid chord list,
  Twinkle's page in letters; with `--es known C,F,G,Am,D,Em`: "You can play 12 songs", Songs I can play, One new chord away
  ("needs G7"); a Major triads session in Chords > Daily to "Session done!" with "Songs that use these chords" (`pop: songs
  for the session's chords: dont-you-forget-about-me, wonderful-tonight, three-little-birds`) and "See all the songs you can
  play" opening Songs I can play; a second Wagon Wheel run, then You > My week: "most often Wagon Wheel ... at three stars";
  dark mode for Chords > Songs, a page, the kid tile, the kid list and page, Learn's skipped band and the check's band task;
  the cover screen (`emu fold`) with Kumbaya's page ("a sketch") in dark and light; Settings > Family's Testing rows on and
  off. Logcat: no app exception, no ANR, crash buffer empty, no "sk-or-", "xkeysib", "phc_" or "Bearer", no "@" from the
  app, no posthog line. Screenshots: app/build/screens/r26-*.png (not committed).
- Debug: `--es screen popsongs [--es chip all|hits|yacht|80s|pop|rock|country|soul|kids|holiday] [--es sort
  easiest|newest|can|one] [--es known C,F,G,Am]` (those chords known, box 3), `--es song <id> [--ei shift n] [--es pattern
  WHOLE|...] [--ei bpm n] [--ez hear true] [--ez kid true [--ez pre true]]`, `--ez kid true` with no song (the kid list),
  `--es view cards`; placement `--es screen placement --es said SOME [--ei task n] [--es inject synth:...]` (the level moves
  only when the check is played through).
- Open:
  - The four-chord badge is the content's rule, so a two-chord (I V) or three-chord (I IV V) song wears "four chords" too
    (The Wheels on the Bus, Ring of Fire). Roy decides: keep it, name it differently, or have the rule ask for all four.
  - Nothing ran against PostHog or Brevo (no keys here): checks 1 and 2. The band and the pop songs were heard on the
    emulator only: checks 3 and 4. 23 charts are sketches; Roy's ear is the check.
  - A pop run drops no sticker and counts for no quest (the brief and XP count it). The kids' chord list is the Kids style
    only (13 songs); holiday and worship songs a child knows are on the grown-ups' list.
  - "You can play" counts a chord known at Leitner box 3 (`PopFind.KNOWN_BOX`); the app's own "mastered" is box 4.
  - Placement is tuned on synthetic audio and touch keys; the band task's 60% is unproven in a real room. With the microphone
    refused the check plays on the screen's keys (walked that way here).
  - The new-kid flow's "Go" is ready before the level question is answered (it appears once "Can they read yet?" is), so a
    parent who taps Go at once gets "first time"; Family > Piano level fixes it.

## 2.7.0 navigation (2026-10-22, branch `ux-today`, versionCode 16; emulator-5558 Fold only, not on Roy's phone yet)
Roy's restructure of the grown-ups' navigation, plus his Simple / Advanced mode. Nothing new was built beyond that; the kid
home (ui/kid) is untouched and ui/kid/INTEGRATION.md did not change (the kid Songs tile still opens the kid chord list).
- Five tabs, in this order: **Today · Songs · Learn · Practice · You** (ui/HomeShell.kt `HomeTab`, labels from
  engine/nav/Nav.kt `NavTab`). Before: Songs (the old home) · Learn · Practice · Chords · You.
- Where everything moved:
  - Today (new first tab, ui/TodayScreen.kt): the header (logo, "Today", the date, the Simple pill), the pup's one greeting
    line, the one-time "Set up mic" banner (closing it is per profile; Settings > Microphone stays the way in), the Today
    card (the plan rows from DailySession's plan in Start order: "N chords due", the next lesson, a song or a two-minute loop;
    one Start walking the plan as "Your plan, part N of M"; Pup's quest as a row of three stars that opens; the goal as one
    small line), Continue (the last song, pop song or lesson, one tile; `Prefs.lastPlayed`, cleared by Reset progress) and
    Explore (Songs, Chords = Learn, Play corner = a sheet with Jam, Pup says, Clap along). The engine side is
    engine/nav/Today.kt (`TodayCard.of`, `ContinueWith`).
  - Off the old home: the header stats went into You's goal card ("This week  N min"), the family wall went to the top of You
    (shown with 2 or more profiles), My week stays on You.
  - Songs (ui/LibraryScreen.kt): the Play corner row at the top ("just for fun"), then Library | Songs by chords. Library
    keeps filters, Start here and imported songs (rename, delete). Songs by chords (was Chords > Songs) is the same list,
    chips and sorts (`popBrowseItems`); the home's pop-songs card is gone.
  - Learn: a Chords section pinned over the path (a sticky header on the page's paper): Learn chords, Games, Progressions.
    The Chords tab is gone. Learn chords (`Screen.LearnChords`) merges Daily, Lesson packs and the Dictionary (now a sheet)
    and keeps "Practise any chord" and the daily chord review line; Games (`Screen.ChordGames`) is the old Chords > Play;
    Progressions (`Screen.Progressions`). The daily chord review is also a row of Today's plan. Theory, Ear training and
    Sight-read keep their cards under the Chords section.
  - Practice: Scales and Warm-ups are the main sub-tabs; Metronome and Tuner share a third, Tools. It opens on the last tool
    used (`PracticeStore.lastTool()`, key `practice.lastTab`, per profile).
  - You: the family wall at the top, the goal card with the week's minutes, the Simple pill beside the gear.
  - Settings, six groups: Family (people, Progress), Playing (Simple mode, keys, falling notes, show wrong keys, sound,
    voice, reminder), Briefs and email, Microphone, About, Testing (last). Every switch kept its key.
- Naming, fixed once (engine/nav/Nav.kt `Names`): "Today" is the home, "Songs" is the Songs tab, "Songs by chords" its
  second half, "Learn chords", "Games" (the chord games), "Progressions", "Play corner" (Jam, Pup says, Clap along), "Tools"
  (metronome and tuner). Lines that said "the Chords tab" now say where it went (Course.kt's two captions, re-rendered:
  4 voice files new, 4 deleted).
- Simple / Advanced (Roy, mid-task): one switch per grown-up (`Prefs.simpleMode`, null = the placement decides: Never and A
  little start Simple, Some and A lot Advanced; a kid is never Simple). It is on Today's header and on You (the Simple pill)
  and in Settings > Playing. Every rule is a pure function in engine/nav/Simple.kt and Simple only filters: Learn chords keeps
  C, F, G, Am, Dm, Em (the dictionary as six pills, no key picker, qualities or inversions; the packs cut to those chords;
  the drill draws from them), Games keeps Build it and Hear it, Progressions keeps the plain-triad ones (I-V-vi-IV and
  I-vi-IV-V: only two exist), Songs by chords keeps four-chord and difficulty-1 songs with Whole and Halves, Practice keeps C,
  G and F major and one warm-up and hides Tools and arpeggios, Learn hides Theory, Ear training and Sight-read (the path
  stays), the player keeps hands, modes, play, the timeline and the mic and puts loop, speed, transpose, metronome, chords
  and duet in one More sheet, Settings shows Family, Simple, Sound, Voice, Reminder and Microphone. Each place ends on a
  quiet "Show more" (ui/SimpleMode.kt `SimpleMore`; "Show all settings" in Settings) that shows the rest once and then
  offers "Switch to Advanced?". Today's plan and the Learn badge count the Simple chord curriculum.
- Tour and What's new (engine/nav/Welcome.kt, ui/WelcomeTour.kt): grown-ups only, per profile. What's new once per
  versionName (at most three lines, `Welcome.WHATS_NEW`, filled for 2.7.0), then a skippable three-card tour with the pup
  that switches tabs as it goes ("Today is your plan", "Songs is everything you can play", "Learn is the road, with chords at
  the top", the third naming Simple and Advanced). A new grown-up sees the tour after placement and no What's new; a kid
  sees neither.
- Debug (debug builds only): `--es screen today`, `songs [--es section chords]`, `learnchords [--es tab
  daily|dictionary|practice]`, `games [--es game <id> --ei level n]`, `progressions`, `practice [--es tab
  scales|arpeggios|warmups|metronome|tuner]`; the old `chords [--es tab ...]` routes still open the new places. `--ez welcome
  true` shows What's new and the tour again; `--es simple on|off|default` sets the profile's switch.
- Tests: 1454 JVM, green (1415 before): NavTest (every Screen route reachable from the five tabs, the tab order and names),
  TodayTest (the plan's composition, Continue), WelcomeTest and WelcomePrefsTest (once per profile and version, kids never,
  Simple kept per profile), LastToolTest, SimpleTest (the default from placement, each place's rule, the copy rules),
  SimpleWiringTest (each screen asks its rule), plus SettingsWiringTest, TesterWiringTest and PracticeStatsTest additions.
- Lint: 0 errors, 28 warnings, 9 hints (as 2.6.0). APK: app/build/outputs/apk/debug/app-debug.apk, versionCode 16, 2.7.0.
- Emulator walk (5558 Fold, as Roy over 2.6's data, Lea and Sam kids; touch keys): What's new then the tour in light and
  dark; Today's Start walking the plan (chords, lesson, song), Continue after Twinkle and after Ring of Fire, the Explore
  tiles and the Play corner sheet; Songs by chords in Songs (the sort kept after Back from a page); Learn's Chords section
  opening Learn chords (dictionary sheet, Practise any chord), Games and Progressions; Practice Tools and a restart reopening
  the Tuner; You with the wall; Settings' groups; every tab in dark and on the cover screen (`emu fold`). Simple: Today and
  You pills, Learn's Show more and Switch to Advanced, Learn chords with six chords and cut packs, Games two, Progressions
  two, Songs by chords 42 songs and a page with Whole and Halves, Practice C/G/F and one warm-up (Show more brings Tools
  back), the player's More sheet, Settings' essentials and Show all settings, dark and cover. Logcat: no app exception, no
  ANR, crash buffer empty. Screenshots: app/build/screens/ux-*.png (not committed).
- Fixed on the walk: BoxWithConstraints under an intrinsic-height Row crashed Learn (the width is read outside it now);
  "Progressions" broke over two lines on the cover (the tiles stack there); Learn opened scrolled past the Chords section
  (now pinned).
- Open:
  - Only two progressions are plain triads, so Simple's Progressions shows two, not three.
  - Simple cuts song packs to the six chords, so "Chords of Moonlight Sonata" can show one chord (Em). Roy decides: keep,
    or drop a song pack that loses chords.
  - Simple's Progressions keeps the five key pills (C, G, F, D, A); D and A use chords outside the six.
  - Continue for a lesson reopens the last lesson opened, done or not.
  - The double open on a debug cold start with extras (seen before 2.7) is unchanged.
## 2.7 the kid arcade (2026-10-22, branch `arcade`, emulator-5554 only; version not bumped, the integrator does)
Roy: "games where they play keys and pop balloons, or play keys that make things grow or build; not only lessons but games
that help them remember what key is where, work their dexterity, and potentially learn songs." Nine games behind a Games
tile on the kid's Play sheet; ui/arcade/INTEGRATION.md has the files, the round's end, the entries and what to check
against the adult navigation branch.
- Rules (engine/arcade, JVM): two shapes of round. Streams (Balloon pop, Feed the pup, Boop the moles): targets on a clock
  that go by on their own; two gone by in a row light the next keys. Calls (Grow the garden, Build the tower, Frog hop,
  Fireworks, Song painter, Rainbow bridge): each line shown by the pup first, then heard note by note; a slip or a quiet
  beat is a stuck beat (lit, then the pup plays it, then let go). Rounds 60 to 90 s; stars from `ArcadeStars` (streams 75%
  and 45% of targets; the tower the clouds; calls 85% and 55% of notes played by the kid plus the lines asked); levels 0 to
  4 (a song a level for the song games) move up on three stars and down under a third played; keys white (the moles add
  black keys at level 3), C3 to C6, at most 12 a round, strict.
- Unlocks: Balloon pop, Grow the garden and Feed the pup at once, then one more every 40 ledger sparkles after the hub's
  first open (`ArcadeUnlocks`). A round counts like a song in the sparkles ledger (no drop); its time is practice; the
  game's sticker (9 new, LevelStickers page "arcade", placeholders from gen_stickers.py) on its first three stars.
- Quest: every other day one open game replaces "Copy the pup three times" (QuestKind.PLAY_GAME). Brief: BriefEvent.GameRound,
  Stats.games, FactKind.GAMES ("Played Frog hop to three stars this week."), ToyKind.ARCADE; Prompts.VERSION 3.
- Voice: 49 new kid lines at 0.85 (3710 in the catalog), none deleted.
- Debug: `--es screen arcade [--es game <id> [--ei level n] [--el seed n] [--es inject synth:...] [--ez bot true] [--ei stars 1|2|3]]`
  (bot: the screen plays the right keys as touches).

## 2.8 arcade keys and the Play corner (2026-10-22, branch `arcade-keys`, docs/PLAN-2.8.md sections 2 and 3; version not bumped)
- Random keys: level 0 of Balloon pop, Feed the pup, Build the tower and Grow the garden (`ArcadePlans.THREE_KEYS`) rolls its
  three keys per round from the white neighbours of the octave (`ArcadeKeys.threeFrom`: C D E, D E F, E F G, F G A, G A B,
  A B C) with the round's seed, so a replay of a seed is the same round. A game's first round for a kid keeps C D E
  (`ArcadePlans.plan(..., first)`, MainActivity's `firstRound` = the game's `GameRecord.rounds == 0`; chosen per game, which
  also keeps the very first arcade round C D E). The garden walks its written C D E steps on the rolled three. From level 1
  the streams' first pass (each key once) is shuffled; the demo still shows the keys low to high. No arcade line or caption
  names keys (the demo plays and lights them, the badges follow), so nothing else changed. Tests: ArcadeRulesTest (50 rolls
  give more than one three, the first round, replay, the shuffle), ArcadeHearingTest (every rolled three is heard).
- Play corner: Roy's "Play corner." that did nothing was not reproduced on the Fold emulator by touch (Simple and Advanced,
  inner and cover screens, normal and large text, animations off, a fold or rotation with the sheet open, long presses):
  Today's tile opened its sheet and each toy every time; the Songs and sheet titles are plain headings; the tour line is text
  in the tour card. Hardened instead: Today's tiles come from `NavGraph.TODAY_TILES` (name to place, `Names.CHORDS` added for
  the literal "Chords"), NavTest checks every tile Today draws is a `Names` constant whose place is in Today's `OPENS` and has
  a tap; the sheet counts any hiding as a close (so the tile can never be left marked open), and the tile logs
  `today: play corner opened, was marked open: ...`, `closed`, `-> <toy>`. If Roy sees it again, logcat or the tester replay
  shows which.
## 2.8 three layouts (2026-10-22, branch `layout-3`, emulator-5558 Fold only; version not bumped, the integrator does)
docs/PLAN-2.8.md section 5. 2.7's one Simple switch became three layouts per grown-up: **Simple** (the first steps, exactly
2.7's Simple), **Advanced** (lessons, songs and practice) and **Full** (everything, 2.7's Advanced).
- Engine: `enum class Layout { SIMPLE, ADVANCED, FULL }` (engine/nav/Layout.kt: titles, card lines, the chooser's question and
  note, wire names); every rule in engine/nav/Simple.kt takes a `Layout`. `Simple.layoutOf(kid, chosen, level)`: a kid is
  always Full (nothing cut, never asked), else the choice, else the level's default (Never and A little Simple, else Full).
  `Simple.asks(kid, chosen)`: a grown-up with no choice. `Simple.cuts(place, layout)` says which places a layout cuts.
- Advanced = Simple plus: Learn's side rows (Theory, Ear training, Sight-read; the path was never cut), Practice in full, every
  song by chords, the song packs whole in Learn chords ("Chords of <song>": the generic packs, the dictionary and the drill keep
  the six chords), Major or minor in Games, Quarters and Broken on a song page, the loop and speed back on the player's bar
  (transpose, metronome, chords and duet stay in More), and Settings' Keys, Falling notes, Show wrong keys and Briefs. Still
  cut in Advanced (each with "Show more"): Learn chords, Games, Progressions (the two pop ones), song patterns, the player bar,
  Settings (Progress and About).
- Prefs: `Prefs.layout: Layout?` (key "layout", wire name) replaces `simpleMode`; read-time migration: an old `simpleMode` true
  reads as Simple, false as Full, absent is null (asked). The first new choice removes `simpleMode`.
- The launch chooser (ui/LayoutChooser.kt): in MainActivity's grown-up Home branch, before HomeShell, while `Simple.asks` is
  true: the pup, "How much do you want on screen?", three cards (a small page with one, two or three lines lit, the name, one
  line), "Change any time on You or in Settings." A tap saves and the tabs open (What's new and the tour after it). It is not a
  Screen of its own (NavGraph unchanged), so it catches a launch, a profile switch and the return from a newcomer's first
  lesson alike. Kids never reach it (their home comes first).
- UI: ui/LayoutMode.kt (was SimpleMode.kt): `LayoutMode`/`LocalLayout` (was SimpleMode/LocalSimple), `LayoutPicker` (three
  segmented buttons: Settings > Playing > Layout, and a place's "Show more" offer), `LayoutPill` (Today's header and You: the
  layout's name, a tap opens a menu of three), `LayoutMore(place, ...)` (was SimpleMore; draws nothing where the layout cuts
  nothing). A change is logged as `Briefs.setting("layout", "<wire>")` and the brief says "The layout was set to Advanced.".
- Copy: the tour's third card and What's new 2.8.0 (one line) name all three.
- Debug: `--es simple simple|advanced|full|unset` (or `--es layout ...`; 2.7's on|off|default still read as simple|full|unset).
- Tests: LayoutTest (was SimpleTest: one row per place part per layout, cuts agree with each rule, copy rules), LayoutWiringTest
  (was SimpleWiringTest), WelcomePrefsTest (the layout per profile, the 2.7 switch carried over), NavTest (the chooser sits
  before the tabs, after the kid home).
## 2.8 one email place (2026-10-22, branch `email-one`, emulator-5558 Fold only; version not bumped, the integrator does)
docs/PLAN-2.8.md section 1. Roy: "the address is for the parent, not the child. One address, confirmed once."
- Settings > Briefs and email is the one place (ui/brief/email/BriefsAndEmail.kt, was the per-child EmailSettingsScreen.kt):
  the family's address with Send code and the six-digit code (the old page's steps, no child header), then one row per kid
  (avatar, name, Preview; Daily switch; Weekly switch with the weekly slot, a tap opens the WeeklySheet, still the weekly
  notification's slot), then Sending (mobile data, Stop all emails) and BriefAiSettings at the bottom. Simple shows it
  (`SettingsPart.BRIEFS` in `Simple.SETTINGS_ESSENTIALS`). Family > child lost "Email the brief"; the parent brief's Email
  button opens the same composable as a full-screen dialog (`EmailDialog(kids)` > `BriefsAndEmailPage`); a row's Preview
  opens `EmailPreviewDialog`, which gained "Send me this email now" (EmailJob.sendTest) once the address is confirmed.
- Gate: as before (the per-child page was Gated). The email part shows after "Open email settings" passes the gate (at once
  when it is open, so inside the brief's dialog); every change guards again; BriefAiSettings stays visible.
- Storage (engine/brief/email/FamilyEmail.kt, data/EmailSettings.kt): `EmailPrefs` is two records in email.xml, the family's
  (`email.family`: address, verified, code, tries, firstSent, the first emails' sends) and each child's (frequency from the two
  switches, chosen, last daily and weekly, held, sends for the caps). `load(first)` joins them into the view EmailSchedule,
  EmailRound and EmailSender read unchanged. The first email (the code) goes for one child only, `FamilyEmail.lead`: the first
  kid whose emails are on, else the first kid. Caps stay per child. Stop removes the address and keeps the switches.
- Migration (`EmailSettings.migrate`, once, when the job or the section first reads): the first kid with a confirmed address
  gives the family its address and confirmation (nothing is confirmed again); with none confirmed, the first code waiting
  moves (it still works); a kid who had an address keeps their switches and history, their emails now go to the family's
  address; once an address moved, a profile with no address is switched off (nobody gets emails they did not get); no
  child's record keeps an address. Nothing moved: nobody is switched off and a new kid starts Weekly on, as before.
- Emails say "Settings > Briefs and email" (the welcome's code line and its switches, the footer); privacy page and onboarding
  say Settings, Briefs and email. Snapshots in app/src/test/resources/email re-pinned (only those lines changed).
- Debug: `--es screen email` now shows the whole page; seeds as before plus `--es seed old` (2.7's per-child address on
  `--es child`, moved as the page opens).
- Tests: 1499 JVM, green. New FamilyEmailTest (split, join, lead, migration), EmailSettingsTest rewritten (family store, switches,
  migration once), EmailRoundTest (three kids, one code), SettingsWiringTest (one form), EmailFlowTest and EmailBriefTest copy.
  Lint 0 errors.
- Emulator (5558 Fold, over Roy, Lea and Sam): a 2.7 email.xml with Sam confirmed (daily) became the family's address on the
  first start (`email: one address for the family now (moved from a child)`), Lea switched off, Sam's Daily on, the Simple
  Settings showing the section; Lea's two switches on (email.xml: BOTH, no address in her record); her Preview with "Send me
  this email now" refused kindly on this keyless build (`email: WEEKLY ... for p1 not sent: NO_KEY`); the gate shut: the
  section's "Open email settings" asks it; Family > Lea without "Email the brief"; the parent brief's Email opening the same
  page. Logcat: no crash, no "@" in the app's lines. Screenshots: app/build/screens/email1-*.png (not committed).
  Another agent was driving 5558 at the same time (installs at 15:43 and 15:53); a walk there may meet the other branch's APK.
## 2.8.1 My songs (2026-10-22, branch `midi-import`, versionCode 20; emulator-5558 Fold only, not on Roy's phone yet)
Roy: pop songs (Michael Jackson first) as easy melodies to play; the app ships nobody's melody, so the learner brings a .mid
and the app makes it a lesson-grade song.
- Songs > Library opens on **My songs** (after Start here): the songs added from files, then the older imports (files/user,
  Alicia). "Add a song from a file" (SAF OpenDocument: audio/midi, audio/x-midi, audio/mid, application/x-midi, then */*);
  the bytes are read once (at most 512 KB, `MySongs.MAX_BYTES`) and the URI is never kept. A file that is no song gets a kind
  line ("That file did not work": not MIDI, no notes, only drums, too big, could not open). Then the title dialog
  (ui/MySongDialog.kt): the title the file suggests (editable), "The tune has N notes.", and when a left hand was found
  Melody only (default) or Both hands. Rows: hands as the subtitle, overflow or long press for Rename and Delete (one
  confirmation). Every layout shows the section and its button (`Simple.songsShows`, `SongsPart`).
- Easy mode, engine/MySongs.kt (pure, MySongsTest): the tune is the (track, channel) line, channel 10 never, that moves
  between pitches most and sits highest (score: moves over the most moves plus mean pitch over the spread, at least 12); a
  track named Melody, Vocal, Voice, Lead (not a choir, pad or bass) wins outright; notes under half a 16th go; starts snap to
  the nearest 16th, one note a 16th (the top; the left hand's bottom), a note starting more than a 16th under a held one
  goes, each note ends where the next begins; the line moves by octaves into G3..C6 (left C2..B3) leaving the fewest
  outside and nearest F4 (left C3), the rest fold in; the left hand is the lowest other line at least 5 semitones under the
  tune; an intro without the tune is cut to the bar the tune starts in; one steady tempo, the file's main one, capped at
  100 bpm (Twinkle, Ode to Joy and Mary's tempo); no sections. Title: the conductor's (or only track's) name when it reads
  as one, else the file name (slugs as words, capitals when it had none, " - " as a comma). Id: the suggested title's
  letters and 6 hex of the bytes' SHA-256 ("fur-elise-1c12c2"), so the same file again replaces itself and keeps its stars.
- Storage (data/SongRepository.kt): files/songs-import/<id>.mid plus the phone-wide preference file "mysongs" (ProgressFiles
  .NAMES and ProfileFiles.SHARED): the list as MiniJson and each song's bytes in base64, so the progress export carries the
  songs and an import writes missing files back (`mine()`). `all()` holds them, so the player, Continue, Today's plan,
  stars, trouble bars, stickers and the brief's titles need nothing new. SmfParser gained `read()` (SmfData: notes with
  track and channel, track names, tempo map) under `parse()`.
- What's new 2.8.1 (one line). Tests: MySongsTest (a made-up two-track file built in the test, Twinkle through whole, the
  ranges and tempo against the built-in songs), MySongsWiringTest, LayoutTest and LayoutWiringTest rows,
  ProgressFilesCoverageTest (songs-import, mysongs), ProfilesStoreTest, WelcomeTest.
- Emulator (5558 Fold, over Roy's data, Simple): fur-elise.mid pushed to Download and added through the picker (413 tune
  notes of 517, 328 left), played in Listen and to the end in Wait by touch (three stars, a sticker, the brief's SongRun
  under the new id), My week names "Fur Elise", rename, delete (file and copy gone), added again with Both hands (the
  stars came back), a JSON file refused, the section in Advanced and Full, dark mode. Screenshots:
  app/build/screens/mysongs-*.png (not committed).
- Open: My songs is the phone's shelf (every grown-up on the phone sees it, like the older imports), not per profile.
  A restore from a backup made before 2.8.1 clears the list (restore replaces every shared file); its files stay as
  orphans. The tile art cache keeps the first art when a song is added again with other hands.

## 2.8.3 MIDI hardening (2026-10-22, branch `midi-hardening`, versionCode 22; JVM only, no UI change)
Security review finding 4 (docs/SECURITY-REVIEW-2026-10-22.md, untracked): a malformed MIDI file could hang or crash the
player and burn CPU at every launch. Every bound below holds whatever the bytes say.
- engine/SmfParser.kt: files over `MAX_BYTES` (512 KB) refused; at most `MAX_TRACKS` (128) tracks read; a time signature
  only when 1..32 beats over a power of two 1..32, else it is left out (4/4 stays); tempos held to `MIN_BPM`..`MAX_BPM`
  (20..300), a zero tempo still ignored; the song ends at `MAX_SONG_MS` (20 minutes: later notes and markers go, held
  notes end there) and keeps its earliest `MAX_NOTES` (20,000) notes in file order; at most `MAX_MARKERS` (256) markers,
  names and markers cut to 128 characters. TempoClock works in Double (the Long product wrapped) with a binary search
  (a linear search per note was quadratic in tempo changes), and has the inverse `tick(ms)` for the length cap.
- engine/MySongs.kt: `MAX_BYTES` is the parser's; the easy song also stops at 20 minutes at its slowed tempo
  (`easyLines`), so a fast file slowed to 100 bpm cannot triple in length; the scan counts the capped tune.
- engine/Metronome.kt: bounded by itself: tempo held to 20..300 (NaN as 120), a time signature music does not have counts
  as 4/4, so a beat is 25 ms to 12 s; one call clicks at most `MAX_CLICKS` (64), a longer span clicks nothing; times past
  `MAX_TIME_MS` click nothing. Fix found by the new test: a frame starting a hair after a beat clicked it twice (the
  start's tolerance was in beats, the end's in ms); both ends now use `from - 1e-9 <= beat < to - 1e-9`.
- engine/Lessons.kt `labelBarsAligned`: at most `MAX_LABEL_BARS` (4,000) bars, none when a bar is under 10 ms or not
  finite; a sweep (each note adds its edge bars once and the bars it holds through as one run) replaced the per-bar filter
  of every note (bars times notes). Same output: LessonsTest checks every bundled song, every progression in every key and
  60 random songs against the old code. A 20-minute 1/32 song of 20,000 notes at 300 bpm labels in a few ms.
- data/SongRepository.kt: the older import (Alicia's unlock) reads at most 512 KB like My songs and refuses more with
  My songs' line; `load` refuses a stored file over 512 KB unread; a backup's base64 copy over 512 KB is not written back.
- MainActivity: the launch pass logs `song pack <id> skipped: ...` per bad song and `song packs: N songs read and
  labelled in T ms`; Today's plan leaves out a Continue song that does not load (it opened unguarded in the session part).
- Tests: MidiFuzzTest (200 seeded inputs: noise, random events, damaged songs, songs with a hostile track; plus cuts of every
  bundled song, through SmfParser, MySongs, the labeler and the metronome: refused the designed way or bounded, each
  under 5 s, in practice 80 ms at most), SmfParserTest (odd time signature, zero and extreme tempos, huge delta, giant note
  count, 40,000 tempo changes, the clock both ways, 128 tracks, 512 KB), MetronomeTest, LessonsTest, MySongsTest (a 300 bpm
  file stops at 20 minutes), LibraryContentTest (512 KB).
- Verify: 1553 JVM tests, all green but PopPrivateTest.privateSongsMustNotShipPublic (red by design on a keyless worktree);
  lint 0 errors, 29 warnings, none in the changed files; assembleDebug versionCode 22, 2.8.3. No emulator walk (no UI change).

## 2.8.4 grown-up QA fixes (2026-10-23, branch `qa-grownup`, versionCode 23; emulator-5558 Fold_QA_GU only)
The grown-up side of docs/QA-2.8.3-grownup.md (untracked): 14 ranked defects and the copy nits. The kid side is branch qa-kid.
- D1 (ui/PlayerScreen.kt `LandscapeLock`): on the Fold's inner screen Android 16 overrides orientation requests, and the
  player's reset to UNSPECIFIED was dropped there (the window manager compared it with the overridden value, already
  UNSPECIFIED), so the stored SENSOR_LANDSCAPE outlived the player and the cover opened sideways after a fold. The release
  sets USER then UNSPECIFIED; players are counted; MainActivity.onConfigurationChanged releases it on every display change
  (smallest width) while no player holds it. Log `orientation: released (...)`.
- D2 (engine/brief/ai): week 4,000 tokens, answer 1,200; `AiRequest.retryTokens`: a reply with finish "length" (empty or cut
  mid-way) is `AiCallException.Kind.CUT_SHORT` and is asked once more with twice the cap (day, week, answer; at most two
  attempts a call, `AiRequest.attempts`; BriefLimits.answerMs 26 s). Then the templates write it, marked "Written on the
  phone". The reply's usage block is logged (`finish: length, N tokens, M thinking`).
- D3 (engine/brief/ExportLayout.kt): `ExportBlock.Text.first` marks a paragraph's first wrapped line; the PNG and PDF draw a
  bullet's dot there only.
- D4 (AiReplies): every whole number in an AI fact must be in the findings' encoding or 0..7 (`AiReplies.SMALL`, day counts);
  a fact that fails gives way to the template writer's fact at its place (`AiWriter.phoneFacts`, wired in data/BriefAi.kt),
  or is dropped. Logged as `fact N: a number not in the findings (57), the phone's fact stands in`.
- D5 (MainActivity, engine/DailySession.kt): a grown-up's Practice today ends on "Done for today!" and the summary only when
  `SessionPlan.through(done, skipped)`: every part played or passed over with the interstitial's Skip (a chord part with
  none answered counts as skipped). Left part way (Back in a part, End for today, Back on the line), Today keeps the plan and
  Start (`daily: ended part way, ...`). Minutes are the practice the session added (`Screen.Daily.practiceAt`), whole as the
  goal line counts them; the player writes its seconds before Back, the chord part before it ends. A kid's session ends as
  before. Under a minute: no minutes in the summary, no Practice chip.
- D6 (engine/nav/Simple.kt): Simple's Songs by chords keeps difficulty 1 or 2 in C, G or F major or A, E or D minor
  (`Simple.easyKey`): 35 of 107.
- D7 (engine/ReminderPlan.skip, reminder/Reminder.kt): no reminder once today's goal is met or today's plan is done.
- D8: rename dialogs and the My songs title dialog start with the caret after the text (`ui/MySongDialog.kt caretAtEnd`).
- D9: the lesson part's arrow and Back go back to that part's line, held (no countdown: `Screen.Daily.held`,
  `Interstitial(countdown = false)`), labelled "Back to your plan"; a finished lesson goes on.
- D10 (engine/MySongs.kt): a file named .mid, .midi or .kar, or starting "MThd", that does not read is `Problem.DAMAGED`
  ("It may be cut short or not a MIDI song."); other files keep the extension line.
- D11: the outfit reveal and the recap's drop scroll themselves into view for kids only; a grown-up's recap stays on its
  stars, accuracy and XP.
- D12 (ui/family/ProfilePicker.kt): with the keyboard up and a name typed, "Who is this for?" and its answers scroll into view.
- D13 (ui/brief/BriefEntries.kt `OneBriefAtATime`): one brief dialog at a time; the newest takes the slot (watched with
  snapshotFlow from after it took it) and an older one closes itself.
- D14: Settings' scroll and "Show all settings" are kept in MainActivity (`openSettings` resets them) and outlive Privacy,
  Licences and Mic setup.
- Nits done (numbers as in the report): 1, 2, 3, 4, 6 (Practice in the centred 720 dp column), 7, 8, 9, 11, 12, 13, 15, 16,
  17, 18, 19, 20, 22, 23. Left for a design decision: 5 (three celebrations after the check), 6's "Scales" tab over the
  Scales | Arpeggios toggle and the pills running off the edge, 7's twelve-arc ring in Simple, 8's Show more above the path,
  10 (song packs' chords come from labelling both hands, with sevenths), 13's title truncation, 14 (the finger number over
  the key label), 21 (the brief's pinned header), 24 (the cover's lane height).
- Tests: 1568 JVM, all green but PopPrivateTest.privateSongsMustNotShipPublic (red by design on a keyless worktree). New:
  OpenRouterTransportTest (cut short, retry, one more try in all), WriterChainTest (cut short falls to the phone, caps),
  AiRepliesTest (numbers), ExportLayoutTest (bullets), DailySessionTest (through, minutes), ReminderPlanTest (skip),
  LayoutTest (Simple's songs), MySongsTest (DAMAGED), QaWiringTest (D1, D8, D11 to D14 from the sources). Lint 0 errors,
  29 warnings (as 2.8.3), none new.
- Emulator (5558 Fold_QA_GU, over the QA's data, touch): a song on the inner screen, Back, fold: the cover in portrait
  (requestedOrientation UNSPECIFIED after Back); Practice today: the lesson's arrow back to its held line, a run left in the
  song part ended part way with no celebration, a run through (chord, Skip, Skip) ended "Done for today!" with "1 chord."
  beside "5 of 10 min today"; My songs rename typed after the title; Settings back from Privacy at About with Show all kept;
  the new-person form with the keyboard up showing "Who is this for?"; My week then the brief door: one brief, one Back.
  Screenshots: app/build/screens/d*.png and nit*.png (not committed).
## 2.8.3 QA, kid side (2026-10-23, branch `qa-kid`; version not bumped, qa-grownup's branch bumps to 2.8.4)
docs/QA-2.8.3-kid.md (untracked): two hours of kid play on a wiped Fold emulator found 6 defects worth fixing, 7 lesser
ones and 12 polish nits. Fixed here, in severity order:
- Show Mum (defect 1): the hold alone still opens the session note (reading is the point), but every action in a brief
  asks the real gate itself: `guardBrief` (ui/brief/BriefPage.kt; a child's brief always unless the gate is open, a grown-up's
  own week while a kid plays) wraps Refresh, Send (the pill and the export's Send), Ask (typed, starters, the microphone),
  the cards, Undo, Email and the weekly time. Sheets step aside while the gate shows (their window covers it). Closing Show
  Mum shuts the gate. BriefWiringTest reads every button of the brief's three files.
- The launch picker (defect 2): with a kid in the family a grown-up's tile and Add someone ask the gate
  (`ParentGateRules.pickerAsks`); a kid's own tile never does. The gate now waits after three wrong sums in a row: 30 s,
  60 s, 120 s, doubling, at most ten minutes ("Try again in N seconds.", counting down, the pad off), forgotten on a pass or
  a day after the last wait (`ParentGateRules.Lockout`, kept in its own prefs file "gate", never in a backup).
- A kid's song recap (defect 3): the recap Dialog hosts its own ParentGateHost, and a gate left asked goes with the recap.
- Playground stages (defect 4): a key touched during the pup's demo counts once the demo has played it
  (`StageRounds.earlyTouchMayCount` / `takesEarly`, `found(early = true)`); anything else in a demo is no try, so an early
  touch can never let a round go. The mic stays deaf through a demo as before.
- Find all the Cs (defect 5): on a touch keyboard every C it has is all there are (`QuestEvent.NotePlayed(touchKeys)`: the
  Jam's C4 and C5); Cs found on a stage and Cs played right in the player (Where C lives' every C, a song) count for kids.
- Pup says (defect 7) opens on `PlayLines.LISTEN_FIRST`, the recorded "Listen first, then copy me."
- Weekly brief (defect 10): no alarm while the phone refuses notifications (`WeeklyPlan.notifies`); the setting reads
  "Off, notifications are off on this phone" with Open notification settings; the alarm comes back when they are allowed.
- Lesser: a recreate on an arcade finish reopens the games (defect 8); finish and cheer-bar buttons ignore taps in their
  first 900 ms (`SettleTaps`, defect 9); a concert retry keeps its song (`LocalStageMemo`, defect 11); arcade practice
  counts only while keys come (`ArcadeTime`, 8 s a key) and a round with no key played earns no sparkles, quest star or
  brief line (defect 12). Nits: the sticker tray only under the album, no hand or mode words on a pre-reader's song bar, an
  arrow on a kid's Next, the outfit bar's repeated words gone, a letter hunt glowing in the key's colour, "Hi, Mia!" clear
  of the map's top fade. Nit 7 (the recap's "Next:" naming the same song) is qa-grownup's fix ("Once more: <song>").
- Not done: defect 6 (the AI's "finish: length") is qa-grownup's; defect 13 (My stickers silent) needs new recordings
  (about 100 wardrobe lines; scripts/render_voice.py with Kokoro); nits 4 and 5 (map layout), 8 and 12 (by design).

## 2.9 retention (2026-10-24, branch `retention`, versionCode 24, 2.9.0; emulator-5558 Fold_QA_GU only)
Roy: "make the app better and more engaging and keep user retention". Three mechanics the app lacked, and the numbers to judge
them. Kid-safe throughout: no guilt, no pressure, no countdown a child can see.
- Rest day (engine/PracticeStats.restDays, streakRun, streakWords): a single missed day between two practice days keeps the
  streak, automatically, at most once in any seven days (a rolling window, given oldest first); yesterday reads as a rest day
  while today is still open. A rest day holds the streak and never adds a day. Streaks.compute spends a rest day before any
  of 2.0's earned freezes (they stay, for a second gap in the week or a gap of two days); StreakResult.restDays and
  restInStreak. Shown plainly: You's streak line "3 days, with one rest day. Kept for today." and a sleeping paw (a paw with a
  crescent moon, ui/Retention.kt drawRestPaw) with "Rest day, your streak stays" under the week's dots; PawWeek's strips (the
  kid paw calendar, the goodbye, the family wall); the brief's seven-day strip (DayStat.rest, from the days its paws fill, and
  the PNG and PDF export); Today's greeting ("Yesterday was a rest day. Ready when you are.", "6 days, with one rest day. Let's
  keep it going.").
- Comeback (engine/Comeback.kt): back after three or more full days without practice, nothing played yet today, once per
  return (PlayStore.comebackGreeted, the return's last-played day). A kid: a card over the map, the pup dancing, "You're back!
  Yay! Let's play one you know." and Play: one stone they know (of the last twelve walked, the most stars, the earlier on a
  tie). A grown-up: "Welcome back" on Today (the greeting says it too, never a word about the streak) with Start: the last
  clean song (three stars, not Listen) from the brief's log at 0.75x in wait mode, in the hands of that run, for three minutes
  (PlayerStart.speed, timeLimitMs), or the last clean lesson again; nothing new. Logged as BriefEvent.Comeback ("comeback",
  the days away) and praised by the brief (PraiseKind.CAME_BACK: "Back at the piano after four days away.").
- Tomorrow's surprise (engine/world/Surprise.kt, World.wrapGift and openGift, WorldState.gift): on a kid's finish screen once the
  day's goal is met (a lesson's celebration, a song's recap, an arcade round, Done for today), a wrapped present, "Something
  for tomorrow" (the pup: "Something for tomorrow! A surprise from me."). One a day, never two waiting, and it opens only on a
  later calendar day: on the kid home it floats over the buttons, "Your surprise is ready!", and a tap opens it (the lid flies
  off, sparkles): a sticker 45 (a drop, DropSource.GIFT), 25 sparkles 40 (Ledger.bonus; the next outfit's ring shows how
  close), something to wear 15 (a practice-track set the kid has not got, "Keep it on?"), rolled from the world's seed and the
  wrap day; an outfit with nothing left becomes sparkles. The owner's reminder says "Your surprise is ready." on such a day,
  even after the owner's goal (ReminderPlan.text and skip, surpriseReady). Grown-ups get no gift: their finish screen's line
  names tomorrow's next thing from the plan (engine/Tomorrow.kt: the Continue song's hands tip, "Tomorrow: the left hand of
  Twinkle", then the next lesson, then the song again), above the drop so it stays in view. One slot for all of it:
  ui/Retention.kt `TomorrowSlot` under `LocalRetention` (MainActivity).
- Measurement: `Tester.retention` (analytics/Tester.kt, names in engine/tester/Retention.kt) sends `comeback_shown`,
  `comeback_played`, `rest_day_used` (once per rest day, when the day after it was played), `surprise_wrapped` and
  `surprise_opened`, each with `profile_kind` kid or adult only; logcat `retention: <event> (<kind>)`. Findings.Stats gain
  `daysBackThisMonth` and `longestGap` (Insights `Habits.of`: days before the first event, and today while unplayed, are no
  gap); the week's template habits section opens on "The piano came out on three of the last seven days, the longest gap three
  days. Played on six days this month." (SectionBank.BACK; it stands in for the days-practised fact). The AI prompt names both
  fields, the rest day and CAME_BACK (Prompts.VERSION 4, snapshots re-pinned). You (grown-ups): "Days played this month: N"
  under the week's dots. analytics/INTEGRATION.md says how to read the events.
- Debug clock (data/AppClock.kt): `--es today 2026-10-28` (debug builds only, also through onNewIntent) moves the app's today
  for the life of the process: the practice log, streaks, Today, the kid home, the gift, the comeback and the brief's events
  and window (Briefs.clock, BriefEnv.now) all read it. The emulator's clock cannot be set (`adb shell date` refuses without
  root on the Play image). File-name stamps and alarms keep the real clock. Walk recipe: force-stop, then `am start ...
  --es profile <id> --es today <day> [--ei practice <min>]` per day; `--es lesson first-song --ei step 3` (two taps on Next)
  finishes a grown-up lesson, `--es lesson playground-11 --ei step 2` a kid's, `--es screen arcade --es game balloons --ez bot
  true` plays a round by itself (press Home before the next day, so the session ends with its practice for the brief).
- Voice: 7 new kid lines (engine/RetentionLines.kt) recorded at 0.85 (3717 files).
- What's new 2.9.0: three lines (rest days, the comeback, tomorrow and the kids' surprise).
- Tests: RestDayTest (one gap kept, the window, two gaps, a gap of two days, today open, the strip, the week line),
  ComebackTest (the three-day rule, once per return, the stone and the piece), SurpriseTest (once a day, never two waiting,
  the next day only, the table's weights, each prize, the outfit fallback, saving), TomorrowTest (the line, the events' props),
  RetentionBriefTest (the event on the wire, the praise, the habits numbers and line, the strip's rest day), RetentionWiringTest
  (every finish screen, the homes, the strips, the reminder, the debug clock), ReminderPlanTest and WelcomeTest additions;
  GoalsTest and PracticeStatsTest moved to the rest-day rule. 1621 JVM tests, all green but
  PopPrivateTest.privateSongsMustNotShipPublic (red by design on a keyless worktree); lint 0 errors, 29 warnings (as 2.8.4).
- Emulator walk (5558, Roy and Mila p1, faked days): Roy back on 27 Oct after the 23rd (Welcome back, Twinkle at 0.75x in
  wait), the 27th and 28th played, the 29th missed, the 30th opened ("Yesterday was a rest day"), then played (You: "3 days,
  with one rest day", the moon paw, "Days played this month: 4"; `rest_day_used`); Mila seeded on the 25th and back on the
  29th (the card, "High and low"), the goal and an arcade round (the gift wrapped), the 30th (ready over the buttons; opened:
  25 sparkles opened the sunglasses), a lesson to the goal (wrapped on its celebration), the 31st (opened: sparkles and the
  party hat); Roy's lesson finish after the goal ("Tomorrow: the left hand of Twinkle, Twinkle, Little Star"); Roy's week of 11
  to 17 Nov (the strip's Monday rest paw, the habits line). Screenshots: app/build/screens/ret-*.png (not committed).
- Decisions: rest days come before the earned freezes and both stay; the window is any seven days, not the calendar week (the
  stricter reading); the kid's stone is the best of the recent twelve; the grown-up's piece replays the clean run's hands; the
  gift's contents are rolled when it opens (so an outfit is one still missing); the reminder (one a phone, the owner's) says
  the surprise when any kid has one ready; event props say `adult` for a grown-up, as the dashboard's profile_kind does.
- Not proven: nothing on a real phone or with a child; the reminder's surprise line by tests only (no alarm fired on the
  walk); dark mode of the new cards was not walked.

## 2.10 living pup (2026-10-24, branch `pup-rig`, versionCode 25, 2.10.0; emulator-5558 Fold_QA_GU only)
Roy: "better animations and mini clips of the dog, like the Duolingo mascot" and "make the app more engaging". The rig
animates the forty stills (res/drawable-nodpi/pup_*.webp), nine of them through SAM 2 layers; five generated clips play
at the big moments (2.12.0, versionCode 28: four of them replaced, branch `pup-clips-2`; see Clips).
- One pup: `ui/pup/Pup.kt` `Pup(pose, mood, modifier, size, controller, ...)` and `ui/pup/PupController.kt`
  `rememberPupController()` draw every pup on screen (ui/Pup.kt keeps SpeechBubble, PupSays, ChunkyButton, Confetti).
  `ui/pup/PupArt.kt` holds `Pose` (moved from ui/Pup.kt, with `eyesOpen`, `mood`, `blinkTwin`), the avatar art
  (`PupAvatarArt`), a shared, thread-safe LruCache of decoded, mipmapped pictures (24 MB) and `rememberPupBitmap` for game
  fields that draw him as a sprite (the rainbow bridge, the dress-up tiles). Playground and arcade stages use `StagePup`
  (ui/playground/PlaygroundKit.kt; `PaintedPup`/`Painted` and ui/play's `PupPicture` are gone). PNG/PDF exports draw
  `Pose.X.res`. PupWiringTest: no `R.drawable.pup_` and no bare pose Image outside ui/pup.
- The table: `engine/pup/PupMotion.kt`, engine-free, every duration, scale, amplitude and spring, and the curves as pure
  functions of time (PupMotionTest: every beat under 1.5 s, the idle loop 2.5 to 4 s, no scale beyond 1.25; the rig also
  clamps whatever stacks up).
- Layers (2.10, `ui/pup/PupRig.kt`, `PupLayers.kt` generated by `scripts/pup_layers.py` from C:\dev\tools\pup-parts, SAM 2
  cuts with a README and a manifest per pose): standing, welcome, dancing, listening, pointing, head_tilt, great_job,
  sleeping and wear_base as body, head, ears, tail and (open eyes only) eyes, each cropped to its alpha box and stored as
  res/drawable-nodpi/pup_<pose>_<layer>.webp, lossy q85 (50 files, 490 KB). Head and tail hang on the body, ears and eyes
  on the head, each turning about its own pivot, in the manifest's draw order (tails and flying ears behind their
  parent). Per pose the cut's limits: the head 12 degrees (listening 4: a paw touches the face; sleeping 3), the ears 15
  (welcome and sleeping 6), the tail 20 (great_job 12, sleeping 5). avatar_0 is cut too but avatars stay still pictures,
  so it is not shipped. A layered pose is decoded off the main thread and drawn from its layers once in (whole until
  then); the other thirty poses keep the whole-image rig.
- Idle: breathing 1.0 to 1.02 (height; width half) over 3.2 s. A blink every 3 to 6 s: layered poses squeeze the eyes
  layer to 0.1 of its height about its middle (150 ms); the rest squint the head (the top 45% of the picture to 0.92
  toward the neck through a clipped second layer, 90 ms); a cross-fade to a closed-eyes twin is wired, no still has one;
  poses drawn with eyes shut never blink. A flick every 8 to 15 s: layered poses turn one ear 10 degrees (or the tail 12)
  about its base and ring back; the rest turn a corner 3 degrees, soft-masked and added (BlendMode.Plus) so there is no
  seam. A pose change: a 150 ms cross-fade (the two pictures added in a layer, so he never thins out) and a 1.04 pop.
- Moods (`engine/pup/PupMood`): beats HAPPY (squash 1.1/0.9 80 ms, stretch 0.92/1.12 rising 220 ms to 0.22 of his size,
  hang 80 ms, fall 180 ms, land on a spring struck at the ground, damping 0.41: bounces of 0.25 and 0.06 of the jump, a
  third under a pixel; 1.07 s), TILT (12 degrees, held 300 ms, 0.7 s, alternating sides: the head layer about the neck
  where the cut allows and no hat sits on it, else the whole pup round a point low in the picture), WAG (3 wobbles of 4
  degrees, 0.45 s; layered: the tail swings 16 degrees and the body wobbles half); held CHEER (a hop a beat landing on
  it, a 5 degree sway, at a bpm folded into 60..150, phase-locked to `beatAt`), POINT (slides up to 0.6 of his size
  toward `pointAt`, leans 3 degrees), LISTEN (leans 4 degrees toward `lean`: the head layer, or the whole pup), SLEEP
  (4.4 s breaths of 3%), IDLE. A beat that comes while a bigger one plays is let go (HAPPY over TILT over WAG). Held
  moods keep the brain's idle acts away (`PupHold.BUSY`). Old reactions play their beat too (a sticker or surprise:
  HAPPY; a wrong key: TILT; the treat: WAG). Eyes that follow the pointing: skipped (the stills have no clean eye
  anchors; the eyes layer is both eyes in one, so they cannot look apart).
- Wired: kid home (idle; the day's hello: the wave clip; a surprise ready: the wave clip, again every 9 s, and no
  pointing at the signpost meanwhile so nothing cuts the wave short; a sticker placed on the map: the jump clip),
  lessons (TILT on a wrong key, WAG on a right one through PlayerScreen's new `onRightKey`, POINT through a listening
  step's demo, HAPPY on a step passed), every stage (StagePup: StageFx's new `hits`/`misses` wag and tilt him, the
  head-tilt pose tilts, pointing slides toward the demo's key through StageState.demoKey and BigKeys' `keyX`, turning
  round toward a key on his right; a finish jumps), the arcade (the same; three stars on the finish: the jump clip),
  Celebrate after a lesson and on "Done for today", kid and grown-up (the celebrate clip once as he lands, held on its
  last frame; the rig's HAPPY then CHEER without it), the song recap (HAPPY when he lands, then CHEER; a kid's three
  stars as the jump clip), the sticker reveal and the surprise opened (the jump clip), Clap along (CHEER at the speed's
  bpm from the first beat, WAG on a clap in time), the kid finale and the concerts' bow (the dance clip; the rig's jump
  then CHEER without it), Pup says (LISTEN on the kid's turn, TILT or HAPPY on the result), the player's kid mode (a 48 dp
  pup in the bar, TransportBar's new `lead` slot: WAG and TILT per key), bedtime (Goodbye: the rig's SLEEP through the
  yawn, then the sleep clip; the map's sleeping pup: SLEEP), grown-up Today (IDLE, no acts, no hops: subtle). Stills
  keep still: avatars, the kid buttons, badges, trophies, the photo booth's photos (`live = false`). Pups that were plain
  pictures before get no idle acts (`idle = false`).
- Clips (`ui/pup/PupClip.kt`, assets/pup). 2.12 swapped four of the five for better cuts. Every file is 318 x 400, alpha,
  12 fps, loop count 0 in the file, ground line row 380, cut by the pipelines in C:\dev\tools\pup-veo (Veo) and its
  `gemini` folder (Gemini and Flow; its README has the windows, the cut-out and the verdicts):
  dance.webp (Veo `pup_veo_dance`, 2.4 s, loops; it beat the Gemini dance), jump.webp (Gemini `pup_gem_jump_1p5x`, one jump
  at 1.5 times, 2.17 s, one-shot: its wrap pops), wave.webp (Gemini `pup_gem_wave`, three waves in 2.5 s, loops; red
  collar and whistle as in pup_welcome), sleep.webp (Gemini `pup_gem_sleep`, one breath, 2.67 s, loops; the twitch
  alternate was not shipped: it lies 14 px high), celebrate.webp (Flow `pup_flow_celebrate`, 43 frames, 3.58 s: sits with a
  paw up, claps, hops, sits with paws at the chest; the 6.25 s action at 1.75 times; one-shot, held). 2,203,700 bytes
  together (2.10's 2,332,238). Not shipped: a bow (Google's video service was overloaded), the Gemini dance, the sleep
  twitch, every AnimatedDrawings and Wan clip. Played by the platform's AnimatedImageDrawable (minSdk 28,
  `ImageDecoder.decodeDrawable`) in a non-clickable ImageView; `PupClips.STAND_H` 306 canvas px map to the pup's box, so a
  head with a 116 px headband is 0.38 of the box, as the stills' heads are (measured: 0.36 to 0.395). One table,
  `PupClips.SPECS`, holds each clip's row (`Spec(scale, oneShot, optional)`): jump, wave and celebrate have full-size heads
  (headbands 115.7, 117 and 118 px), scale 1; dance 114.5 px, 1; the sleep is a lying pup, width-limited to a 99.6 px
  headband, so its view scales 1.15 (114.5 px; 2.10's sleep was 95 px at the same 1.15, about 109). 2.10's jump scaled 1.15
  (drawn 15% small); the Gemini jump is full size, so 1. `PupClip(name)` loops one in a pup's place (`once`, by default
  `PupClips.oneShot(name)`: plays once and holds): dance on the kid finale, sleep on the goodnight screen once the yawn is
  done. The concerts' bravo (ConcertStage, TreeSkyConcertStage) is `PupBow`: the optional bow slot (`BOW`, one-shot, the
  rig's HAPPY without it) when assets/pup/bow.webp is in the app, else the dance looping as in 2.10; to ship a bow, drop
  the file in (318 x 400, 12 fps, the same pipeline), nothing else changes. The kid finale stays on the dance (a bow there
  was not asked; the 2.10 What's new line says "dance at the finale"). A `Pup(clips = true)` plays his HAPPY as the jump
  clip once (decoded ahead): three stars (arcade, a kid's song), the sticker reveal, a sticker placed on the map, the
  surprise opened; nothing loops the jump (PupWiringTest), the debug screen included. The controller's
  `playClip(name, loops, fallback, hold, then)` plays any clip in his place (`prepare(name)` decodes it ahead): the wave on
  the kid home; the celebrate clip on Celebrate, `hold = true` (AnimatedImageDrawable with repeatCount 0 stays on its last
  frame). Each fades over the still (150 ms); a held one stays until the screen goes. The rig plays the fallback beat (and
  then `then`) when the clip is missing, animations are off, or he is dressed up (the clips wear nothing). Open: all the
  clips come from generated video (Veo, Gemini, Flow): add a Licences line before a public build.
- 2.12 check (emulator-5558, screenrecord contact sheets, not committed): the debug route's jump (once, held on its
  stand; its head matches the rig's standing pose at 1), wave and celebrate (once; its last frame, paws at the chest, the
  same a minute later) in light and dark; the Goodbye yawn then the sleep loop in light and night mode (the lying head
  about the yawning one's); the kid home's greeting wave over the pond (Mila undressed with `--es wear none`, then dressed
  again: partyhat and sunglasses). Dark outlines everywhere, no cream fringe, nothing cropped. `--es clip bow` logs
  "missing, the rig's HAPPY". Not on the Fold itself.
- Size added (2.10; 2.12 clips: 2,203,700 bytes, 128,538 fewer): clips 2,332,238 bytes, layers 490,040 bytes: 2,822,278 bytes (2.7 MB) of assets and drawables (both stored
  uncompressed). The debug APK, packaged clean: 133,322,417 (main's last build, 2.9.0) to 133,823,811 bytes, +501,394;
  but main's was a keyed build with PostHog compiled in (2.3 MB more dex, okhttp) and this worktree is keyless: outside
  the dex the APK grew 2,786,607 bytes, about what a keyed 2.10 build adds over 2.9.0.
- Animations off (reducedMotion): no idle motion; a beat is one 150 ms fade of his glow; a pose change is the plain fade;
  no clips (Celebrate holds the rig still). Never blocks input (no pointer handling unless `onTap`; the clip's ImageView
  is not clickable, and a clip never holds up a button or a screen change); everything moving is read in graphicsLayer
  and draw blocks from remembered Animatables and one frame clock per live pup, so a pup never recomposes the screen.
  Smaller than 40 dp he is a picture.
- Debug: `--es screen pup` (ui/pup/PupDebug.kt): every beat, held mood, clip, size and pose on buttons, plus blink and flick.
  For recordings: `--es pose <name> --es mood happy|tilt|wag|cheer|point|listen|sleep --ei every <ms> --ei size <dp>
  --ei bpm n --es clip jump|dance|wave|sleep|celebrate|bow --es act blink|flick --ef slow n` (n times slower, to catch a
  90 ms squint at the emulator's frame rate; the one-shots, jump, celebrate and bow, play once and hold, their chip again
  replays them; bow is the rig's jump until its file ships). Logs: `pup #n: HAPPY`,
  `pup: <pose> holds <mood>`, `pup #n: clip wave x1`, `pup clip <name>: playing x1[, holding its last frame]`.
- What's new 2.10.0: three lines (the pup comes alive; kids see him wag, point and bob; he cheers after each lesson and
  kids see him wave, dance and curl up at bedtime).
- Tests: PupMotionTest (the table, the layered parts), PupWiringTest (no pup drawable outside ui/pup, the rig's rules,
  every mood and clip on its screen, the layers whole and small, the clips: 318 x 400, alpha, loop 0, 12 fps, under
  600 KB each and 2.4 MB together, nothing in assets/pup but SPECS' names, every name in PupClips shipped or marked optional
  (2.12, only the bow), the scales, the one-shots, the jump never looped, the concerts' PupBow; the debug route),
  PupBrainTest (the busy hold), WelcomeTest (2.10.0, three lines).
- Emulator (5558, swiftshader GPU), screenrecord contact sheets (not committed): the kid home's greeting wave (Mila
  undressed for it with `--es wear none`, then dressed again: partyhat and sunglasses; dressed, the map logs the wave and
  wags instead), a lesson (sit, step 3, `--es midi`) with a wrong key then right ones (TILT on the head-tilt pose's head
  layer, WAG and the note's hop), the arcade's three-star jump clip (heads match the rig's crown pose after it), the
  lesson's Celebrate (the celebrate clip once, its last frame held), the garden finale's dance, the goodbye's yawn then
  the sleep clip, an ear and tail flick and the tail wag on the standing pose (`--ef slow 4`), and the lesson's Celebrate
  with animator_duration_scale 0 (no clip, the rig still; the setting deleted again after). Jank, gfxinfo reset then 10 s
  on the kid home and a tap to the play corner (10 s), and 10 s of a lesson step with four keys, the two APKs back to
  back: kid home 2.9.0 91% janky, 50th 77 ms; 2.10 89%, 77 ms. Lesson 2.9.0 79 to 82%, 73 to 77 ms; 2.10 78 to 86%, 73
  to 77 ms. The absolute numbers are the software GPU's (the 5% bar cannot be met on this emulator by either build); the
  frame times did not move.
- Not proven: on the Fold7 itself (frame time with a real GPU, clip decode time), with a child; "Done for today" was not
  walked (same Celebration call, by tests); dark mode of the debug screen only.

## 2.10.1 security fixes (2026-10-24, branch `hardening-2`, versionCode 26; emulator-5558 Fold_QA_GU only)
Three findings of docs/SECURITY-REVIEW-2026-10-22.md (untracked). The parent gate's were fixed in 2.8.4. What's new: no line.
- Finding 1, debug routes (high): see "Debug routes" at the top. engine/DebugRoutes.kt `verdict`/`allowed(buildKey, intentKey,
  action, fromLauncher)`, MainActivity `routesAllowed`, `withoutDebugExtras`, `debugRoutes` (TheoryScreen reads it); every
  former `FLAG_DEBUGGABLE` route check reads it (`routes` in openApp). scripts/set-debug-key.ps1, scripts/adb-route.ps1.
  Decision: BuildConfig keeps the key's SHA-256 (`DEBUG_ROUTE_KEY_SHA256`), not the key, so an unpacked APK (or another app
  reading it on the phone) does not give the key away; the stricter action rule (none or MAIN only) covers shortcuts, whose
  intents always carry an action.
- Finding 6, the first email (medium): it goes before the address is confirmed, so it is the code alone
  (engine/brief/email/CodeEmail.kt, `EmailSender.sendCode`, `EmailHtml.code`, `PlainTextEmail.text(CodeEmail)`): "Hi, it's
  the pup from Sharp Ears. Here is your code.", the code in 42 px digits, "Your first brief comes as soon as you confirm.";
  subject "Your Sharp Ears code is 482913". No name, no findings, no PDF; the job (reminder/EmailJob.kt) reads no findings
  and writes no brief for it. It covers no day (`EmailSchedule.decide` gives today and now), so the day's or week's email
  the schedule sends after the code is typed is the first brief. The brief's welcome, its `first`/`code` parameters and the
  first-email snapshots are gone; `email-code.html` pins the new one. Privacy page and Briefs and email say "only a six-digit
  code". Debug preview: `--es screen email --es view preview --es period first`.
- Finding 5, recordings (medium): Roy keeps `keepRecordings` on by default in the debug build for the beta. The privacy page no
  longer says "then discarded" on such a build; it and Settings > Microphone say `Recordings.KEEP_LINE` ("This test build
  keeps the last four practice recordings on this phone, in the app's own storage, to tune the listening. They never leave
  the phone unless you share them. Turn this off in Settings."), and Settings > Microphone has the switch "Keep the last
  four recordings" in plain view (Microphone setup's switch has the same name). The recordings moved from external app
  storage (readable by apps with the storage permission on Android 9 and 10) to files/recordings/{fixtures,stalls}
  (data/Recordings.kt); the Reporter's thread moves old files once (`recordings: N file(s) moved`, flag `recordingsMoved` in
  mic.xml), keeping names and times; both rule files exclude files/recordings from backup. Share stuck moments still zips
  into cache/share, so the FileProvider paths did not need to grow (file_paths.xml says why); the Reporter reads the new
  folder; pull-fixtures.ps1 and pull-stalls.ps1 copy through run-as and /data/local/tmp.
- Tests: DebugRoutesTest, DebugRoutesWiringTest, RecordingsTest (the move: names, times, a second run, a file already there),
  BackupRulesTest, EmailHtmlTest (the code email: snapshot, nothing about the child, the rules), EmailBriefTest, EmailSenderTest
  (no writer call, no PDF, no name), EmailRoundTest (the code alone, then the day's brief once confirmed), EmailFlowTest,
  EmailScheduleTest, RetentionWiringTest and PupWiringTest (the gate). 1651 JVM tests, all green but
  PopPrivateTest.privateSongsMustNotShipPublic (red by design on a keyless worktree); lint 0 errors, 29 warnings.
- Emulator (5558 Fold_QA_GU): keyless `--es screen settings` opens Settings; a VIEW intent and a LAUNCHER-category launch with
  the same extras log `extras ignored (action)` / `(launcher)` and do not; old external recordings seeded on the device moved
  (`recordings: 4 file(s) moved`, times kept, the external folders gone) and a new mic session landed in
  /data/user/0/com.bigpapituna.sharpears/files/recordings/fixtures; Settings > Microphone's switch off and on wrote
  keepRecordings; the privacy page's microphone paragraphs; the first-email preview shows the code alone. A build with
  `-PdebugRouteKey=test123`: no key and a wrong key ignored (`no_key`, `wrong_key`, the picker shows), also through
  onNewIntent on a running app; `--es dk test123` and scripts/adb-route.ps1 (a scratch copy with a scratch key file) open
  Settings; the APK's dex holds the digest and not the key. Keyless build reinstalled after. Screenshots:
  app/build/screens/sec-*.png (not committed).
- Roy, after merging, on his PC: `.\scripts\set-debug-key.ps1` (prints "Saved."), then `.\gradlew.bat installDebug` (and the
  APK he hands testers from then on is keyed). His routes go through `.\scripts\adb-route.ps1 -Serial <serial> ...`.

## 2.11 step pop (2026-10-24, branch `step-pop`, versionCode 27, 2.11.0; emulator-5558 Fold_QA_GU only)
Roy: "a little animation with a fun quick audio after every lesson page completion, to incentivize people to continue,
similar to Duolingo when you get a right answer during a lesson", then "not one animation but 3 or 4 different step-pop
variants to keep it fresh".
- Where: LessonScreen's `exerciseEnded`, the one place every step's try ends (the embedded player's onFinished and every
  Playground stage's onEnded: letter hunts, ear games, the drum and claps, song parts, picks, the fair). It pops when the step
  passed on its own terms and another step follows (`StepPopRules.outcome` gives POP), at the moment the GOOD cheer bar comes
  up (Duolingo's green bar), so nothing waits on it: Continue goes on as before. No pop on a let-go (three tries, StepRetry),
  nor on a pass made of let-go rounds or notes (half or more: `mostlyLetGo` on Report.letGoRounds/rounds and RunTally.letGos/
  Report.groups, the line LessonStars gives one star at, so a silent kid gets no pop and no climb), nor on the last step
  (Celebrate has it), nor on a listening step or a reading page (nothing judged; the streak is left alone).
- Four pictures (`PopVariant`, engine/lessons/StepPopMotion.kt has every number, ui/StepPop.kt draws them, one Canvas over the
  part of the step the cheer bar leaves in view, under the bar): BURST (a green disc springs in with a white check drawing on,
  a gold ring spreads from 0.6 to 1.2 and fades, seven gold and green stars fly out on a spring), CONFETTI (eighteen paper bits
  in the accent, gold, green and the left hand's blue pop up from the step's bottom edge, rise and fall with gravity, spin a
  little and flip, round the check), RAINBOW (four bands in those colours draw on as an arc from left to right, three sparkles
  trailing the tip, the check popping at the arc's end), PAW (a big terracotta paw print stamps down from 1.6 times its size,
  squashes and bounces on a spring, the check draws inside its pad, a gold ring ripples out). Each gone by 600 ms. Rolled per
  lesson step (`StepPopRules.variant(streak, previous, seedOf(lessonId, step))`): never the same twice in a row; at a streak of
  one or two BURST and PAW are three times as likely as the others, from four RAINBOW and CONFETTI, at three all alike.
- The pup's beat goes with the picture (`pupBeat`): the new `PupMood.POP` (a small HAPPY: squash, a hop of 0.1 of his size,
  a squash ringing out; 520 ms) with BURST and PAW, the new `PupMood.CHEER_WAG` (two bobs swaying one way then the other, the
  tail layer swinging; 520 ms) with CONFETTI and RAINBOW. Priority HAPPY 4, POP and CHEER_WAG 3, TILT 2, WAG 1 (the pop cuts
  the last right key's wag short). The lesson pup's GREAT_JOB mood plays it (`passBeat`); a last step keeps HAPPY.
- The chime (`StepPopRules.chime`, ui/StepPop.kt `playChime`): three piano samples (audio/Sampler.kt, no new assets), the
  triad on a step of the lesson's major scale, rising, 60 ms apart, velocity 72, 80, 88, a 60 ms fade (Sampler.noteVolume)
  and noteOff at 400 ms. In C: C6 E6 G6 for the first clean step, then D F A, E G B, F A C, G B D, A C E (climb =
  min(streak - 1, 5) scale steps) and no higher. The same for all four pictures: the sound is the steady hook. The lesson's
  key (`tonicOf`): the lowest key sounding at the end of its last exercise that does not end on a choice of keys; C when none.
- The streak (`StepStreak`, one per lesson, `rememberStepPops(key = lesson.id)`): one more per clean step (POP, and LAST),
  back to none on a let-go or a graded step skipped with Next; a try that did not pass changes nothing; "Skip (needs MIDI)"
  and Back leave it alone.
- The mic rule (`chimeMode(micListening, headphones, soundOn)`): App sound off, SKIP (the picture only); the mic listening
  with no headphones (MicInput.headphonesOn), PLAY_DEAF: `mic.deafFor(700)` (the chime and 300 ms of room) before the first
  note, so the matcher drops it and it can never count as the learner's note (MicInput's deaf window outlives a stop and a
  start, so a next step's mic opened during it is deaf too); otherwise PLAY. At a step's end the mic usually still listens
  (the player stops it a frame later), so lessons log PLAY_DEAF; the debug screen logs PLAY. Logcat: `step pop: streak N,
  chime PLAY|PLAY_DEAF|SKIP, <variant>`.
- The voice: the step's feedback line and the high five wait for the chime (`StepPops.afterChime`, 400 ms; leaving the step
  says them first, `flush`), so the chime never talks over the pup's praise. Nothing dropped, no new lines.
- No sparkles chip: the wardrobe ledger (engine/world/Wardrobe.kt) awards nothing per step, so none is shown.
- Animations off (reducedMotion): every picture is one 150 ms fade of the check on its disc, drawn from the frame clock (the
  system scale does not cut it short); no stars, bits, arc or paw; the pup plays no beat (IDLE).
- Never blocks: the Canvas (its own layer) handles no pointer and is read in its draw block from one frame clock; the cheer
  bar's Continue still waits its usual 900 ms (SettleTaps) and then goes straight to the next page. Colours: the accent,
  PupGold, Good, LeftHandColor and Ink only (StepPopWiringTest).
- Telemetry: `Tester.stepPop(streak)` sends `step_pop` with `streak` only (engine/tester/StepPopEvent.kt;
  analytics/INTEGRATION.md).
- Debug: `--es screen steppop` (ui/StepPopDebug.kt, through the debug-route gate; reads no extras): Streak 1, 3 and 6 roll
  the picture as a lesson does; Burst, Confetti, Rainbow and Paw show that one at the streak last chosen; the pup beside it;
  no tester event. `--ef fxSlow n` slows the pictures n times for a recording.
- What's new 2.11.0: one line (every step you pass pops, the chime climbs).
- Tests: StepPopRulesTest (the outcomes, half let go, the streak, the climb and every chime in key, rising, a consonant triad,
  on the samples, the mic rule's table, the lesson's key over the whole course, the variant rolls: never twice, deterministic,
  preferred by streak, all four over the course, the pup's pairing, the tester event), StepPopMotionTest (each picture's
  curves a millisecond at a time, gone by 600 ms, the calm fade), PupMotionTest (POP and CHEER_WAG), StepPopWiringTest
  (exerciseEnded fires once, the pairing, the voice waits, the mic is deaf before the first note, no touches, the four
  pictures, design-system colours only, the debug route), PupWiringTest (passBeat), WelcomeTest (2.11.0, one line). 1677 JVM
  tests, all green but PopPrivateTest.privateSongsMustNotShipPublic (red by design on a keyless worktree); lint 0 errors,
  29 warnings (as 2.10.1).
- Decisions: a pop needs a judged step (READ pages and LISTEN steps have nothing to judge, so Roy's "every page" is read as
  every page the learner passes, Duolingo's right answer); a try that did not pass leaves the streak alone (no punishment
  for trying; the high five already rewards it); a graded step skipped with Next resets it, "Skip (needs MIDI)" does not;
  the chime's chords stay in the key (I, ii, iii, IV, V, vi), so three of the six are minor; the voice line waits rather
  than being dropped (a kid's carries their name); the pop fires as the cheer bar comes up, not on Continue, so it can
  never hold up the next page; the lesson's key comes from its last exercise (the model has no key field).
- Emulator (5558 Fold_QA_GU, swiftshader): kid walk (Mila p1, playground-2 "Two black, three black" from step 2, by touch
  on the dog houses and fences): step 2 popped (streak 1, PLAY_DEAF, rainbow; the mic deaf 700 ms; "You did it, Mila!"
  started after the chime), step 3 popped (streak 2, PLAY_DEAF, paw; the line 428 ms after the pop), step 4, the last, went
  to Celebrate with no pop. Grown-up walk (Roy, fingers-right from step 2): the listening step went on with no pop (66 ms to
  the next page), the play step popped by touch (streak 1, PLAY with the mic off, confetti; the line 540 ms after), the
  memory step, the last, went to Celebrate with no pop. The pop logs in the same frame as the step's end and the bar comes
  up with it; Continue to the next page's first log line took 66 to 75 ms (four taps), and Continue still waits SettleTaps'
  900 ms, longer than the pop. The same lesson step replayed rolled the same picture. `dumpsys audio`: the sampler's
  SoundPool (USAGE_GAME, CONTENT_TYPE_MUSIC) logged `event:started` twice within 80 ms of a pop. Animations off
  (animator_duration_scale 0, deleted again after): the check alone, fading; no pup beat logged.
- Recordings: around a step's end the emulator draws 4 to 8 frames a second, so a 600 ms pop shows in 2 to 4 frames at
  full speed; the contact sheet used `--ef fxSlow 2.5` on the debug route. screenrecord starts about 3.5 s late here, so 8 s
  of footage took `--time-limit 12` or more. app/build/screens/steppop-contact.png (8 frames from an 8 s clip, two of each
  picture), steppop-four-8s.mp4, the walks' 8-frame sheets steppop-walk-kid.png (the hunt's own confetti, then PAW) and
  steppop-walk-grownup.png (CONFETTI) with their clips, steppop-reduced-motion.png (not committed).
- For Roy: a lesson step always rolls the same picture (the seed is the lesson and step), so a kid replaying a lesson sees
  the same ones (playground-2's first game is RAINBOW at a streak of one); an attempt or day counter in `seedOf` would vary
  it. Kid stages already end with their own confetti, ding and jump at "You found them all!"; the pop and chime come about
  2 s later, when the run ends. The CONFETTI and RAINBOW beat is the new 520 ms CHEER_WAG and the BURST and PAW beat the
  520 ms POP, not the 1.07 s HAPPY jump (the beat had to stay under 700 ms; `pupBeat` is the one line to change).
- Jank (gfxinfo reset just before the step's last input, read 5 s later: the stage's or player's end, the pop, the bar; the
  two APKs back to back, three runs each, the kid's taps sent as the log says each round listens): the kid hunt 2.10.1 83 to
  88% janky, 50th 81 to 85 ms, 90th 150 ms; 2.11.0 85 to 90%, 50th 85 ms, 90th 150 ms. The grown-up step 2.10.1 78 to 82%,
  50th 65 to 73 ms, 90th 85 to 101 ms; 2.11.0 78 to 84%, 50th 73 ms, 90th 105 to 109 ms. Software GPU numbers; the 90th
  of the grown-up step's end rose about 10 ms with the pop (giving the Canvas its own layer did not change it). Measure on
  the Fold before trusting either.
- Not proven: by ear on the Fold's speaker (the chime's loudness against the voice, the climb, the minor chimes, the fade at
  400 ms), the 700 ms deaf window against a real piano and room, frame time on a real GPU, a child's reaction, dark mode.

## 2.13 cheer pops (2026-10-25, branch `cheer-pop`, versionCode 29, 2.13.0; emulator-5558 Fold_QA_GU only)
Roy: "there are no real animations within the lesson itself that help keep the user engaged ... I would like some things where
they sometimes pop up just to say 'Good job,' 'Continue,' or 'Don't stop. You're doing so well,' ... similar to what Duolingo
does". Now and then, while a step or a song plays, the pup pops in at a corner with a line in a bubble, a small sparkle, and goes.
- The rules (engine/lessons/CheerRules.kt `CheerCoach`, Android-free, deterministic for a seed): in go right notes (a wait group
  done, so a chord counts once; a Perform note hit with its timing; a stage's key found), wrong keys and Perform notes let pass
  (`Transport.troubles.missedAt`), the run's progress and the time; out comes a `Cheer` (trigger, line, entry, `other`, hold).
  Triggers, the rarest first when two meet: HARD_PASSED (a bar, or a stage's round, that went astray earlier this session
  played clean: `CheerMemory.SESSION`, per exercise or song id, for the life of the process, so a lesson's retries and the next
  visit to a song share it), RECOVERY (three right notes straight after a slip, once per slip), RUN (5, 10, 20 and 40 clean notes
  in a row; 20 and 40 always say the number, 5 and 10 roll between the number and a plain line), STEADY (8 notes in a row in the
  good window, Perform only), HALFWAY (half of a run of 16 or more notes, between 50 and 65%, once a step), FOCUS (every five
  minutes of practice, a break over two minutes starts it again; names its minutes up to thirty), NUDGE (ten seconds with nothing
  played while the step runs and nothing busy, once a step), STEP_PASSED (handed to the step pop, below). A trigger that comes
  while a pop is not allowed is let go; the focus pop and the nudge wait for a free moment.
- Rate limits (CheerRulesTest): never in the first 3 s of a step, a try or a fresh run; 15 s between pops for grown-ups, 12 s for
  kids; at most 4 in any minute; never while the voice speaks (any line: the instruction, a hint, a call-out) or the app plays a
  demo or a hint (Listen steps, hint step PLAY, a stage's demo); never in a song's last two bars, nor a step's last quarter (two
  bars at most). Settings > Playing > Encouragement, per profile (Prefs `cheer`): Often (the default for everyone, Roy
  2026-10-25), Less (the waits doubled, 30 s and 24 s, two a minute), Off (no cheer pops; the step pop stays, without its line).
  Every layout shows it (`Simple.SettingsPart.ENCOURAGEMENT` is an essential). "Say it aloud" under it (Prefs `cheerAloud`, null
  until chosen: on for kids, off for grown-ups). The brief logs both ("Encouragement was set to Less.").
- Lines (engine/lessons/CheerLines.kt): two banks, at least 12 per family per audience, plus the runs' numbered lines and the focus
  minutes. KID: the pup's voice, two to six words (the nudge seven, for Roy's "Find the next key, I'm right here."), ending with a
  stop or an exclamation, no digits ("Ten in a row!", KidCopyTest's rule). GROWN-UP: warm and plain, never an exclamation mark, no
  woofs ("Nice and steady.", "10 in a row.", "Take your time."). Never one of the last six shown; never a word about wrong notes
  (a recovery celebrates the save); no step passed line is a cheer bar title. CheerLinesTest.
- The pop (ui/pup/CheerPop.kt `CheerPop`): the pup in a happy pose per family (STREAK, GREAT_JOB, CLAPPING, CROWN, DANCING,
  LEVEL_UP; the nudge waves, WELCOME) with the line in the gold bubble (its tail toward him, two lines at most, a polite live
  region), a seven-star sparkle as he lands with his POP or CHEER_WAG beat, held `CheerCoach.holdMs` (1.6 s, 50 ms a character
  past 18, at most 2.4 s), then out the way he came. Three entries, never the same twice in a row: SLIDE (a spring in from the
  side edge, or down from the top edge every other pop where the place has one corner), POP_UP (springs up from below its spot),
  PEEK (leans in round the edge, tilted, and rights himself). Animations off: the pop fades in and out where it sits, no slide,
  no sparkle, no beat. No pointer handling anywhere; it moves in graphics layers only.
- Where: a lesson (LessonScreen, every step, grown-up and kid, player steps and Playground stages) over the end of its header,
  the title row and the step dots (measured; `Modifier.inRect`), above the pup's instruction, never over it, the player, the keys
  or the notes; the pup 36 to 56 dp to fit the header's height (`CheerPlace.pupDp`), the bubble at most 260 dp. A song played on
  its own (the full player): a top corner of the falling notes, no deeper than 36% of the lane (`CheerPlace.LANE_BAND`: only notes
  still more than 1.6 s from the line, each in view again before it is read; never the hit line), the corner with fewer notes
  passing under it while it shows (`CheerPlace.laneSides`), alternating when even; the chord names keep the left corner, the
  video the right.
- The step pop (2.11) gets the step passed line: `StepPops.fire(..., line = cheerPops.stepPassed())`, `StepPopCue.line`,
  drawn by `StepPopLine` as a bubble over the check (its tail down at it) for the line's hold. Shown, never said (the step's own
  line is spoken after the chime); none with Encouragement off.
- Sound (CheerRules.soundMode, voiceMode, the 2.11 chime's PLAY / PLAY_DEAF / SKIP): a kid's pop is said by the pup (recorded
  lines, Voice), a grown-up's only with "Say it aloud" (and Spoken guidance) on. The mic listening through the speaker during the
  learner's turn: the bubble alone, no word, no sparkle (making the mic deaf then would swallow their note); between notes (a
  stage between its rounds, a rest of 2 s or more in the music): `speakOverMic` and the sparkle with `mic.deafFor(600)`; the mic
  off or headphones on: as it is. The sparkle: two piano samples, the key's fifth and octave high (in C: G6 then C7), velocity 55
  (the chime's 72 to 88), let go at 300 ms; never while the step pop's chime rings (`StepPops.chiming`). A stage's key found pops
  before the stage's own line, so the line keeps the voice.
- Wiring: LessonScreen makes one `CheerPops` per lesson (`rememberCheerPops(..., key = lesson.id)`) and provides it
  (`LocalCheers`) to its embedded player and its stages; `stepBegan` on each step and try; `clear()` when a try ends, a page
  moves or the lesson finishes. PlayerScreen takes the lesson's, or makes its own for a song played on its own; its feed lives in
  PlayerVars (`ui/CheerFeed.kt`, so the body gains no locals): `struck` in keyStruck (right notes), `wrong` in showWrongKey
  (every wrong key shown; not in Perform, where only a note let pass breaks the streak, as the lane's combo and PerformScore
  have it, and a chord's second key reads as wrong), `began` on a fresh run, `passEnded` when an A-B loop wraps (a one-bar
  loop never leaves its bar, so the wrap judges it for the hard part passed), `frame` ten times a
  second. The Playground stages (`rememberStage`): found, missed, and a 250 ms tick (a stage's 7 s re-demo comes before any nudge
  there). Log: `cheer: <trigger> <kid|grown-up> "<line>" voice=PLAY|PLAY_DEAF|SKIP` (`skipped, no room` when no corner fits).
- Telemetry: `Tester.cheerPop(trigger, kid)` sends `cheer_pop` with `trigger` and `profile_kind` only
  (engine/tester/CheerPopEvent.kt; analytics/INTEGRATION.md).
- Debug: `--es screen cheerpop` (ui/pup/CheerPopDebug.kt, through the debug-route gate; reads no extras): a stand-in lesson
  header, instruction and step; one button per trigger (step passed shows the step pop's bubble), Kid or Grown-up, Lesson or Song
  (the lane's two corners alternate), "Learner's turn" (the mic rule), Roll or one entry (Slide, Pop up, Peek). The waits do not
  apply there; no tester event. `--ef fxSlow n` slows the pop n times for a recording.
- Voice: 253 new lines recorded with Kokoro (speaker 3) by scripts/render_voice.py on this PC: 124 kid lines at 0.85 (every
  family but the step passed one, the runs' numbered lines, the focus minutes) and 129 grown-up lines at 1.0 (for "Say it
  aloud"). 3970 in the catalog, nothing left to record or delete (`--check`). The step passed lines are shown, not recorded.
- What's new 2.13.0: one line (the pup pops up with a few kind words when you're on a roll; change how often in Settings).
- Tests: CheerRulesTest (every trigger, the waits, Less, the minute's cap, busy and tail, Off, the step passed line, the last six,
  the seed, the entries and sides, the holds, the sound and voice tables, the sparkle, the places, the setting's defaults, the
  tester event), CheerLinesTest (the counts, the copy rules, the two voices, Roy's examples, the catalog), CheerPopWiringTest (the
  lesson, the player and the stages feed it, where it is drawn, no touches, the mic rule, the log line, the setting in every
  layout, the debug route), StepPopWiringTest (the line handed to the pop), LayoutTest (Encouragement an essential), WelcomeTest
  (2.13.0, one line), KidCopyTest and SpokenCatalogTest (the new lines). 1719 JVM tests, all green but
  PopPrivateTest.privateSongsMustNotShipPublic (red by design on a keyless worktree); lint 0 errors, 29 warnings (as 2.12).
- Decisions: a chord counts once (a wait group done); every wrong key shown counts, from the player's showWrongKey (touch,
  MIDI, the mic's named ones), a mic sound it did not name does not; grown-ups hear pops only with "Say it aloud" (Spoken
  guidance is on by default, so it could not be the switch); Often keeps the four-a-minute cap; the kid nudge may be seven
  words for Roy's own line, "Which key is next?" became "Where's the next key? Let's look!" (kid lines end with a stop or an
  exclamation); runs pop at 5, 10, 20 and 40 only; halfway needs a run of 16 notes or more, so short steps never say it; a
  step's tail is its last quarter (two bars at most), or every pop would fall in a four-bar step's last two bars; the tail is
  the song's own end, never a loop's (Practice today's one-bar loop is not a finish); a hard part passed while a wait holds
  it back stays hard for a later clean pass; a song's
  corner is chosen by the notes the learner plays (the other hand's, dimmed, are not read); the pup's run pose is the
  dancing one (the streak pose's flame carries a 7); `--es midi` now drives a song too (debug).
- Emulator (5558 Fold_QA_GU, screenrecord contact sheets in app/build/screens, not committed): a kid lesson (Mila, key-g step
  2, the mic listening, `--es inject` notes) popped a run of five ("Five in a row! Keep going!"), the nudge after ten quiet
  seconds (Roy's "Find the next key, I'm right here."), a save after a named F5 for F sharp 5 ("You found it again!") and the
  step passed bubble with the burst ("Another one done!"), all `voice=SKIP` (the mic listening through the speaker):
  cheer-walk-kid.png. A grown-up song (Roy, Twinkle, wait mode, right hand, `--es midi`): a run of five, a save, the nudge
  (held for the 15 s wait, before the hint plays at 18 s) and 20 in a row, all in the lane's top left corner (the right hand's
  notes are on the right): cheer-walk-grownup.png. The cover screen, dark mode, the same kid walk: cheer-cover-dark.png. The
  debug route's three entries, both audiences, both places, light and dark: cheer-debug-entries-light.png,
  cheer-debug-grown-light.png, cheer-debug-dark.png. A Playground stage (fair-2, the carousel) popped a run of five. Settings
  in Simple: cheer-settings.png. Perform on the cover screen, landscape (Roy, Twinkle, right hand, `--es mode perform`, MIDI
  on the beat): a save after a note let pass, then eight in the good window ("Nice and even.") in the lane's top band:
  cheer-cover-song-perform.png. The hard part passed: Twinkle with a slip in bar 1, then the song opened again in the same
  process and bar 1 played clean ("The practice is paying off." as bar 2 began). No crash, no ANR. Nothing covered the keys, the hit line, the notes being read or the
  instruction in any frame.
- For Roy, on the Fold: whether 1.6 s is long enough to read a pop mid-song and short enough not to distract; the pup's size
  in a lesson's header (56 dp at most, the header's height) and in a song's corner (48 dp); whether Often (12 s and 15 s) is
  the right rate or Less suits grown-ups better; the three entries' feel at 120 Hz (the emulator draws 4 to 8 frames a
  second here); the sparkle's loudness against the piano (velocity 55, two high notes) and the kid's voice lines over a real
  room (they are the bubble alone while the mic listens without headphones); the lines themselves, kid and grown-up.
- Help Roy test on by default (same release, Roy 2026-10-25): see "Tester analytics" above and analytics/INTEGRATION.md.
  TesterRules.switchOn/defaultTurnsOn/showsNotice; an unset switch where the row shows becomes on once and is saved
  (`tester: default on`, `tester_default_on`), a saved choice always wins (contains), the diary stays off by default; a
  grown-up sees TesterDefaultNotice once (a card with OK, never a kid, never over the stage; a kid's profile leaves it for
  the next grown-up one). The event's mark (`defaultEvent`) is saved with the default, so whichever process applied it (the
  email job's after an update loads first) the next launch sends it once the dashboard records; a build without the dashboard
  keeps the mark. Checked on 5558: tester.xml unset gave on with the notice pending; Mila's home showed nothing; Roy's
  Today showed the card after What's new; OK cleared it (`tester: default on, notice seen`). The notice also shows on keyless
  debug builds (the row shows there; nothing is sent without the key).

## Design system (taste-skill redesign, 2026-10-07)
Skills in .claude/skills (taste-skill, redesign-skill; MIT, from github.com/Leonxlnx/taste-skill). They target the web; their portable rules apply here. Read them before UI work.
- Type: Geist (res/font/geist.ttf) for everything, Geist Mono via `Numeric` for times, scores, counts. Both OFL (licenses/).
- Colour: slate neutrals, ONE accent (terracotta `Accent`). Hand colours and green/red feedback live only on the stage and keyboard. Light and dark follow the system; the player is always dark.
- Shapes: controls are pills, the one raised panel per screen 20 dp, inner squares 12 dp, keys 6 px.
- No cards around list items, no pill badges, no `·`/em-dash/en-dash separators, no symbol glyphs as icons (Material Symbols drawables in res/drawable/ic_*.xml, Apache 2.0).
- Player (Roy, 2026-10-07, after Artie): falling notes carry the note name and a suggested finger (engine/Fingering.kt, DP over hand positions; toggles in Settings), a glow while sounding and a spark at the line; 3D keys (lit-from-above body, front lip, pressed keys sink, black-key shadows); the waiting key shows its finger. Tutorial video is off by default and floats over the lane (drag, Sync, close).
- Stage toggles (Metronome, Backing, Chords) are FilterChip text pills in the transport bar; they appear only where they apply.
- Lessons: the embedded player sits in the one raised dark panel (20 dp) on a system-themed screen; progress dots are the only dots in the app (they carry state). Feedback lines are one sentence, in the accent colour, and the voice says the same words.
- Spoken and shown text share one rule set: no dashes or symbol glyphs; note names spoken as words (F sharp, B flat, C four).
- Feedback (2026-10-08): the player never colours keys red or borders the keyboard; a right note sends a flash up its column, a wrong one a soft orange-red glow along the hit line (WrongGlow, warm, not error red). Keys light only while a note sounds or is held. The chord games keep their own red border.
- Songs tab: "Practice today" is the one raised panel; Continue is a plain row under it. Between session parts: one line, no card, spoken, with Skip.
- The transport bar's second row ends in a three-dot overflow (Transpose); stage toggles stay pills. Material defaults that bring a second colour (the TimePicker's pink AM/PM) are recoloured to the accent.
- Beat lines and the count-in numbers live on the stage only.
- Navigation (2.0): Songs / Learn / Practice / Chords / You bottom bar (rail when the window is 600 dp or wider); Settings opens from the gear on You, in five tabs since 2.16.1 (Playing, Look, Sound, Family, About; "2.16.1 settings tabs" below). Player loop is one button: start, end, clear.

## Privacy and licences (2026-10-07)
This repo is Roy's private build (keeps personal music, debug build). The public Play app will be a separate app: see docs/publishing.md (what to remove or replace, Play checklist, data safety answers) and docs/privacy-policy.md (draft to host). In-app: Settings > About > Privacy (honest about debug recordings) and Licences (full texts in assets/licenses). Debug recordings: Settings > Microphone and Microphone setup > Keep the last four recordings (MicInput.keepRecordings, default on in debug, never in release; the privacy page and Settings say `Recordings.KEEP_LINE`) with Delete recordings in Microphone setup. Since 2.10.1 they live in internal storage, files/recordings/fixtures and files/recordings/stalls (data/Recordings.kt, out of backup); `scripts/pull-fixtures.ps1` and `pull-stalls.ps1` read them through run-as. The video window credits the channel on YouTube.

## Environment notes
- JDK: Android Studio's bundled JBR (set in gradle.properties). For gradlew.bat in a fresh shell: $env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
- adb is not on PATH: $env:Path="$env:LOCALAPPDATA\Android\Sdk\platform-tools;$env:Path"
- Emulators: Pixel7_API37 (phone), Fold_API37 (Pixel 9 Pro Fold profile, stand-in for the Galaxy Z Fold7). Start: & "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -avd Pixel7_API37
- Real device: Galaxy Z Fold7 SM-F966W, Android 16 (API 36), adb serial RFCY7029SWM, authorized 2026-10-07. Cover screen 1080x2520. Two displays: pass -d <display-id> to screencap when unfolded.
- Wi-Fi adb (frees USB-C for the MIDI adapter): with the phone on USB run `adb -s RFCY7029SWM tcpip 5555` then `adb connect 10.0.0.171:5555`; serial becomes 10.0.0.171:5555. Lost on phone reboot or when the phone drops off Wi-Fi (it did on 2026-10-07): rejoin Wi-Fi, plug USB once, redo tcpip + connect. The IP can change.
- With the Fold7 and an emulator both attached, set $env:ANDROID_SERIAL (e.g. emulator-5554) before dev.ps1 or gradlew installDebug.
- Player debug launch: adb shell am start -n com.bigpapituna.sharpears/.MainActivity --es song fur-elise --el seek <ms> --ez dump true. It logs laneNote rectangles; then: python scripts\lanecheck.py out\lane.png out\lane.log
- Tap a control by its label: .\scripts\tap.ps1 "Wait"  (uiautomator dump; ~1 s per call). Key centers come from "keyRect <note> = x,y" log lines.
- Lint caches its analysis; after changing a non-source file, run: .\gradlew.bat lintAnalyzeDebug --rerun lintDebug

## Private songs (2.8.0, section 4 of docs/PLAN-2.8.md)
- `secrets.properties` keys (all gitignored, all optional): `AI_KEY`, `AI_MODEL`, `AI_BASE_URL`, `EMAIL_KEY`, `EMAIL_FROM`, `EMAIL_FROM_NAME`, `EMAIL_BASE_URL`, `EMAIL_IMAGE_BASE`, `POSTHOG_KEY`, `POSTHOG_HOST`, `DIARY_TO`, `PRIVATE_BUILD` (default false) and `DEBUG_ROUTE_KEY` (2.10.1, "Debug routes" above; `scripts/set-debug-key.ps1`). `scripts/set-private-build.ps1` writes `PRIVATE_BUILD=true` (`-Off` for false).
- `PopSong.privateOnly` marks a chart that must never ship publicly. `engine/chords/PopSongsTemp.kt` holds six (Michael Jackson, chords only, all SKETCH). They are in `ALL_POP_SONGS` but not in `POP_SONGS`; `ui/chords/PopCatalogue.songs` (the screens' one list) adds them only when `BuildConfig.PRIVATE_BUILD` is true, via `PopFind.visible`. The engine never reads BuildConfig.
- Before any release: delete `PopSongsTemp.kt` and its `TEMP_SONGS` term in `PopSongs.kt`. `PopSongsTest.privateSongsMustNotShipPublic` fails in any build without PRIVATE_BUILD=true while a privateOnly song exists, so a public build fails CI until then.

## 2.14 polish (2026-10-26, branch `polish`; emulator-5558 Fold_QA_GU only; version and What's new left to the merger)
The "polish" part of 2.14, from docs/PERSONA-PLAN-2026-10-26.md and the persona walks (adults, kids, family, more; untracked).
- Owner's name: `Profile.named` (saved as "named"); a fresh owner is `Profile.UNSET_NAME` ("Grown-up") and unnamed. Onboarding's first card asks
  "What should we call you?" (optional, owner only: `askName`/`onName`, `Profiles.nameOwner`). A phone from before 2.14 has an owner "Roy" that
  nobody chose (no flag saved: `Profile.fromMap` reads it as unnamed; any other name, and every non-owner, as named): asked ONCE on the next launch
  (`OwnerName.askDue`, `OwnerNameAsk` dialog over Today before What's new and the tour; `Profiles.ownerNameAsked` is kept in the profiles file;
  a rename in Settings answers it too). Every greeting reads `Profile.greetName` through `engine/family/OwnerName.kt` `Greeting`: "Hi, Dana." or
  "Hi there." (layout chooser), Today ("Good evening, Dana."), the tour's first card, "My week" (card line and the page's first line), RunRecap.
- Copy: step feedback `Feedback.text` writes the note (`writtenNote`: "C3", "F sharp", "B flat"), `spoken` keeps "C three"; one Start on Today
  (`TodayCardView(showStart = welcomeBack == null)`: the comeback card's Start replaces the plan's); My songs titles lower their little words
  (`MySongs.lowerSmallWords`: "Canon in D"; never "A", it may be a key); the arcade's locked games are ONE "More games soon!" tile
  (`ArcadeHub`); Balloon pop starts readers at level 1 (`ArcadeStart.level`; `ArcadeBook.record` now moves on from the level played); the arcade
  finish says what each star needs under it (`ArcadeLines.starMeaning`); the locked "Alicia" row waits for its file (`myShelf`); the chord drill says
  "Play C, E and G, in any order and any octave" (`chordPrompt`); the player's "High five!" bubble is "Nice playing." for grown-ups
  (`CheerLines.highFive`); "Show Mum" is "Show a grown-up"; a zero streak says "A fresh start. Play today and a new streak begins."
- Calmer grown-up finish: `Celebration(calm = CalmFinish(line, items, say, onLeave, below))` and the song recap show ONE reward line
  (`RewardQueue.line`: "A sticker for your trail." / "A rare sticker for your trail." / "Something new for the pup to wear." / "A mystery egg for your
  trail." / "+40 XP, level 3 in 120.") and a small "See rewards (3)" chip (`RewardsChip`) that opens ONE `RewardsSheet` (a reward at a time, Next
  reward / Done): the stone's sticker, stickers, a rare one, something to wear, an egg, the house, a record and the level-up (`RewardItem`, built
  by `RewardQueue.of`; a pending level-up is folded in and consumed in `onLeave`, so no second screen follows). One Next button; no XP bar, no
  OneMore card (the recap's Play again is a plain button for grown-ups). Kids keep the reveals one at a time (`KidRewardStage`, each for
  `dwellMs`, a tap goes on), the big button stays pinned.
- Non-readers (kid, `!reader`): `Celebration(picture = true)` is the pup, the stars, the sticker(s) and ONE arrow button (no title, line, stats,
  "Next:" card or text rows; TalkBack still hears them; the one spoken line is the lesson's); "Done for today" the same; `Goodbye(picture = true)` is the
  sleepy pup and one play button (Back closes it); the wrapped gift, the drop cards and the wardrobe reveal come without captions
  (`captions = reader`).
- Day 1: `World.lessonComplete(starter = true)` on a kid's very first finished lesson (empty wardrobe, no lessons yet) opens `Starter.ITEM` (the
  bandana; its practice set at 22 keeps only the cowboy hat) and sticks the first sticker (the stone's own, else the drop) in `Starter.slot(place)`
  (the first slot of the place's scene); `Reward.starter/placedAt`; the reveal keeps the bandana on without asking (`autoKeep`). Dress up opens on a
  slot with something to wear and shows what is open plus ONE "More soon!" tile (a present) instead of padlocks (`MoreSoonTile`).
- Tap the pup to replay (Roy): `ui/pup/PupReplay.kt` (`rememberPupReplay`, `ReplayPup`, `TapSparkle`, `LocalPupVoice`; `engine/pup/PupTap.kt`).
  On Celebrate, the song recap, the arcade finish, the sticker reveal (`DropRevealOverlay`), the wardrobe reveal, the opened surprise (`GiftOpening`)
  and the kid finale (`PupClip(replay, onTap)`), a tap plays the clip again from its first frame (`PupController.playClip`; the clip cue now cancels and
  rewinds the held or playing drawable) or the rig's HAPPY (then CHEER on a party), a 6-star sparkle for 500 ms, and a kid's recorded line
  ("Woof woof! Amazing!") the first tap only (grown-ups hear nothing); unlimited; the pup alone takes the touch, never the buttons; reduced motion is
  the 150 ms fade (`PupMotion.CALM_MS`). PupReplayWiringTest: every finish screen's pup is a `ReplayPup` with a replay.
- Debug extras are one-shot: `DebugRoutes.oneShot(recreated)`; onCreate drops a launch's extras once the activity is recreated (a font or theme
  change, the process coming back), logging `debug routes: extras already used by this launch (recreate), not applied again`. They used to be read
  again (`--es profile`, `--es today`, the seeds). Checked on 5558: two recreates by font scale kept p2, extras not applied.
- Tests: RewardQueueTest, ArcadeFinishHubTest, PupTapTest, PupReplayWiringTest, PolishWiringTest; ProfilesStoreTest, ProfileTest, RosterTest,
  FeedbackTest, MySongsWiringTest, PupWiringTest updated. Emulator walk (screens in app/build/screens/po-*.png, contact sheets po-contact-*.png, not
  committed): onboarding with "Dana" and without a name (layout chooser, Today, tour), a grown-up's lesson finish with the rewards chip and sheet
  (cushion, watering can, level 2), the kid's first lesson (the bandana, `first sticker stuck at garden:sky`), Dress up on day 1, the arcade hub
  and finish (stars, meanings), the non-reader goodbye, and taps on the pup on Celebrate, the arcade finish and the kid recap (log `pup replay #n`).
- Decisions: the unset owner's stored name is "Grown-up" (never "You": the picker and duets print names); the written note keeps "sharp" and
  "flat" as words (no glyphs), only a C gets its octave digit; a grown-up's finish drops the secondary "All lessons" (Back still goes there);
  the starter is the bandana (free, no new art); the arcade star captions are shown, never spoken (no new recordings); the tap-replay voice line is
  an existing recorded kid cheer.
- Expected conflicts: `levels-ages` (Celebrate and LessonScreen's finish: stars, skip, "Try for 3 stars", `RunWords`; ui/Retention's comeback card
  and `Comeback` copy; TodayScreen's greeting), `parents` (TodayScreen's card; the gate, Settings > Family rename now sets the owner's `named`),
  `depth` (RunRecap's numbers where the timing panel goes: the XP line and `drop()` became `CalmRewards`/`KidRewardStage`).

## 2.14 parents
Branch `parents` (2026-10-26, from 2.13.0 063a6422; version not bumped, What's new untouched: the merger does both).
Priya's family walk (docs/PERSONA-WALK-family.md, not committed): a family card on Today, one minutes ledger, a real
daily time, an honest bedtime, a harder and shorter gate. Emulator Fold_PA (a copy of Fold_QA_GU) on port 5562.
- One minutes ledger (engine/brief/MinutesLedger.kt, data/Briefs.kt): the brief's Session, Today and Week, the paw strip,
  the email, Family today and a kid's daily time all read the event log's sessions; one rounding for every minute a
  person reads (counted down, any time at all is at least 1, as PracticeStats always counted). The open session is
  checkpointed every 30 s (MainActivity, repeatOnLifecycle STARTED) and in onPause into one record (prefs "session", out of
  both backup rule files); the first Briefs.init in a process (MainActivity or the email job's alarm) writes the end a
  killed session never got: on screen to its last checkpoint, practice = the profile's ProgressStore totalSeconds now less
  at its start. The practice counters (PlayerScreen, the Playground stage, the arcade, the chords part) register with
  Briefs.addFlusher, so a checkpoint and an end come after their last seconds are written. A checkpoint after midnight
  ends the session first and starts the next; sessions never merge across midnight (Sessions.of with a zone), so a day's
  minutes match the stores' day. Briefs.screenMsToday gives today's screen time. The 2.4 open item ("a process killed
  mid-session loses that session's practice") is closed. MinutesLedgerStoresTest proves it on the real stores.
- Family today (engine/family/FamilyToday.kt, ui/family/FamilyTodayCard.kt): under the Today card on a grown-up's Today when
  the family has kids, one row per child: avatar, name, "14 min playing of 22 min on screen. 2 lessons, 5 stars.", today's
  paw (played, rest day, nothing yet) with the streak. A tap opens that child's brief on Today without the gate (it is the
  grown-up's own Today; every action inside still asks, guardBrief; ParentBriefDialog(gated = false)).
- The brief's first lines (ui/brief/BriefPage.kt): "Can play Twinkle, Twinkle, Little Star with the right hand and find C on
  the keyboard." (Findings.canDo: lessons and songs at two stars or more in 28 days, ids only, written to the wire only when
  there are some and named for the AI's titles; engine/brief/CanDoWords.kt has a skill per Playground lesson, never more than a
  finish shows, other lessons by title, at most 140 characters) and "4 min playing of 8 min on screen."
- Daily time (engine/skin/TimeCap.kt, KidDoors; ui/family/KidTime.kt): off, 10, 15, 20, 30 or 45 min of screen time per
  child (BedtimeStore.capMin, setting "capMin"), in the grown-ups' corner itself and in Family, behind the gate, with what is
  left today. Once reached: a lesson ends at its next step (onStep) or after the next lesson, a song 4 s into its recap, either
  at the latest 2 min on (GRACE_MS); a toy, the arcade or a chord song at once; anything opened afterwards closes at once.
  The goodbye says "That's all for today, Mia. See you tomorrow!" (named, so made on the phone) with "Lessons, songs and
  games wait for tomorrow." and only a Goodbye button; the pup sleeps on his stone and a stone brings the goodbye back; the Play
  sheet's toys and Games and every Songs tile say "Tomorrow" (a tap: the pup says why). My stickers stays open (looking,
  not playing). The cap counts screen time, so the Jam and the games count.
- Wind down (was "Bedtime after the goal"): "After the goal: wind down" with "Lessons close for the day; Songs and the Jam stay
  open.", and when on, "Close Songs and the Jam too" (BedtimeStore.closeSongs, setting "bedtimeSongs";
  Bedtime.songsOpen). With it, the goodnight offers only the goodbye ("Songs and the Jam are asleep too.") and Songs, the Jam
  and the games say "Tomorrow". The brief, the email, Recs and the action card use the new name; "What you did" names
  capMin and bedtimeSongs.
- The gate (engine/family/ParentGateRules.kt): a two-digit sum with a carry and an answer under 100 ("23 plus 48"), or a times
  table from 4, 6, 7, 8 and 9 ("6 times 7"), rolled; open 2 minutes from the last thing done behind it (was 10 from the pass);
  "Lock now" (ui/family/LockNow.kt) heads the kids' corner, Family, the parent brief, Settings and Microphone setup while it is
  open, and leaves a kid's screen with it; it closes on every switch of player and at a fresh start but not on a recreate
  (closesOnOpen), and after more than 30 s in the background (Profiles.gateAwayAt, survives the process). Each close bumps
  ParentGateController.closings: the corner, its Family and brief, and a kid's Settings and Mic setup close with it; the
  corner's Settings, Mic setup and player rows ask the gate again. The three-wrong lockout is unchanged. Show Mum's hold-only
  light gate is unchanged (it only reads the session note; every action in it asks).
- Priya's other findings: P10 fixed (a three-star headline always names its lesson; a day's or a session's brief steps on each
  day, so "A request to hear it is the best praise" no longer comes back every evening; time and day trends only compare whole
  periods, so a first week is never "grew from about zero"; the can-do line). Skipped: P1 (tester switch default on) and P18
  (the onboarding's AI privacy line), both onboarding copy for `polish`; P2 ("Hi, Roy", polish's onboarding name); the
  Low and Info ones.
- Debug (keyless builds): `--es family "Mia:0,Theo:1"` adds kids (name, 1 when they read); `--ei cap <min>`, `--ez winddown
  true|false`, `--ez closesongs true|false`; `--ei onscreen <min>` adds screen time today; `--ei practice` and `--ez sleepy`
  now go through the ledger too (Briefs.debugSession). Walk a capped day: `--es today <next day> --es profile p1 --ei cap 10
  --ei onscreen 9`, then a minute in a lesson.
- Tests: 1757 JVM (1724 before; ParentsWiringTest, MinutesLedgerTest, MinutesLedgerStoresTest, CanDoTest, FamilyTodayTest,
  TimeCapTest, ParentsWordsTest, ParentGateRulesTest and BedtimeTest rewritten), green but PopPrivateTest on this keyless
  worktree. Lint 0 errors. Screenshots: app/build/screens/pa-*.png (not committed).
- Not proven: a kid on a real phone; the 30 s checkpoint's cost on the Fold (one prefs write); force-stop from the recents
  screen on the Fold (on the emulator a force-stop mid-step kept every second of practice the stores had and lost the 11 s of screen time since the last checkpoint); the grown-up's Settings for a
  kid profile closes after the gate's 2 minutes only on an explicit close, not on silent expiry.

## 2.14 levels and ages
Branch `levels-ages` (2026-10-26, from 2.13.0; version and What's new left to the merger). From the persona walk
(docs/PERSONA-PLAN-2026-10-26.md, untracked): day 1 started everyone at the same place, a 9 to 13 year old got the pond and
nursery songs, stars were easy to skip and hard to chase, and the comeback opened a list.
- Who is who (engine/family/Ages.kt, AgesTest): a kid's `AgeBand` (Little, 4 to 7; Big kid, 8 to 13; Profile.band, a kid saved
  before 2.14 reads as Little) and the `Audience` (little kid, big kid, grown-up) with one rule per question: `mapHome`, `tabs`,
  `kidSkin`, `kidCheers`, `firstUnitId`, `allPopSongs`, `songsOpenOnChords`, `arcadeInTabs`, `showsLevels`, `gift`,
  `streakLine`, `voiceSpeed`, `asksLayout`. `Profile.isKid` stays true for both bands: the parent gate, the brief and its kid
  card, email, bedtime, the mic offset, quests and the tester's profile_kind still ask it. `ui/family isKid()` now means the
  kid skin (Profile.kidSkin); MainActivity asks `mapHome` for the home, the Songs place, the next lesson and the finales.
- Big kids: the tabs in Simple (`Simple.layoutOf(audience, ...)`; their own choice holds, never asked at launch), the main
  course (Basics first; placement No, A few, Lots is Basics, Beginner, Intermediate), Songs opening on every song by chords
  (section null is the person's own first section), the arcade on the Play corner (`PlayRow(onArcade)`, "Arcade"), Pup says
  kept, grown-up lessons, player, finish screens and cheer bank, levels and XP, no woofs on Today. Family > the kid > "Make a
  big kid (8 to 13)" / "Make a little kid (4 to 7)" (`Profile.withBand`); a band change reopens the app.
- Adding a kid (ui/family/ProfilePicker.kt): "How old is Leo?" (Little, 4 to 7 / Big kid, 8 to 13), "Can they read yet?", then
  for a reader "Has Leo had piano lessons?" No / A few / Lots (`Placement.kidQuestion`, `Level.kidLine`/`kidSummary`); Go waits
  for the answer (2.6's open item). A pre-reader is not asked and starts in the garden. Lots keeps "Has had lessons"'s start, the
  workshop with the hall's recital as a come-back stone: the hall itself would have reopened eleven stones for every kid placed
  there. Stones placement passed by are drawn as done (warm sand, an empty paw, no stars).
- Skip the garden (engine/kid/KidLevels.kt GardenSkip): a little reader placed at No with the last three garden stones at three
  stars sees "Too easy?" at the top of the map; Skip the garden sets the level to A few (the pond next, the garden's other
  stones passed by), Not now is for good (KidStore.gardenSkipAsked). No gate: nothing is lost.
- Little readers' pop packs (KidPop): Pop, Greatest hits and Rock after the nursery songs on the kid Songs, each the kid chord
  list of that style (Screen.KidChords.chip); folsom-prison-blues, knockin-on-heavens-door and watermelon-sugar are left out by
  title.
- Day one (engine/nav/DayOne.kt, DayOneTest): never and a little open Today's plan on the lesson (`planSession(lessonFirst)`)
  with no chord review until two course lessons are played; the review's words are plain for them (`ChordWords`: "Play a C
  chord", "C, E and G are lit. Any octave counts.", the keys lit). Some and a lot: the check leaves out Find a C (some: five
  notes and Twinkle; a lot: Twinkle; what it leaves out counts as played), no mic ask in the check and no mic banner unless they
  chose the microphone (`progress.useMic`), no Twinkle as Start here, in the plan or in the library (a song by chords instead,
  "Let's start with a song by chords."), and the level and XP seeded from the answer (engine/progress/PlacementLevel.kt: Newcomer,
  Note Spotter, Melody Maker, Steady Hands; a floor written quietly by ProgressStore.seedFromPlacement once the first-run questions
  are done; grown-ups and big kids).
- I know these chords (engine/chords/KnownChords.kt, ui/chords/KnownChordsSheet.kt): the six first chords then the catalogue's
  most used (16), the songs they play counted as they are picked; Save writes each at the known box (LessonStore.know, never
  lowering a box). Offered on Today to some and a lot with nothing known (until answered), and under an empty Songs I can play or
  One new chord away.
- Stars: the 3-star rule is `Stars.three` (a clean run, or 98 percent or more, nothing let go; 90 with the timing within 80 ms
  still counts); wait-mode notes let go reach it through `LessonStars.ofRun(report, letGos)`. Next over a graded step not passed
  asks "Skip this one? It stays at one star." (Skip it / Keep playing); a lesson with a graded step skipped finishes neutral ("On
  to the next." on screen and nothing said, the standing pup's wag, no clip, confetti or fanfare: ui/Celebrate.kt `FinishStars`, one trailing parameter
  marked "2.14 levels-ages"). "Try for 3 stars" on a lesson's finish under three stars and the kid map's Replay chip on stones
  under three stars open the lesson at its first graded step (`LessonStars.firstGraded`; a new key resets the lesson).
- The comeback (engine/Comeback.kt resume): the lesson left part way at its step (Prefs.openStep, kept as the steps of a lesson
  not finished go by; a replay of a finished one never overwrites it), the
  chart or song played last, else the next lesson; never a list. A little kid's card is the pup's as before and opens the lesson
  left, or a stone they know at its first graded step; a big kid's reads "Welcome back." and "Pick up where you left off: <it>.";
  a grown-up's as 2.9. After a week or more away one line names the streak: "Your 12-day streak ended on the 9th. A new one
  starts today." (grown-ups and big kids).
- Debug: `--ei kidstars 1..3` with `--es kidseed <page>:<n>` seeds every stone at that many stars.
- Tests: AgesTest, DayOneTest, KnownChordsTest, KidLevelsTest, ComebackResumeTest, LevelsAgesWiringTest; StarsTest,
  PlacementTest, PlacementCheckTest and four wiring tests follow the new rules. 1754 JVM tests, all green but
  PopPrivateTest.privateSongsMustNotShipPublic (red by design on a keyless worktree); lint 0 errors, 29 warnings (as 2.13).
- Emulator walk (Fold_LA copy of Fold_QA_GU on 5560, deleted after; touch, no mic): a grown-up at a lot (Twinkle-only check, no
  mic ask, Today on "a song by chords" with Riptide as Start here, no mic banner, the chord pick at 16 songs, Level 10 Steady
  Hands); Leo, a big kid reader with a few (the flow, Beginner's first lesson in the grown-up skin, the skip sheet, the neutral
  finish with Try for 3 stars opening step 3, Songs by chords first with all 107, the Play corner's Arcade, Today); Mila, a little
  reader with lots (the workshop, the hall passed by, a Replay chip opening step 2, the Pop pack); Theo, a little reader at No
  (Skip the garden, then pond-1); the comeback for each with `--es today` (the grown-up's G major at step 3 and the streak line,
  Leo's plain card, Mila's card opening a stone at step 2). Screenshots app/build/screens/la-*.png (not committed).
- Open: the plain chord words were checked by tests only (no beginner reached the chord review on the walk); the neutral finish
  for a little kid by tests only; whether Lots should start at the hall rather than the workshop is Roy's call.

## 2.14 depth
Branch `depth`, 2026-10-26; version not bumped (the merger does); emulator Fold_DP on 5564, a wiped copy of Fold_QA_GU. For strong
players (docs/PERSONA-WALK-more.md, Sam: "thin timing feedback", "98% gives 2 stars", "sight-read has two levels and no staff",
"Level 1, Newcomer"; -adults.md, Marc). Six parts, the rules Android-free in engine/ with JVM tests.
- Perform timing (engine/PerformTiming.kt): `PerformScore.timings()` keeps every graded note (its time, keys, offset in song ms,
  null for a miss; `Recap` itself is unchanged, it is logged and built on every key). `PerformTiming.of(notes, barMs, beats, speed,
  midi)` puts each note in its bar (`TroubleSpots.barIndex`, so "bar 3" is the recap's "Loop bar 3") in real ms (divided by the
  speed), gives each bar a verdict (`OFF_MS` 60, between RunWords' 25 and 80: messy with a miss or early and late together,
  rushed when a quarter of its notes or more came early and none late, dragged the other way, clean otherwise; a bar with nothing
  to play has none) and one plain line, strongest first: one beat early or late in two bars or more ("You rush the first beat of
  bars 3 and 7.", only notes within 0.1 beat of a whole beat name it), nearly every note to one side on a MIDI keyboard (points at
  the offset), rushed or dragged bars, a lean over the whole run, uneven bars, "Your timing was steady all the way through."
  (A run with no note in time says so instead: "No notes came in time, so there is no timing to show yet.")
- The recap (ui/player/TimingPanel.kt, placed by ui/RunRecap.kt in its kid and grown-up branches; branch `polish` owns the recap's
  layout): `RunEnd.timing` (and `flats`), set by `RunEnd.timed(...)` at all three Perform ends in ui/PlayerScreen.kt (library
  song, generated song, pop run). A grown-up sees "Timing", the star rule against the run, a strip on a small stage (one cell a
  bar in Good, PupGold, LeftHandColor or WrongGlow, its number in it, a key), the line in the accent, "Tap a bar to see its notes"
  and a tapped bar's notes ("Beat 2 and", the keys, "120 ms early", "on the beat", "missed"). A kid sees only the strip, a face per
  bar and never a sad one (clean grins, rushed and dragged an "oh", messy a wavy grin), no number, no words, no taps.
- Live tick (ui/HitLights.kt `tick`, pooled like the grade words): a Perform hit puts a short mark in the hit line's band at its
  key's column, left of a faint centre notch when early, right when late, up to half a white key at the good window's edge (amber
  early, blue late, white on the beat), for 650 ms. Never a word. Keys are now timed between frames in Perform
  (`PlayerVars.tickNanos`, up to 250 ms past the last frame): the transport moves a frame at a time, so a key read up to a frame
  early before.
- The song's star rule (engine/PerformScore.kt `songStars`, `SongStars`): 3 = 98% or more played (the recap ring's accuracy, so
  one miss in fifty at most) and at least 9 of 10 notes in the good window; 2 = two misses at most, or at least 3 of 4 in time;
  1 = reached the end. `Stars.of` (the song recap, a kid's words and
  party, the brief's song stars, the duet line) uses it; `Stars.perform` (a lesson step, LessonStars, Bites) is untouched for
  branch `levels-ages`. The recap shows "3 stars: 98% or more, and 9 of 10 notes in time." and "This run: 1 miss, 40 of 42 notes
  in time." (the 2-star rule as well under one star). Decision: the brief said "3 = no misses and 90% in time" and "98% gives 3",
  which cannot both hold for Sam's run (98% accuracy counts good plus OK, so a 98% run has a miss: 40, 1, 1). "No misses" became
  "98% or more" (the number the ring shows; levels-ages' lesson rule also gives 98% its third star) and the timing half stays, so
  a run with every note played but few of them in time never gets three. Sam's exact run is 3 stars; so is one with nothing missed
  and 41 of 42 in time, every note early (bias -132; the old average-timing test gave 2). Both walked.
- MIDI timing offset (engine/MidiOffset.kt, audio/MidiDevices.kt `offsetMs`, ui/MidiTiming.kt): -100 to +100 ms in steps of 5, 0
  by default, kept per phone in the "mic" prefs file (`midiOffsetMs`, carried by a backup). Settings > Microphone > "MIDI keyboard"
  (a Sub, so SettingsWiringTest's `Section("Microphone")` stands): a slider snapped to 5 ms, "Back to 0", and "Tap along to
  measure", a dialog with four count-in clicks and eight to tap (750 ms apart, about ten seconds). The offset is the median of tap
  minus click over taps within 250 ms of a click (taps past 80 ms of the first median left out, at least 5, else "Try again").
  Applied to Perform's scoring only: `keyStruck(midiOffsetMs)` adds it to the latency `Transport.noteInput` gets, for MIDI
  note-ons only; the recording, Wait mode and the lights are untouched. Positive: the keyboard is heard late, its notes move earlier.
- Staff sight-reading (engine/SightStaff.kt, ui/sight/StaffDrill.kt, ui/SightReadScreen.kt): eight levels. The old pieces are 1
  and 2 (best `sight:<n>`, time, lower is better); 3 to 8 are a two-minute drill on a drawn staff (the theory glyphs of
  ui/theory/Draw.kt, engine/theory/Music.kt): treble C to G, the treble staff (C4 to A5), the bass staff (E2 to C4), both staves
  (middle C on either), sharps and flats (two notes in five altered, never E or B sharp, F or C flat), rhythm (a 4/4 bar at 72 bpm
  with clicks and one bar to count in, the next bar dimmed beside it, a cursor, each note graded by PerformScore, a note let pass
  counts as wrong). A note level takes the right key (touch, MIDI or the mic); any other key counts wrong and the note stays. Best
  per level `sightDrill:<n>` (most right, then fewest wrong; cleared by Reset progress). Who has 3 to 8 (`SightLevels`): a
  grown-up in Advanced or Full, or placed at Some or A lot; a kid who reads (CoursePath's big kid) with a parent's "Has had
  lessons". ponytail: levels-ages' 9 to 13 shape should open them too. Learn's row then says "Four new bars, then notes on the
  staff. Eight levels." Eighths have flags, not beams.
- Today's next challenge (engine/nav/NextChallenge.kt, `SessionPart.Challenge`): a grown-up placed at Some or A lot, or whose next
  lesson is past the first three units (Basics, Beginner, Rhythm; "level" read as course unit, decided), gets one item at their
  level, a kind a day in turn (`(epochDay + profile id hash) mod 3`): a library song in Perform at a target tempo (medium songs at
  85% of their tempo at tier 1, hard songs at all of it at tier 2 = A lot or Keys and on; never above the song's own tempo; the
  next song not three-starred each time the kind comes round), a staff drill (level 4 or 6, one up once a best there reaches 20
  right, goal one more than the best and at least 15) or chord changes (I-V-vi-IV or I-vi-IV-V at 80 bpm, ii-V-I or the blues at
  100, keys in turn). `planSession(..., challenge)`: it comes last and stands in for the Continue song played whole (a worst bar on
  a loop stays). Today's row ("Next challenge: 3 stars at 90 bpm", the flag icon), the interstitial, the chips, the quest (a
  challenge song is the song task), and no "Start here" easy song or "Let's start with an easy song." beside it ("Hi, I'm your
  coach. There's a challenge at your level in today's plan."). Practice today walks it: the player in Perform at the target speed
  (closing the recap goes on; `daily: challenge ... met` in the log), or the drill at its level with its goal ("7 of 15 right",
  "Challenge met!", "Go on").
- Levels: names to level 40 (21, 23, 25, 27, 29, 31, 32, 34, 35, 37, 38, 39 added). LevelLadderTest works out a daily
  intermediate's month (about level 34) from the XP table and asks every level to it plus five to have its own name. You reads
  `ProgressStore.level`, and the recap's bar caption takes the store's level (`xpBarFor(before, after, level)`), so the level that
  branch `levels-ages` seeds from placement shows on both. Nothing is seeded here: an A lot player reads "Newcomer" until that
  branch merges.
- Debug: `--es screen sight --ei level 1-8 [--es midi "<ms>:<key>/<vel>,..."]` (a script fixes the seed at 1 and plays from the
  drill's Start; the drill logs its notes, `sight drill: notes ...`, and level 8 its bars with beats); `--es screen settings --es
  midi ...` (from the calibration's Start); `--ez daily true --es midi ...` reaches a challenge part too. A script into a song now
  starts with the transport's first frame, on the frames' clock (`MidiDevices.debugPlay(script, fromUptimeMs)`), so a slow first
  frame no longer puts every scripted note early; a loaded emulator still wanders 30 to 50 ms run to run, so script early or late
  notes at 100 ms or more.
- Tests: PerformTimingTest (11), MidiOffsetTest (4), SightStaffTest (7), NextChallengeTest (5), LevelLadderTest (2),
  DepthWiringTest (6); ProgressionTest (level 41 between ranks) and KidWordsTest (a song's kid words follow the song rule) adjusted.
- Emulator walk (Fold_DP, emulator-5564, fresh data: onboarding "A lot", Full, keys or MIDI; `--es midi` scripts): Today with the
  challenge and the new greeting (dp-01); Practice today to the challenge, the level 6 drill, 20 right and 1 wrong for a goal of
  15, "Done for today" (dp-02 to dp-06); Twinkle in Perform with the first beat of bars 3 and 7 120 ms early: the live ticks
  (dp-07, dp-07b), the panel's "You rush the first beat of bars 3 and 7." and bar 3's notes (dp-08, dp-09, dp-09b); 41 of 42 in
  time with nothing missed at bias -132: 3 stars and the line pointing at the offset (dp-10); Sam's 40, 1, 1 at 98%: 3 stars with
  the rule and the run beside them (dp-11, dp-11b); the kid strip (skin demo, dp-17); levels 3 to 8 (dp-18, dp-18b, dp-19 to dp-22; the rhythm level 115 right
  and 7 wrong over two minutes); the offset row, the calibration's three states and 50 ms saved (dp-12 to dp-16); Learn's row
  (dp-23); You at level 4 (dp-24); a sharp on the bass staff (dp-18-sight-level-7-sharp) and a level 7 challenge, "Challenge
  met!" (dp-04b, dp-05). The other two challenge kinds on a re-made Fold_DP (`--es today 2026-10-27` and `2026-10-28` with
  `--ez daily true`): ii-V-I in F at 100 bpm and Rondo alla Turca at 100 bpm (its own tempo at tier 2), each in Perform to its
  recap with the timing panel, Close going on to "Done for today" (dp-25 to dp-30). A slower target (tier 1, speed under 1)
  rides PlayerStart.speed, the comeback's, and was not walked. Screenshots in app/build/screens/dp-*.png (not committed).
- For Roy, on the Fold with the Yamaha: whether 60 ms is the right line for rushed and dragged; the tick's size at 120 Hz; the
  calibration with real taps (the scripted run found 50 ms for taps scripted about 40 ms late); the drill's keyboard on the cover
  screen; whether a challenge should replace the plan's whole-song part or sit beside it.

### 2.14.0 status (integrated 2026-10-26, branch `release-2.14`, versionCode 30; emulator-5558 Fold_QA_GU only, not on Roy's phone yet)
The four 2.14 branches merged in the order polish, parents, levels-ages, depth (the merge commits name every conflict and
choice). Test baseline: 1863 JVM tests, all green, PopPrivateTest included (a keyed worktree); lint 0 errors, 30 warnings
(the branch sections above give each branch's own count). What's new 2.14.0: three lines (big kids and a start at your level;
the family card, a daily time limit and Lock now; tap the pup, timing bar by bar). WelcomeTest checks them.
- Two 3-star rules, each in its place, never or-ed: a lesson step is `Stars.three`/`perform` (levels-ages: clean or 98% with
  nothing let go, 90% with the timing within 80 ms); a song's Perform run is `songStars` through `Stars.of` (depth: 98% AND
  9 of 10 notes in time), which keeps levels-ages' `letGos` (anything let go: two stars at most). Each place says its rule in
  one frame: the recap's TimingPanel `SongStars.RULE` ("3 stars: 98% or more, and 9 of 10 notes in time.") and "This run: ...";
  a grown-up's or big kid's lesson finish under three stars `Stars.LESSON_RULE` ("3 stars: steps played clean or at 98% or more
  (90% with the timing within 80 ms), and nothing let go.", "80 ms" held by a no-break space) and "This lesson: 1 of 3 steps
  at 3 stars." under its stars (the calm finish's reward slot). A little kid's finish has no numbers.
- Today: `greeting(name, easy, challenge)`: the challenge line, then the song by chords, then the easy song, all with the name;
  one Start (a comeback's); the family card right after the Today card (a grown-up's Today only: it opens a brief without the
  gate and big kids see Today), then I know these chords. Continue: a challenge in the plan wins (no Start here), else the easy
  first song, else the easiest song by chords. `planSession(..., lessonFirst, challenge)` takes both.
- Big kids (`Profile.isKid` true, `kidSkin` false) stay kids for the grown-ups: BigKidGrownUpsTest. Wind down, the goodnight
  after the goal and the goal's well done in LessonScreen ask `anyKid`; a big kid's grown-up finish reads "Done for today" into
  the goodnight. The kid doors (MainActivity `kidDoor`) cover the tabs' screens too: Practice today, Learn chords, Progressions,
  Sight-read, Ear training and Theory are LESSON doors, the chord games a GAMES door; Practice today's lesson ends at its next
  step once the time is up, as a lesson from Learn does; no comeback card (the map's or Today's) offers a lesson once the day
  is closed. `cheer_pop`'s profile kind is the profile's (`CheerPops.profileKid`).
  The brief's next lesson (AppEffects) and the email's map page (BriefEmail) ask `mapHome`. Skin, not safety: the pup tap's woof,
  the non-reader goodbye picture, the day-1 starter and the song recap (RunRecap `kid` and its words) follow `kidSkin`, so a big
  kid reads the grown-up recap with the timing panel. `SightLevels.staffOpen/open(..., bigKid)`: the grown-ups' rule for them.
- Polish with parents and levels-ages: a picture goodbye (little non-reader) whose songs are closed or whose time is up has the
  goodbye as its one button; in a picture finish "Try for 3 stars" is the repeat icon (words for TalkBack); the pop packs, the
  map's Replay chip and Try for 3 stars ask the cap first.
- Emulator smoke (5558, fresh install, keyed build through scripts/adb-route.ps1; Help Roy test turned off right after
  onboarding; screenshots app/build/screens/rel-*.png, not committed): Sam at A lot (level 10 Steady Hands, Today with the
  ii-V-I and staff-drill challenges, the chord pick at 9 songs); Leo (big kid, reads, a few) and Mia (little, not reading) added
  with the sum gate (hold, then "75 plus 17"), Family today on Sam's Today and not on Leo's; Mia's first lesson: the picture
  finish, the bandana, the repeat icon, two pup taps (`pup replay #1`, the woof once); Twinkle in Perform by a MIDI script: the
  timing panel, the rule and run lines, the calm line and its chip and sheet; a grown-up lesson at two stars with the lesson
  rule and Try for 3 stars (opened step 3); Leo's daily time reached in Practice today (the grace closed it before the fix, the
  next step after it) and Start closing at once; Mia capped: the picture goodbye with its one check button, and after a week
  away no comeback card offering a stone over it (it did before the fix); Lock now; comebacks for Sam (the streak line) and Leo
  ("Pick up where you left off: Your first melody.", step 2). No crash.
- Open for Roy: big kids get no next challenge (depth's `NextChallenge.eligible` is grown-ups only) and no What's new or tour
  (`Welcome.next` asks isKid); a capped big kid's tabs still show the plan and the library (each closes at once when opened,
  no "Tomorrow" on them); big kids' arcade hub copy ("Pick a game!") stays kid-style; the lesson rule line's length on the
  cover screen.

## 2.15 posthog
Branch `error-tracking` (2026-10-27; version and What's new left to the merger). Roy: run the PostHog wizard for error
tracking (project 680038, us.posthog.com) and "connect any features you recommend and have for the app through PostHog".
Everything goes out only while Help Roy test is on, on a build with POSTHOG_KEY; the keyless build still has no PostHog class.
The table of events, properties, flags and error reports: analytics/EVENTS.md. Roy's clicks in PostHog: docs/POSTHOG-SETUP.md.
- The wizard (`npx -y @posthog/wizard@latest error-tracking --project-id=680038`) did not run: the npx cache held a broken
  posthog-node (no `index.node.mjs`; a clean install in the scratchpad fixed that), then it refused without an interactive
  terminal (winpty too), and its only sign-ins are a browser OAuth hand-off or a personal API key (phx_), both Roy's. Done by
  hand instead; the wizard would not know the posthog/noposthog source sets or the gradle secrets anyway. If Roy runs it later
  in a terminal, read its diff: keep nothing that puts a key in the source or the SDK outside src/posthog.
- Error tracking (analytics/Errors.kt, the rules in engine/tester/ErrorRules.kt): the door turns on the SDK's uncaught exception
  autocapture and native crash capture (the speech library), no exception steps. Roy's project had Exception autocapture off
  (its remote config, cached by the SDK, said `autocaptureExceptions: false`), which switches the SDK's crash handler off, so
  `Errors.installCrashHandler` puts the app's own in front: a crash goes out as fatal (`where` uncaught, `handled` false),
  written to the SDK's queue at once (its queue writes fatal records synchronously) and sent at the next start; when the SDK's
  handler acts too, its copy meets ours on one limiter key (place, simple class name, message) and is dropped. ANRs: the SDK
  has none, so `Errors.reportPastExits` reads Android's
  ApplicationExitInfo (11 and up) at the next start, each new ANR as `ApplicationNotResponding` with the main thread's stack
  from Android's trace (a watermark in tester.xml; the first start only sets it). Handled exceptions go through one helper,
  `Errors.report(where, throwable, extra)`, at: `voice_engine` and `voice_utterance` (audio/Voice.kt), `natural_voice` and
  `natural_voice_load` (NaturalVoice), `ai_transport` (data/BriefAi.kt wraps OpenRouterTransport), `email_send`
  (data/BriefEmail.kt wraps Brevo; the diary too), `midi_refused` (with the Problem) and `midi_pick` (My songs),
  `song_import`, `pup_clip`, `anr`. Calls not made on purpose (metered, no key, the URL) are not reported.
- Privacy: `ErrorScrub.message` takes out addresses, keys and bearer tokens, long opaque tokens, links, paths, file names,
  anything quoted, phone-like digit runs and the family's names, one line, 200 characters; `ErrorReport.props` keeps only
  extra keys of the app's own that hold no denied word. `Errors.beforeSend` (the door's `addBeforeSend`) does the same scrub
  on every `$exception`, the SDK's own included, so autocaptured messages never go raw. Limits: one per place, class and
  message in ten minutes, 30 a day, kept in tester.xml (a crash loop cannot reset it). Log lines: `errors: reported <where>
  (<Class>)`, `errors: reported uncaught (<Class>, fatal=true, is_error_test=..., is_emulator=...)`, `errors: <where> not
  sent (<why>)`; never the message.
- Test traffic: super properties `is_emulator` (BuildMarks.isEmulator, true or false, never missing), `build_flavor` (`debug`
  keyless, `tester` keyed debug, else the build type) and `app_version`, registered at start and stamped by beforeSend on any
  event that went before. The debug route `--es screen errortest` (onCreate and onNewIntent, through DebugRoutes; keyed builds
  via scripts/adb-route.ps1) sends one handled `ErrorTestException`, then throws an uncaught one four seconds later; both
  carry `is_error_test` = true.
- Events (engine/tester/AppEvents.kt is the catalog and the builders; analytics/Events.kt sends the screen ones): from the
  brief's own log in TesterTally, no screen code: `lesson_step_passed`, `song_played` (was `song_run`; `my_song` for a song of
  the person's own, `accuracy_bucket`), `chord_chart_played`, `arcade_game_played`, `session_length` and `practice_session`
  (minutes buckets, the kinds of play), `layout_chosen`, `time_cap_set`, `placement_result` (from the brief's setting
  events). One line at each place: `app_open` (Tester.init and back), `sight_drill_done`, `daily_plan_started` and
  `daily_plan_finished`, `onboarding_step`, `big_kid_made` (Profiles.create), `family_card_opened`, `brief_email_set_up`
  (FamilyAddress verify and stop), `time_cap_reached` (BedtimeStore.capShownOn), `gate_opened` and `gate_failed` (the sum
  pad), `tour_card_seen`, `mic_permission` (MainActivity's onRequestPermissionsResult sees every launcher's answer), Listen
  runs and Hear the band. `mic_not_heard` is mic-trust's (in the catalog only).
- `profile_kind` has three values: `kid` (little), `big_kid`, `adult` (Tester.profile reads the roster's band); retention and
  cheer events made with a kid flag are refined to `big_kid` in Tester.capture. New super property `layout` (Tester.look from
  MainActivity) and `plain_look` (Tester.look's second argument, for plain-mode to pass). Fixed on the way: a My songs id is
  its title's letters plus a hash, and went out raw in `song_run` and screen names; TesterRules.safeId and AppEvents.songId
  catch it now.
- Flags (engine/tester/Flags.kt, read in one place through AppFlags in analytics/Events.kt; a value kept for the profile's
  visit once it came, the local default until then): `plain_look_offer` (boolean, default true, for plain-mode's offer) and
  `cheer_frequency_default` (`often`, `less`, `off`; default often), which Prefs.cheerFrequency reads for a profile that never
  chose. `sendFeatureFlagEvent` is on now (experiments need the exposure events).
- Copy: Help Roy test's line and the default notice say "error reports" too; the privacy page and docs/privacy-policy.md say
  kid, big kid or grown-up and what an error report carries.
- Build: `-Psharpears.posthog=false` builds the keyless door on a PC with the key (`:app:compileDebugKotlin
  "-Psharpears.posthog=false"`, and its unit tests).
- Tests: ErrorRulesTest (the scrub, the limiter across restarts, the props, the marks, ANR watermark and trace), AppEventsTest
  (no denied key in the catalog, every `TesterEvent("...")` in the code is listed, EVENTS.md lists every event and property,
  my_song and the bundled ids, the brief's events, sessions and parts), FlagsTest (defaults, odd values, one reader),
  ErrorsTest (nothing sent while not recording, beforeSend's scrub, test mark and limit across a restart),
  TesterWiringTest (the keyless door names no SDK; the door's error config; each risk point reports), TesterRulesTest updated.
- Emulator (Fold_ET, a config-only copy of Fold_QA_GU on emulator-5566, deleted after; the keyed debug APK, so it sent to
  Roy's project; Help Roy test on by default; nothing tapped). Queued with `is_emulator` true, and the SDK's disk queue
  drained after each run (that shows they left the phone; PostHog's acceptance is not visible from here: Activity filtered
  by the distinct_id shows it), 2026-10-27 UTC, distinct_id
  `0a8925c2-82ea-4169-9cf4-5c7ae4b8f24a`, every event `is_emulator` true, `build_flavor` tester: 15:14:58 to 15:15:01
  Application Installed, tester_default_on, app_open, profile_kind, Application Opened, $screen (the onboarding), and a
  masked session replay; 15:15:25 `$exception` where error_test (handled, `is_error_test` true); the crash at 15:15:29 was not
  sent (the project's autocapture off, see above: the fix followed); 15:19:52 to 15:19:54 app_open, profile_kind, Application
  Opened, $screen; the second error_test at 15:19:52 limited, not sent; 15:19:56 `$exception` where uncaught (fatal,
  `is_error_test` true), queued at once and gone with 15:20:17 to 15:20:20's app_open, profile_kind, Application Opened and
  $screen after a plain relaunch (the queue empty by 15:20:56); force-stopped 15:21:04. Three short replays. Not exercised:
  an ANR (only the watermark was set) and a native crash. Logcat: `errors: reported
  error_test (ErrorTestException)`, `errors: error_test not sent (limited)`, `errors: reported uncaught (ErrorTestException)`;
  no "phc_", "sk-or-", "xkeysib", "Bearer" or "@" from the app; the crash buffer holds only the two test crashes.
- Open for Roy: the PostHog clicks (docs/POSTHOG-SETUP.md); deleting the test events above if he wants them gone (they are
  filtered out by `is_emulator`); the plain-mode merger wires `plain_look` and `plain_look_offer`; nothing ran on a phone.

## 2.15 mic trust
Branch `mic-trust` (2026-10-27, from 2.14.0 7f73a6f4; version and What's new left to the merger). From docs/MIROFISH-REPORT-2026-10-26.md
(untracked; simulated personas, not users): 25 of 40 raised microphone privacy before install, 23 of 40 doubted mic accuracy on real
pianos and in noisy rooms, 12 asked for a clear "could not hear" state. Emulator Fold_MT (a config copy of Fold_QA_GU, audio input
off) on 5562, deleted after.
- The words come from build facts (engine/MicTrust.kt; MicTrustTest walks all 96 combinations). `MicFacts`: can keep recordings, keeps
  them now, review clips sent, the tester dashboard, the diary, AI brief, email brief; `ui/MicCard.kt micFacts(mic)` reads
  `MicInput.canRecord/keepRecordings`, `Reporter.enabled`, `Tester.hasKey` (never `rowShown`: the row shows on keyless builds where
  nothing is sent), `Tester.diaryBuilt`, `BriefAi.hasKey`, `BriefEmail.hasKey`. A build that keeps recordings never says "none of it
  is kept" or "gone straight away" and always says `MicTrust.KEEP_LINE` ("This test build keeps the last four practice recordings on
  this phone to tune the listening. Turn this off in Settings."); a build without the dashboard never names Help Roy test; "None of
  it is sent anywhere" only when no clip can go (review off, nothing kept). Settings > Microphone keeps the longer `Recordings.KEEP_LINE`.
- The microphone card (`MicTrust.card`, `MicCardDialog`): "How the microphone works", a lead, What it listens for, What happens to the
  sound, Kids' profiles, Playing without the mic; "Allow the microphone" (then Android's prompt) and "Not now". Every RECORD_AUDIO
  request goes through `rememberMicAsk(mic)` (MicTrustWiringTest fails on any other; the brief's dictation, AskBox, is speech and keeps
  Android's prompt): granted at once when allowed, else the card first. Its answer is phone-wide in the "mic" prefs (`micCardSeen`,
  `micNotNow`). Not now answers false and the screen stays on its keys, quietly (no refused line; onboarding sets useMic false, so no
  mic banner on Today); screens that ask by themselves (`ask(auto = true)`: the play corner's toys, the placement check) never ask
  again after it; a mic button tapped later shows the card again, and the picker making a kid shows it for each new kid (a new
  child is a new decision; not walked: the AVD was gone, MicTrustWiringTest holds it). A kid's card is a grown-up's: the parent gate
  first (`ParentGateController.guard(action, onCancel)`, new: leaving the gate counts as Not now), the lead names the child ("Mia's
  games can listen..."); a kid's screen never puts Android's prompt up by itself once the card was answered. The picker making a kid
  shows it with no second gate (`gated = false`: adding someone is behind the gate once a kid is on the phone; the first kid is
  made by the grown-up who set the phone up). `LocalMic` (MainActivity, both roots) gives the onboarding and the picker the mic.
  Reached later as "How the microphone works" (`MicCardInfo`, one Close) from Microphone setup (both states) and the privacy page.
- Privacy page (ui/AboutScreens.kt): "Sharp Ears has no account and no ads. In short:" then `MicTrust.privacy(facts)`: What the app
  listens to (with the card's button), What stays on this phone (names, progress; a child's profile holds a first name, an age group and
  their playing, no birthday, no photo, and "no voice" only on a build that keeps no recordings; deleting a person removes their progress
  and brief; backup never carries recordings), What leaves this phone (only what the build has: the AI brief's findings with no names and
  no sound, the email brief once set up, Help Roy test's screen recordings and events, never sound, the diary, review clips on a test
  build; YouTube always, with its two links). At most 150 words each (MicTrustTest; on the Fold_MT cover screen the first two fit one
  screen together). The old Microphone, What is stored and Internet sections are gone; Test recordings (the clips paragraph and
  Microphone setup), The parent brief, The brief by email, Testing, Speech and MIDI follow unchanged.
- Could not hear (engine/hints/MicHearing.kt, MicHearingTest): while the mic listens and the learner is expected to play, a level reading
  every 100 ms, the matcher's unpitched jumps (`mic.noise`, the watchdog's signal), and any key (mic strike, wrong key, touch, MIDI)
  starting the clock again. NOISE: 4 s (`NOISE_MS`) with no pitched onset and 3+ jumps (`NOISE_JUMPS`) or half the readings at -45 dBFS
  or louder (`LOUD_DB`, `LOUD_SHARE`). SILENCE: 6 s (`SILENCE_MS`) with 90% of readings under -60 dBFS (`QUIET_DB`, `QUIET_SHARE`), no
  jump, and nothing heard yet in the step (decision: a learner thinking in a quiet room after playing is not told to turn the piano up
  as the 6 s hint glow starts). Once per step (`newStep`: a lesson step's or a stage's player is new; the full player's each Play),
  twice a minute app-wide (`MicInput.hearingLimit`). The clock holds (`hold`) during a demo or a hint played through the speaker
  (`mic.deaf`), the voice speaking, Listen, a count-in, a recap, the noisy-room offer, the hint itself, Wait mode between groups, and a
  finished injection (the mic not listening).
  Tuned on Roy's recordings (gitignored fixtures, copied in for the test, never committed): level alone cannot carry noise (his room
  reads -58 to -66 dBFS between notes in every recording), the jumps do; the TV session gives noise at 4.1 s and no key; no recording
  ever gives silence; the scale with MIDI truth gives one hint, in its only pause of 4 s or more (9.7 to 14.9 s, talking). Synthetic
  Gaussian noise bursts (test/RoomNoise.kt) pass for a key in the player's matcher about once a second (strict keys: none); real TV
  passes for none, so the player's noise walk injects the TV recording.
- The hint (ui/hints/NotHeardHint.kt): "I can't hear the piano clearly." with "It's a bit noisy here. Try moving the phone closer to the
  piano." or "I can't hear anything yet. Is the piano's volume up?", then "Move the phone closer" (dismiss) and "Use the on-screen keys"
  (this step on touch: the player's `micOn = false`, never `prefs.micDefault`; a stage's `StageHearing.touchOnly` stops its ear, its keys
  still play). At the top of the lane under the bar (player, lesson steps: `HearingWatch` in ui/PlayerScreen.kt) or of the stage
  (PlaygroundStage draws it from `LocalStageHearing`, set by `rememberStage`'s `StageHearingWatch`; the drum and claps, `rememberListening`,
  are left out: no pitch by design). Grown-ups and big kids: words only. Little kids (kidSkin): the listening pup beside it, and the pup
  says the cause line in his recorded voice (`Voice.sayInPupVoice`: a recording or Kokoro, never the platform voice; the two lines are
  kid lines at 0.85, rendered with render_voice.py, 3972 voice files). Logged `mic: could not hear the piano (noise|silence)` and
  `playground: ...`; `BriefEvent.MicNotHeard` ("notHeard", cause only) feeds the brief's room section (`BriefFormat.roomLines` /
  `notHeardLine`, the email's "Mic:" line, both only when there was one; `Stats.notHeardNoise/notHeardQuiet` go on the AI's wire only
  above 0) and the tester analytics (`mic_not_heard` with `cause`, through TesterTally).
- Room check (Microphone setup, `RoomCheckSection`, engine `RoomCheck`): "Play C, E and G, one after another. It takes ten seconds."
  C4 E4 G4 with strict keys, the same rule: all three heard and never noisy "Heard clearly"; notes heard in a room the rule calls noisy
  (a 4 s stretch between notes, or 3 jumps in 4 s at any time) "Heard, a bit noisy"; none, or not all three, "Couldn't hear: try
  closer". Logged `room check: CLEAR heard=[C4, E4, G4] noisy=false` (with `(jumps)` or `(stretch)` when noisy).
- Fixed on the way (MicInput): the level meter's post mark was never reset, so after every mic restart the meter (and anything reading
  `mic.level`) froze for as long as the session before had run; an injection's end cleared the label of a mic started right after it;
  Mic setup's "Heard C4" counted every strike.
- Debug (keyless builds): `--es screen micsetup [--es inject <wav>|synth:...]` (the room check hears the injection), `--es screen
  privacy`. Noise and silence for walks: a WAV copied into the app's files (`adb shell "cat /data/local/tmp/x.wav | run-as
  com.bigpapituna.sharpears sh -c 'cat > files/x.wav'"`, then `--es inject /data/user/0/com.bigpapituna.sharpears/files/x.wav`) and
  `synth:r,r,...@1000` (rests are near silence).
- Tests: MicHearingTest (17), MicTrustTest (8), MicTrustWiringTest (6); SpokenCatalogTest with the two new kid lines. All green but
  PopPrivateTest.privateSongsMustNotShipPublic (keyless worktree): 1894 JVM tests. Lint 0 errors, 40 warnings, none on a line this
  branch added (checked against `git diff 7f73a6f4 -U0`; the 2.14.0 note above says 30, the other ten predate this branch).
- Decisions: the brief's event is `notHeard` (the log's short names), the tester event `mic_not_heard`; the card lists the tuner and
  Microphone setup with lessons, songs and games (the page's list). After merging `show-off` or `plain-mode`, rerun SpokenCatalogTest
  and `render_voice.py --check`: the catalog has to match the merged set of voice files.
- Emulator walk (Fold_MT, 5562, fresh data; screenshots app/build/screens/mt-*.png, not committed): onboarding to "Microphone" and
  Finish, the card (mt-03), Not now to "You're all set" and Today with no mic banner (mt-04, mt-05); Microphone setup unallowed with the
  card's link (mt-06), Allow microphone showing the card again, Allow, Android's prompt (mt-07, mt-08), the room check: clear, a bit
  noisy, try closer (mt-09 to mt-13); Twinkle in Wait with injected silence: the silence hint at 8 s, then "Use the on-screen keys" (mic
  off, the run goes on; mt-14, mt-15; `notHeard` with cause silence in the brief's log); Finger numbers' Play step with the TV
  recording: the noise hint at 6 s, no voice for a grown-up (mt-16); the Jam's own ask for a grown-up and its Not now (mt-17, mt-18); Mia
  (little, pre-reader) opening the Jam: the gate, then the card naming her, Allow (mt-19, mt-20); Mia's High and low stage with talking
  noise: the hint with the pup, said in his recorded voice, then the on-screen keys (mt-21, mt-22); the privacy page on the inner and
  cover screens and the card from it (mt-23 to mt-26).
- Open for Roy: on the Fold with his Yamaha and a TV on, whether 4 s and 3 jumps feel right and whether silence ever fires in a real
  quiet room (the emulator's own mic input reads -3 dBFS, so it was off for the walk); a Playground coach's "Here it is again." can follow
  the pup's could-not-hear line within a second; the toys (Jam, Pup says, Clap along), chord and ear games, the tuner and the arcade ask
  through the card but show no could-not-hear hint (player, lesson steps and the Playground's key stages only).
- Expected conflicts: `plain-mode` (PlayerScreen's lane overlays and its new HearingWatch; PlaygroundKit's rememberStage; Voice.kt; the
  hint's pup is shown only for kidSkin, so Plain's rule for grown-ups and big kids already holds); `show-off` (OnboardingScreen's mic ask,
  a few lines near the top; MainActivity's two CompositionLocalProviders gained `LocalMic`).

## 2.15 plain look
Branch `plain-mode` (2026-10-27, from 2.14.0 7f73a6f4; version and What's new left to the merger). docs/MIROFISH-REPORT-2026-10-26.md
(untracked): in the simulated launch month 23 of 40 personas found the mascot, the cheers and the rewards childish and 25 of 40 asked for
a plain mode with the pup, cheers and streaks off (10 to 12 year olds and adults most; under-sixes loved the pup, so a choice, not a
removal). Emulator Fold_PL (a wiped copy of Fold_QA_GU, config only) on 5560, deleted after.
- The switch: Settings > Playing > "Plain look" ("No pup, no cheers, no streak counter. Just you and the piano."), right under the layout,
  per profile (Prefs `plainLook`), off by default, in every layout (`Simple.SettingsPart.PLAIN_LOOK` is an essential), offered to
  grown-ups and big kids only (`PlainLook.offered`): a little kid's Settings never shows it and a little kid's profile ignores a stored
  true (`PlainLook.on(audience, stored)`; a big kid made little again keeps the value, unused). While on, "Step sound" under it (Prefs
  `plainStepSound`, off). Each change is a settings event (`Briefs.setting("plainLook"|"plainStepSound")`; the brief's "What you did":
  "The Plain look was turned on."). Nothing else stored changes: rest days, freezes, XP, stickers, the wardrobe ledger, the brief's
  events and the tester's events go on underneath.
- One switch: ui/Plain.kt `LocalPlain` (`PlainMode(on, stepSound)`, a non-static local: it flips live), provided once by MainActivity
  from `PlainLook.on(current.audience, prefs.plainLook)`; `Voice.plain` asks the same rule. Every entry point reads it itself, so the
  eighty-odd call sites that draw the pup needed no change (PlainWiringTest lists them and fails on a new pup composable that does not):
  `Pup`, `PupSays`, `SpeechBubble`, `ReplayPup`, `PupClip`, `PupBow`, `StagePup`, `PupAvatar`, `CheerPop`, `StepPopLine`,
  `rememberCheerPops`, `StepPop`, `rememberStepPops`, `Confetti`, `Modifier.paper` (the paw prints), the streak and strip views
  (TodayScreen, ProfileScreen's TodayPanel and WeekDots, `PawWeekRow`, `Paw`, the family wall's `Member`, FamilyTodayCard's row,
  `WeekStrip`, BriefPage), the finishes (`Celebration`, `CheerBar`, `CalmRewards`, `RunRecap`, `Goodbye`), the rewards (`RewardsChip`,
  `RewardsSheet`, `KidRewardStage`, `DropReveal`, `TomorrowSlot`, `WrappedGift`, `AchievementBadge`), `WelcomeBackCard`, the gate's
  `HoldThePup` and `KidCardStepHost`.
- The rule table (engine/family/PlainLook.kt `rule(part, audience, stored)`, PlainLookTest.theRuleTable; S shown, P a plain stand-in, H
  hidden, R off until asked for; columns: little kid either way / grown-up or big kid, switch off / switch on):
  pup S/S/H (nothing, or the app's mark `PlainMark` where a screen needs something to look at: a finish, the recap, Goodbye, the level
  ring on You, the interstitial, the gate's hold ring), tap to replay S/S/H, the pup's bubble S/S/P (the words alone on a quiet surface),
  cheer pops S/S/H (Encouragement reads Off, the choice kept: `PlainLook.cheerFrequency`), Settings' Encouragement S/S/P ("Off in Plain
  look", its row and "Say it aloud" gone), step pop S/S/P (the check on its disc, still, 600 ms, then faded; no burst, confetti, rainbow
  or paw), the step chime S/S/R ("Step sound"), confetti, sunburst, fanfare and flourish S/S/H (star chimes too), the streak counter and
  streak lines S/S/H (Today's greeting, You's flame, count, freezes and rest-day line, the heatmap's frozen days, "Done for today"'s days
  in a row, the lane's x12 combo, the ear workout's days in a row, the own week's streak praise), the comeback's ended streak line
  H/S/H, the rest-day moon S/S/H (rest days still keep the streak, silently), days played S/S/P (dots, no paws: You, Goodbye, the family
  wall and card, the brief's strip), sticker, wearable, egg and sparkle reveals S/S/H, "See rewards" H/S/H, the finish's XP line H/S/H,
  the level-up screen and achievement banners H/S/H (consumed unseen, as a little kid's), XP and level on You S/S/S ("Level 10, Steady
  Hands": progress, not decoration), tomorrow's surprise S/H/H, the pup's world card on You S/S/H, Pup's quest stars on Today S/S/H,
  spoken lines S/S/R (`PlainLook.voiceOn`: Spoken guidance has its own value in Plain, Prefs `plainVoice`, off until turned on there;
  the usual one waits), woof and exclamation lines S/S/P (`PlainLook.calm`: a plain bank for the cheer bar's titles, "High five!",
  "Good try!", "Lesson complete!"; otherwise the pup's sentences go and a trailing "!" becomes ".", only the end, so "Oh! Susanna"
  keeps its own; Celebration, CheerBar, RunRecap and every spoken line pass through it; said aloud, a line made only of the pup's
  words is kept, calmed, since it may be an instruction), the comeback card S/S/P ("Welcome back." and
  "Pick up where you left off: <item>."), the switch H/S/S, the offer H/S/H.
- Also plain: Today's greeting is text (no "I'm your coach", the time of day in place of the streak and rest-day lines), avatars are the
  person's colour with a plain figure (the picker, before anyone plays, keeps the pups), the family wall has no sticker or crown, the
  gate's hold is "Hold for three seconds" round the app's mark, the Goodbye says "That's today's playing done, Leo. See you tomorrow."
  (`PlainLook.goodbye`) with "Open the Jam", a big kid's pup card after a finish is not drawn (the button goes on; the grown-ups still
  read the session in the brief), and the own week is written without the goal streak's praise (`PlainLook.withoutStreaks` on the
  findings as BriefEnv loads them, a grown-up's own only; BriefPage also hides a fact or praise that `mentionsStreak`, for AI text).
- The one-time offer (ui/Plain.kt `PlainOffer`, `PlainLook.offerDue`): "Prefer a plainer look? Turn off the pup, cheers and streaks."
  with Try Plain look and No thanks, small and outlined, inline (never a dialog): under a grown-up's or big kid's calm lesson finish
  (the first lesson finished after 2.15) or right under the Today card on opening the app after seven days played or more
  (`OFFER_DAYS`, the practice log). Marked offered as it shows (Prefs `plainOffered`), so once per profile, answered or not; never to a little kid, never with Plain
  on. Try turns it on there and then (the finish and Today redraw plain), logged like the switch.
- Debug (keyless builds): `--ez plain true|false` (the opened profile's switch), `--ez plainoffer true` (the offer may show again),
  `--es family "Leo:1:big"` (a third part makes a big kid).
- Tests: PlainLookTest (the rule table for every part and audience, little kids unaffected, the overrides, the offer, the words, the
  plain bank, the own week), PlainWiringTest (every entry point reads LocalPlain, no pup composable escapes, one provider from the rule,
  cheers, step pop and voice, Settings in every layout, the offer, the quiet ones, Today's greeting); LayoutTest's essentials. 1880
  JVM tests, all green but PopPrivateTest.privateSongsMustNotShipPublic (red by design on a keyless worktree); lint 0 errors, 30 warnings (as 2.14.0).
- Emulator walk (Fold_PL, emulator-5560, fresh install, keyless; `--es midi` scripts; screenshots app/build/screens/pl-*.png, not
  committed): Dana, a grown-up beginner, Plain on: Today (pl-02), You (pl-03, pl-09 after a week), Settings (pl-04), Finger numbers
  step 3 by a MIDI script: the plain words, the check alone, "Passed.", `step pop: streak 1, chime SKIP`, no cheer pop, no combo (pl-06,
  pl-06-lesson-steppop-check), the last step to "Lesson complete." with the mark and no chip or XP (pl-07), Twinkle in Perform to
  its recap with the mark (pl-08), My week without the streak headline or praise and its dot strip (pl-14, pl-15), the comeback after a
  seven-day streak and seven days away (pl-16); Plain off on day twelve: the offer under the Today card (pl-17), Try Plain look and Today redrawn
  plain, `plainLook=true` in the log (pl-18). Leo, a big kid (`--es family "Leo:1:big"`), Plain on: a reading step (pl-11), Today
  (pl-10), Finger numbers step 3 by the same script: the check alone, chime SKIP (pl-28, pl-29), Twinkle in Perform to its recap
  (pl-30), the goodbye with wind down on (pl-12), the comeback (pl-13), You (pl-23), the gate (pl-24, pl-25) and Settings (pl-26); Plain
  off and the offer reset: the offer under the lesson's finish (pl-21), Try Plain look and the finish redrawn (pl-22). Mia, a little
  kid, with `--ez plain true` stored: the pup, the paws and the map as ever (pl-19, pl-20) and no Plain look in her Settings (pl-27). No
  crash. A grown-up never reaches Goodbye (it is every kid's), so its plain words were walked on the big kid.
- Decisions: the pup goes everywhere on the profile's screens, not only the places listed (one gate in the composable); avatars keep the
  person's colour with a plain figure (the picker keeps the pups); the app's mark (the monochrome launcher icon on a quiet disc) stands in
  where a screen is built round the pup; the step pop's check holds for the pop's 600 ms (the 150 ms calm fade was too quick to see);
  Step sound covers the step chime only, the finish fanfare, recap flourish and star chimes are off in Plain; achievement banners go
  with the level-up screen (both unlock underneath and show on You); Pup's quest, the lane's combo, the family wall's sticker and crown,
  the ear workout's days in a row and the paw prints in the page are gone too (the simulation's "hooks"); the run's "Streak" chip on the
  recap stays (a performance number, like Good and Missed); a big kid's pup card is skipped rather than reworded (it is the pup talking);
  the offer is inline, not a dialog, right under the Today card (it counts as offered as it shows, so it sits where it is seen); an
  offer shown is an offer made, answered or not; on a big kid's profile Try Plain look is not behind the parent gate (the Settings
  switch is, as all of a kid's Settings): it is the kid's own look, and the 10 to 12 year olds were who asked; the own week drops the goal streak's praise at the findings (presentation, not data: the event log and
  the stats are untouched, a kid's brief is as it was).
- Open: the kid templates still say "streak" in a kid's brief a Plain grown-up reads (it is the kid's report); the AI writer is not told
  about the Plain look (its text passes the page's `mentionsStreak` filter only); dark mode of the plain screens was not walked; nothing
  on the Fold itself.
- Expected conflicts: `mic-trust` (the mic privacy card and could-not-hear state: PlayerScreen and LessonScreen near the player and the
  cheer bar, Settings > Microphone and the privacy page, MainActivity's providers and debug extras, the end of CLAUDE.md); `show-off`
  (onboarding, the tour and What's new copy: TodayScreen's greeting, WelcomeTour's pups, Welcome's lines, the store listing doc; the
  end of CLAUDE.md). The merger bumps the version and writes What's new (a line for the Plain look).

## 2.15 show off
Branch `show-off` (2026-10-27, from 2.14.0 7f73a6f4; version and What's new lists left to the merger; emulator Fold_SO on 5564, a copy of Fold_QA_GU, deleted after).
From docs/MIROFISH-REPORT-2026-10-26.md (untracked): personas asked for things the app already does (timing per note or bar, a time cap that closes the app,
a parent report, a forgiving streak), and the shareable parts were songs by chords with the band, trouble-spot loops, the one-Start plan. So: show them.
- The grown-up tour (engine/nav/Welcome.kt `TOUR`, ui/WelcomeTour.kt `TourDialog`, ui/tour/TourArt.kt `TourPicture`): five cards, one sentence each, each with
  a small picture built from the app's own colours, icons and the strip's `verdictColour`: "One Start for your day" (the plan card and Start), "Play songs by
  chords with a band" (chord blocks, Drums and Bass), "See your timing, bar by bar" (the strip, its legend, the plain line), "Loop the bars you missed" (the strip,
  Hardest bars, Loop bar pills), "A streak that forgives" (a week of paws, one `drawRestPaw`). `Welcome.Card(title, line, art: TourArt)` (the tab is gone: the tour
  stays over whatever tab the grown-up is on, no more tab switching behind it). `MAX_TOUR_CARDS` 5, Skip on every card but the last; the hello ("Hi, Dana.",
  `Greeting.hi(name)`) stays on card 1. No pup in the new cards, only icons, so branch `plain-mode` has nothing to hide; there is no LocalPlain here.
  A tour already done (every phone before 2.15, `tourDone`) is not shown again; What's new is the merger's way to tell them.
- "For grown-ups" (`Welcome.parentsTour(emailed)`, `ParentsTourDialog`): three cards, the four things paired: "Family today, and the brief" (the Family today rows;
  tap a child for their brief; "and have it emailed to you" only where `BriefEmail.hasKey`), "A daily limit that closes the app" (10 to 45 min per child in Family;
  lessons, songs and games close until tomorrow), "A gate, and Lock now" (a maths question, open two minutes, Lock now). When it shows: `Profiles.create` sets
  `parentsTour` = "pending" in the profiles file when a KID is added to a phone with no kid (`Welcome.parentsStateAfterAdd`); `Welcome.next(..., parentsTourDue)`
  gives `Show.PARENTS` after What's new and the tour, on a grown-up's home only (`!isKid`), so the launch picker's add (which opens the app as the kid) waits for
  the next grown-up screen and Settings > Family's add shows it on the return to Today. Done or Skip writes "done"; once per phone. A phone that already had kids
  when it updated gets no tour (nobody adds a "first" kid). Debug: `--ez parentstour true` marks it pending.
- Tips (engine/nav/Tips.kt `Tips`, `TipSession`; ui/TipCard.kt; Prefs `tipsSeen`, `hardRecaps`, `tipShown`, `tipUsed`, `sightTried`): three one-time tips, a light bulb, one
  sentence, an X, never the pup. "Tap a bar to see which notes were early or late." on the recap of the first Perform run whose strip has bars (it stands in for the
  panel's own hint while open: `TimingPanel(hint = ...)`); "Loop the bars you missed." on the third song recap that has hard bars (`hardRecaps`, counted in the player's
  finish, `RunEnd.withTip()`, Perform and Wait, library and pop runs; tapping Loop bar marks it used first); "Try a sight-reading drill at your level." with an Open
  button on the Practice tab (a slot into PracticeScreen's `tip`, from MainActivity) for a placement of Some or A lot whose layout opens the staff levels (`SightLevels.staffOpen`)
  and no sight level played (`Prefs.sightTried`); Open goes to the staff drill at Today's challenge level (4 at Some, 6 at A lot; `NavGraph` PRACTICE now opens SightRead).
  Rules: never for `Profile.isKid` (so big kids get none, though they read the grown-up recap), one per session (a session is a process: `TipSession.shown`), marked seen the
  moment it is put on a screen (kept through a turn of the phone: the recap's choice is made once in the finish, the Practice one in a `rememberSaveable`), never
  again after, timing first when two are due. Debug: `--ez tips true` forgets them for the profile and lifts the session limit. The recap's tip is one per run,
  chosen where `spots` is computed, so nothing is decided in a composable.
- docs/STORE-LISTING.md (committed, not in the app): name, short description (80), full description (3,300 characters, plain, no superlatives), bullets for kids,
  grown-ups and parents, 8 screenshot captions, a privacy summary marked "to match the privacy page" (branch `mic-trust` rewrites that page), and a "Remove before public
  release" list (Help Roy test, recordings kept, the six privateOnly charts, the Alicia slot, Moonlight's licence, debug routes).
- Tests (1883 JVM, all green but PopPrivateTest.privateSongsMustNotShipPublic on this keyless worktree; lint 0 errors, 30 warnings as 2.14): WelcomeTest (five cards, the
  parents' three, order, copy rules), TipsTest (nine), ShowOffWiringTest (four), ProfilesStoreTest (+2), WelcomePrefsTest (+2); LayoutTest no longer expects the tour's third card to name
  Simple, Advanced and Full (What's new 2.8.0 still does).
- Emulator walk (Fold_SO, fresh data, keyless build; screens in app/build/screens/so-*.png, not committed): first-run onboarding then the five tour cards (so-08-*, so-17-*);
  a kid added (debug `--es family`), the picker, the light gate, then "For grown-ups" on Dana's Today (so-10-*); the Practice tip and Open into level 6 (so-11, so-12), gone on return
  (so-13); a Twinkle Perform run by a MIDI script with the timing tip on the recap (so-15), a second run with none, a third with the loop tip over Loop bar 5 and 7 (so-16-recap3).
- Expected conflicts: `plain-mode` (ui/WelcomeTour.kt only if it also edits the tour; MainActivity's Welcome.next call and Practice slot are near its pup switches), `mic-trust`
  (none in code; docs/STORE-LISTING.md section 6 must be reconciled with the privacy page), the merger's 2.15.0 line in `Welcome.WHATS_NEW` (untouched here) and the `RunEnd` data class
  (a new trailing `tip`). Open: the recap's tip pushes the Loop pills lower on a short screen (they sit in the scrolling part); the tour pictures are fixed samples, not live screens.

### 2.15.0 status (integrated 2026-10-27, branch `release-2.15`, versionCode 31; emulator-5558 Fold_QA_GU only, not on Roy's phone yet)
The four 2.15 branches merged in the order error-tracking (a fast-forward), mic-trust, plain-mode, show-off (the merge commits
name every conflict and choice). Test baseline: 1968 JVM tests, all green, PopPrivateTest included (a keyed worktree; TesterTest's
two keyless checks skip by assumption); lint 0 errors, 40 warnings (as mic-trust measured; 2.14.0's 30 plus ten older ones). The
keyless door: `:app:compileDebugKotlin "-Psharpears.posthog=false"` and `:app:testDebugUnitTest "-Psharpears.posthog=false"` pass
(1968; TesterTest's two keyless-only checks skip there too, since the property leaves POSTHOG_KEY in BuildConfig). Voice: 3972 catalog lines, 3972 files, `render_voice.py --check` records and deletes nothing. What's new 2.15.0: three
lines (Plain look in Settings; the microphone card, privacy page, could-not-hear hint and room check; the tour and tips). WelcomeTest
checks them.
- Merge decisions: `Tester.look(layout.wire, plainLook = plainMode.on)` keyed on the layout and the Plain value (LocalPlain's);
  the Plain offer asks `AppFlags.plainLookOffer` last, inside `PlainLook.offerDue(..., flag)`, before `plainOffered` is written
  (flag off: no card, nothing marked; the exposure event only for those the card would reach); cheers: Plain on is Off, else
  `prefs.cheerFrequency` (the choice, else the `cheer_frequency_default` flag, else Often), Plain never writes it. `mic_not_heard`
  is `AppEvents.micNotHeard` (catalog, cause only), one per hint through TesterTally; `TesterRules.MIC_NOT_HEARD` stays. What Help
  Roy test sends is said once, `TesterRules.SENDS` ("screen recordings, app events and error reports"): the Settings line, the
  default-on notice, the mic card, the privacy page's What leaves this phone and the onboarding's first card. The could-not-hear
  hint's words, the mic card and the privacy page never read LocalPlain (PlainWiringTest). In the Plain look the tour skips card 5,
  "A streak that forgives" (`Welcome.tour(plain)`, four cards; its picture is paws); the tips stay. `tour_card_seen`'s `which` is
  the card's picture (plan, band, timing, loop, streak; For grown-ups: family, limit, gate). docs/STORE-LISTING.md section 6 is
  `MicTrust.privacy`'s real strings for the public build's facts.
- Emulator smoke (5558, fresh install, keyed debug APK; Help Roy test turned off in Settings, Testing, behind the gate, six
  minutes after the first launch, 12:02 to 12:09 emulator time, every event `is_emulator` true; screenshots app/build/screens/
  r215-*.png, not committed): onboarding as Dana (name, Never, Microphone, the mic card with the merged tester sentence, Not now,
  "You're all set"), the layout question (Advanced), the five-card tour ("Hi, Dana."), Today, Finger numbers step 3 by a MIDI
  script (check, confetti, cheer pop, x9, "Spot on!"), Settings' Encouragement (Often), Plain look on: Settings ("Off in Plain look",
  Step sound), Today (the mark, no pup, quest or paws), the same step plain ("Passed.", the check alone, chime SKIP); Twinkle in
  Wait with injected silence and Plain on: the could-not-hear hint in words at 8 s, "Use the on-screen keys" took the mic off; the
  privacy page (the merged Help Roy test line, the Testing paragraph with error reports); You in Plain (`--ez plain true`: plain
  avatars, day dots, the mark in the level ring, no flame, count or freezes; Level 1 and XP stay) and off again with the streak
  and freezes back; Mia added from Settings, Family (the gate, the form, the brief's day, then the mic card naming her, Not now),
  For grown-ups on Dana's return (three cards); Mia's High and low step 4 by touch: the picture finish, three stars, the bandana.
  No crash (one process all walk). Fixed: the onboarding's testing line (it said only "what happens on screen").
- Open: once a little kid's card was answered Not now (at the kid's making), her Jam shows "Mic off" with no button, so the card
  behind the gate from a kid's own screen was not walked again (MicTrustWiringTest holds it); `mic_permission` counts Android's
  answers only, the card's Not now sends nothing; the new tour opens over whichever tab "Look around first" lands on (Learn);
  nothing on the Fold itself.

## 2.16 coach voice
Branch `coach-voice` (2026-10-28, from 2.15.0 fc784d0a, fast-forwarded to main; versionCode 32, 2.16.0). Roy recorded an adult-only
"coach voice" with ElevenLabs: a low, flirty coach who praises the player ("Good girl", "You're stroking those keys so well"),
suggestive, never explicit, for consenting adults. Same release, Roy's scope change: several voices, the player as a woman or a
man, and a hook for the course narrated in the coach's voice.
- The build-time wall (the PostHog pattern): `src/afterdark` (java: `extras/Extras.kt` the door, `afterdark/CoachRules.kt` the
  Android-free rules, `CoachHost.kt` the player, `CoachUi.kt` the setting and the overlay; assets: `coach/<voice>/`; test: the
  coach's JUnit tests) and `src/noafterdark` (the same door doing nothing, and its own test). app/build.gradle.kts takes
  src/afterdark only with `AFTERDARK=true` in secrets.properties (added to Roy's; `secrets.properties.example` names it, empty);
  `-Psharpears.afterdark=false` forces it off, `-Psharpears.afterdark=true` on (a worktree without secrets). Default: off.
  `checkNoAfterdark<Debug|Profile|Release>` runs after every package task of a build without it (and on its own with
  `-Psharpears.afterdark=false`): it opens the APK and fails on any asset under `assets/coach/`, any entry named afterdark, the
  afterdark package in a dex, `coach_voice`/`coach_for`, or any caption of any voice's lines.json in the dex, resources or
  manifest. Proved both ways: the keyless build passes (155 captions checked); the afterdark APK checked as if keyless fails on
  its dex and assets. src/main knows only the door and `extras/Moment.kt` (the moments' names, no words). AfterdarkWallTest
  (both builds) holds the sources to it: no afterdark package and no caption in src/main, the two doors with the same calls, the
  empty door with no word of it, the gradle switch, What's new.
- Assets: `scripts/coach_bank.py` converts Roy's `tts-bakeoff/elevenlabs/coach_bank_v2/<voice>/index.json` ([{file, moment, for,
  text}], for = any, w, m; files starting with _ ignored) into `src/afterdark/assets/coach/<voice>/<stem>.ogg` (Opus mono 48 kHz
  24 kb/s like the app's voice lines' Opus; two-pass loudnorm to -23 LUFS, metadata dropped), `lines.json` ([{id, moment, for,
  caption, ms}], caption = text with every [...] tag removed) and `voice.json` ({id, name, order}). Voices now: male_us "Liam
  (American)", male_irish "Rory (Irish)", female_us "Claire (American)" (157 lines each: 121 for anyone, 18 for a woman, 18 for
  a man); female_au "Sienna (Australian)" is named in the script and appears in Settings once its folder is converted (the list
  is the folders the build has, no code change). 5.4 MB of audio (24 kb/s rather than 32: three voices, a fourth coming). The
  first, flat coach_bank layout is not used.
- The profile wall: `CoachGate.offered(profile)` = ADULT and not `isKid` and not `bigKid` (the profile's own flags, never the
  skin's `isKid()`); `CoachGate.on(profile, voice, Encouragement, plain)`. The door asks it at every moment of the profile read
  live (MainActivity hands `{ profiles.current }`), so a grown-up made a kid in Family is walled at once and their stored choice
  is kept, unused. Every caller in main also asks first (CheerPops' `profileKid` = Profile.isKid, LessonScreen's `anyKid`,
  RunRecap's `who.isKid`, MainActivity's `current/profile.isKid`); CoachWiringTest counts the 10 call sites. Kids and big kids
  never see the setting nor its words (the overlay checks `offered` too).
- The setting (Settings > Playing, under Encouragement, every layout): "Coach voice": Off, Liam (American), Rory (Irish), Claire
  (American) as radio rows; with a voice, "How should your coach talk to you?" As a woman / As a man. Off by default. From Off to
  a voice: the parent gate every time (`LocalParentGate.guard`), then once per profile the notice "For adults only" (flirty and
  suggestive, never explicit, keep it off on a child's profile, headphones around others; Turn it on / Not now), then once the
  woman-or-man question. Changing voice while on, the woman or man answer, and Off need no gate. Plain look: "Off in Plain look."
  Encouragement Off: the coach is quiet (it says so). Stored in the profile's progress file (`Prefs.extraString/extraFlag`, keys
  coachVoice, coachFor, coachNotice: backed up and deleted with the profile); never `Briefs.setting` (the AI brief, the email).
- Moments (main's `Moment`; the door's `line` for a bubble the screen has, `say` for the overlay): RUN (20/40 to run20/40; 5/10
  roll between run5/run10 and the plain `run` bank as the cheer pops roll, other counts `run`), RECOVERY, HALFWAY, HARD_PASSED,
  STEADY, FOCUS (5/10/15/20/30 min; 25 and past 30 keep the cheer's words), NUDGE: CheerPops.show, the caption in the cheer pop's
  own bubble for the line's length, no pup voice and no sparkle under it. STEP_PASSED: the step pop's bubble (CheerPops.stepPassed),
  the line starting after the chime. START: a grown-up's first playing step of a lesson visit, before its instruction (which waits,
  Extras.afterLine). FINISH / STARS3 / STARS2: the lesson's finish with its stars (a neutral finish after a skip is FINISH) and a
  song recap's 3 or 2 stars (1 star: nothing). MISTAKE: a wrong key or Perform miss (CheerPops.wrong) and a try that did not pass
  (the first failure), once a step. HARD: the player's first hint glow on a held note, and a step's second failed try, once a
  step. COMEBACK: the grown-up comeback card. STREAK / GOODNIGHT: Practice today's "Done for today" (two days or more in a row:
  streak, else goodnight). Not hooked: wind down and bedtime (kids only); a step marked hard (no such flag; the hint and the
  second failure stand in); START for songs on their own (the brief says lesson start; a line there would make the mic deaf
  through the lead-in). The overlay (CoachOverlay, the gold CheerBubble at the top, no touches) shows lines with no bubble of
  their own; MainActivity draws it under the gate, the song recap's dialog over itself.
- Rates (CoachBrain): none with Encouragement Off; play moments keep CheerCoach.gapMs (15 s, Less 30 s) since the last line and
  perMinute (4, Less 2); events (start, step passed, finish, stars, comeback, streak, goodnight) have no wait but count; mistake
  and hard once a step (stepBegan). Never one of the last six lines while the bank has another. The woman or man picks the
  variant: a woman never gets a "for m" line, a man never a "for w" one, unset only "any".
- Sound (CoachHost): one MediaPlayer, one line at a time; a line waits for the voice to be quiet (8 s for overlay lines, 1.2 s past
  its delay for a bubble line, else dropped) and never plays under the step pop's chime (`Extras.chime` from StepPops.fire stops a
  playing line; one waiting waits it out). While a line waits or plays, `Voice.extraTalking` is true and a lesson step's
  autoStart waits for it (PlayerScreen). The step's own feedback line and the high five wait for the coach's (`Extras.afterLine`).
  Moving on (Continue, Next, Back, the finish, a lesson or song screen left, the app stopped) stops it (`Extras.hush`). The mic:
  the step pop chime's rule for the line's whole length plus StepPopRules.ROOM_TAIL_MS whenever the phone's speaker plays it
  (headphones: none), laid down in 500 ms slices renewed every 250 ms so a line cut short frees the mic within half a second
  (logcat shows `mic: deaf for 500 ms` lines). App sound, Spoken guidance and Say it aloud do not mute it: its own switch does.
- Course narration hook (Roy, a later drop): NaturalVoice asks `Extras.narration(SpokenCatalog key)` before assets/voice; on a
  build with it, for a grown-up with a voice chosen and the Plain look off (`CoachGate.narrates`; Encouragement does not matter,
  it is guidance), it plays `coach/<voice>/course/<key>_w|_m.ogg` (the player's variant) or `<key>.ogg`, else the normal
  recording. The course folders ship empty (a .gitkeep; aapt leaves dot files out); coach_bank.py converts
  `elevenlabs/course_<voice>/index.json` ([{key, orig, coach, for}], <key>[_w|_m].mp3) when it exists: course_male_us had 70
  mp3s and no index.json on 2026-10-28, so nothing shipped yet. The screen keeps the original words.
- Analytics: super properties `coach_voice` (true/false), `coach_voice_id` (folder or `off`), `coach_for` (`w`, `m`, `unset`)
  through the new neutral `Tester.extra(key, value)`, from the door only (a build without it registers none). No line, caption or
  id. Session replay masking unchanged (it masks all text). analytics/EVENTS.md lists the three.
- What's new 2.16.0: one line, the door's own (`Extras.WHATS_NEW`, merged by `Welcome.merged`); Welcome.WHATS_NEW has no 2.16.0,
  so a build without it shows no sheet for 2.16.0.
- Tests: CoachRulesTest (the voices from folders, every moment for a woman and a man in every voice, clean captions, the wall for
  little and big kids whatever is stored, a grown-up made a kid, the voice saved or first or off, each moment's bank, waits and
  caps, Off, mistake and hard once a step, no repeats, the variants, seed, the mic rule, narration), CoachWiringTest (callers ask
  the profile, the door asks the wall, the setting's gate, notice and question, the three properties, What's new),
  AfterdarkWallTest (both builds), ExtrasDoorTest (noafterdark), StepPopWiringTest updated. Keyed main: 1995 JVM tests with the
  coach, all green (TesterTest's two keyless checks skip); `-Psharpears.afterdark=false`: 1975, all green; 2.15 baseline 1968.
  Lint 0 errors (StaticFieldLeak on CoachHost suppressed: the application context; mic and voice replaced at each profile
  open). APK (keyed debug): 140.1 MB without, 145.7 MB with (+5.6 MB, the audio).
- Emulator (5558 Fold_QA_GU, the worktree's APK built with `-Psharpears.afterdark=true`; screenshots app/build/screens/cv-*.png,
  not committed): Dana's Settings showed Coach voice with the three voices (cv-01); Rory: the gate (hold, a sum), the notice, the
  question, As a woman, on (cv-02 to cv-05; `coach: talks to owner as w`, `coach: voice male_irish`). Finger numbers step 3 by a
  MIDI script: `coach: start male_irish/start_02` before the instruction, auto-start after it; five in a row in the cheer bubble
  "Five in a row... good girl." (cv-06, run5_03_w); the step pop's bubble "Good girl." 470 ms after the pop, the step's "Clean."
  spoken after the line (cv-07); a scripted slip gave one `coach: mistake`; the last step's finish played stars3 in the overlay
  (cv-08). Walled: Mia (little kid) and Leo (a big kid, `--es family "Leo:1:big"`) with coachVoice=male_us, coachFor=w and
  coachNotice=true planted in their progress files played the same step: cheers and step pops as ever, no `coach:` line; their
  Settings show no Coach voice (the planted values removed after). Not proven: loudness against the piano and the pup on the
  Fold, the deaf window with a real mic and room, the narration (no files yet), female_au.
- For Roy: lines run 1.4 to 6 s; with the mic on the speaker, notes played during one are not heard (the rule asked for); MIDI or
  headphones avoid it. The step pop bubble keeps the cheer's hold (2.4 s at most) while some step passed lines run longer.
  "Eight in a row" (steady_03) can play on the 16th note in time.
- Status: merged to main and pushed; released as v2.16.0 (https://github.com/bigpapituna/sharp-ears/releases/tag/v2.16.0, the keyed debug APK with AFTERDARK=true). Not on the Fold: it was not on adb or mDNS on 2026-10-28 (needs reconnecting: wireless debugging on, then adb connect or pair). Emulator 5558 only.

## 2.16.1 settings tabs
Branch `settings-tabs` (2026-10-28, from 2.16.0 c46f4ba5; versionCode 33, 2.16.1). Roy: "the settings page is getting a bit too
cluttered. Could you please organize it and have it maybe even have a few tabs per category?" No follow-up questions, so the
decisions below are mine. Emulator Fold_ST (a config-only copy of Fold_QA_GU) on 5560, deleted after.
- Before (2.16.0, one scrolling page, six headers): Family (people: rename, piano level, reads, age band, kind, delete, read the
  brief, daily time and wind down; Add someone; then Progress: export, import, reset), Playing (Layout, Plain look and Step sound,
  Keys: key labels, Falling notes: colour notes, note names, finger numbers, feedback light, beat lines, ghost hand; Show wrong
  keys; Sound: app sound, vibration; Voice: spoken guidance, natural voice, the voice list; Encouragement: Often/Less/Off, Say it
  aloud, Coach voice on the afterdark build; Reminder: switch, time, notifications-off line), Briefs and email (the family's
  address, each child's daily or weekly, Sending, BriefAiSettings), Microphone (Microphone setup, Keep the last four recordings on a
  recording build, MIDI keyboard timing), About (version, credits, Privacy, Licences), Testing (Help Roy test, the diary, Something
  felt off; keyed builds).
- Now five tabs (engine/nav/SettingsTabs.kt, pure; `Tab` and `Item`, each block in exactly one tab, in the order drawn):
  Playing: Encouragement (+ Say it aloud), Coach voice (afterdark, grown-ups), Wrong keys (Show wrong keys), Reminder, MIDI keyboard.
  Look: Layout, Plain look (+ Step sound), Keys, Falling notes.
  Sound: Sound (app sound, vibration), Voice, Microphone (setup, then Keep the last four recordings).
  Family: People (FamilySettings, was the "Family" header), Briefs and email, Progress (Reset last).
  About: About (version, credits, Privacy, Licences), Testing.
  Rare or dangerous last in their tab: MIDI keyboard, kept recordings, Progress with Reset, Testing. No "More" expander: no tab
  is long enough to need one (Family is the longest, through BriefsAndEmail).
- Who sees what is `SettingsTabs.shows(item, audience, owner, layout, has)`, the rules Settings asked before, moved, not changed:
  the layout's `Simple.settingsShows` (widened by "Show all settings"), Layout for grown-ups (`!isKid`), Plain look
  `PlainLook.offered`, Coach voice `Extras.BUILT` and a grown-up (CoachSettings still asks `CoachGate.offered` itself), Reminder the
  owner's, Show wrong keys with a mic, Family/Briefs/Testing with the family block, Testing on a build with Help Roy test or the
  diary. A tab with nothing for this person is not drawn (a big kid in Simple without Testing: Playing, Look, Sound, Family; a little
  kid: all five, Look with keys and falling notes only). Every preference key, default, gate (parent gate, coach gate and notice)
  and `Briefs.setting` key is untouched; no analytics added or changed (logcat `settings: tab <wire>` only).
- The screen: header and a Material 3 PrimaryTabRow fixed at the top (transparent, one word each, titleSmall), the tab's content
  scrolls under it, max 720 dp wide. The row measures the longest label at the phone's font size and falls back to
  PrimaryScrollableTabRow when the equal share is too narrow (the cover screen at font scale 1.5 scrolls; at 1.0 all five fit on
  the cover screen and the inner one). One heading size inside a tab (`Sub`, titleMedium semibold; the 2.7 `Section` is gone).
  Progress's and About's button rows are FlowRows (they wrap on the cover screen with large text). "Show all settings" ends every tab.
- The tab: per session, `settingsTab` in MainActivity (rememberSaveable; `openSettings` resets scroll and Show all, never the
  tab), handed in as `tabState`; a tab the person does not have falls back to the first. Changing tab scrolls to the top.
  Debug: `--es screen settings --es tab playing|look|sound|family|about` (`settingsTabStart`, SettingsTabs.parse).
- Copy that names a place, moved to the tabs: TesterSettings' default-on notice and the privacy page "Settings, About, Testing";
  the privacy page and the onboarding's data lines "Settings, Family, Briefs and email"; the email footer `EmailWords.SETTINGS_PLACE`
  "Settings > Family > Briefs and email" (snapshots email-day/-week.html re-pinned); PerformTiming's MIDI hint "in Settings,
  Playing"; Recordings.KEEP_LINE and MicTrust.KEEP_LINE "Turn this off in Settings, Sound."; docs/STORE-LISTING.md's Help Roy test
  line. Kept: "Settings, Family" / "Settings, under Family" (still the tab), "Settings, About, Privacy", the historic What's new
  lines (2.8.0's "under Briefs and email" and 2.16.0's "under Encouragement" are still true section names), generic "in Settings".
  The Briefs and email line in Settings now says "under People". Tour, tips and hints name no settings path.
- What's new 2.16.1: "Settings are now grouped into tabs: Playing, Look, Sound, Family and About."; the afterdark build adds its
  own (Extras.WHATS_NEW): the coach in Settings, Playing, under Encouragement, with the four voices (the Fold never had 2.16.0).
- Coach voices: `scripts/coach_bank.py` re-run from coach_bank_v2 through a junction in the scratchpad so the script's course
  lookup (`<bank>/../course_<voice>`) could not read tts-bakeoff/elevenlabs/course_male_us while its recording job wrote there.
  The script skips any .ogg that exists, so every old .ogg was deleted first: male_irish (Rory) is now the re-recorded voice
  (ElevenLabs sHeKxZJ3uDX5Lysh0yVa; 144 of 157 durations changed, 581.5 s to 540.5 s in all; the 2.16.0 files were the old voice),
  female_au "Sienna (Australian)" added (157 lines, 1.74 MB), male_us and female_us identical audio (their re-encodes differ only
  in Opus serials, so the committed files were kept). 6.96 MB of audio, four voices; the picker lists Liam, Rory, Claire, Sienna.
  CoachRulesTest now expects the four in order. Next time: delete `app/src/afterdark/assets/coach/<voice>/*.ogg` before re-running
  for a re-recorded voice.
- Tests: SettingsTabsTest (11: five one-word tabs, every block in exactly one tab and drawn once in its tab's branch, rare last,
  grown-ups see all, the layouts cut as before, little and big kids see only theirs and no empty tab, the coach only on a build
  with it and only for grown-ups, owner's reminder, pick/parse, the session's tab); WelcomeTest 2.16.1; CoachWiringTest's What's
  new and its place in Playing; SettingsWiringTest, CheerPopWiringTest, LayoutWiringTest, PlainWiringTest, DepthWiringTest,
  TesterWiringTest, RecordingsTest, MicTrustTest, PerformTimingTest, EmailBriefTest re-pinned to the tabs and the new paths.
- Checks: keyed main with the coach 2007 JVM tests, all green (2 skipped: TesterTest's keyless checks); `-Psharpears.afterdark=false`
  1987, all green, and `checkNoAfterdarkDebug` passed (155 captions checked); lint 0 errors, 30 warnings.
- Emulator (Fold_ST on 5560, a keyless build with `-Psharpears.afterdark=true`; screenshots app/build/screens/settings-*.png in the
  settings-tabs worktree, not committed): every tab on the inner screen (settings-inner-*) and the cover screen (settings-cover-*),
  the cover screen at font scale 1.5 (the row scrolls, settings-cover-largetext-family), Leo as a big kid (all five tabs; Look holds
  only Plain look and Show all settings), Mia as a little kid (Playing, Look), the Plain look (Encouragement and Coach voice "Off in
  Plain look"). The picker listed Liam, Rory, Claire and Sienna. A tab tap logged `settings: tab look`. No crash.
- Status: merged to main and pushed; released as v2.16.1 (https://github.com/bigpapituna/sharp-ears/releases/tag/v2.16.1, the
  keyed debug APK with AFTERDARK=true); installed on Roy's Fold over wireless adb (`adb-RFCY7029SWM-mlVgoX._adb-tls-connect._tcp`),
  versionName 2.16.1, versionCode 33. Not walked on the Fold itself.

## 2.16.2 Liam narrates the course
Branch `course-voice` (2026-10-28, from 2.16.1 d9ba9a19, fast-forwarded to main; versionCode 34, 2.16.2). Roy's recordings:
`tts-bakeoff/elevenlabs/course_male_us/` (2,631 MP3s, index.json [{key, orig, coach, for, file}]: 2,421 lines for anyone and
105 lines with a woman's and a man's take; `coach` is the flirtier spoken text with ElevenLabs tags; read only). No follow-up
questions, so the decisions below are mine.
- Assets: `scripts/coach_bank.py` (extended) wrote them to `app/src/afterdark/assets/coach/male_us/course/<key>[_w|_m].ogg`, the
  path the 2.16.0 hook reads (Opus mono 48 kHz 24 kb/s, two-pass loudnorm to -23 LUFS like the bank; spot checks -23.4 to -23.9
  LUFS, the bank's start_01 -23.8). The script now reads `app/build/voice-lines.txt` (run SpokenCatalogTest first): keys no longer
  in the catalog are skipped and named (orphans never ship), grown-up lines (speed 1.0) with no recording are listed, course .ogg
  files no longer wanted are deleted, and the course converts on all cores (2,631 files in about 4 minutes). Without the catalog it
  converts everything and says so. The other three voices' course folders stay empty (a .gitkeep): Rory, Claire and Sienna
  narrate nothing, the normal voice does.
- Coverage (catalog regenerated in the worktree, 3,972 lines, 2,526 at speed 1.0): 2,526 of 2,526 grown-up lines have Liam's
  recording, 0 missing, 0 orphans. The 2.16.0/2.16.1 copy changes (privacy page, MIDI hint, KEEP_LINE, email footer) are not
  spoken lines, so the catalog Roy recorded from (2026-10-27) and today's have the same keys. 56.75 MB of course audio; the
  coach folder 63.7 MB in all. 24 kb/s kept (under the 80 MB ceiling).
- Captions: unchanged. NaturalVoice swaps only the audio file; every bubble and caption shows the text the screen asked to say,
  and the coach's flirtier words (index.json's `coach`) are not in the repo or the APK. NaturalVoice's log line now names the
  asset: `voice: (narrated coach/male_us/course/<file>.ogg) <text>`.
- Narration needs the Natural voice setting on (the default): with it off, the platform voice reads the lines and Liam does not
  (the 2.16.0 hook sits in NaturalVoice; left as is). A grown-up with "for" unset hears Liam on the 2,421 lines for anyone and the
  normal voice on the 105 with a woman's and a man's take.
- Known: Liam's "Clean." plus "Lesson complete. Good girl..." fill the finish, so the coach's stars3/stars2 overlay line that used
  to follow the short normal-voice lines usually waits out its 8 s and is dropped (`coach: stars3_xx dropped, no quiet moment`).
  Left so: the narration already carries the praise; three Liam lines in a row would pile up. 2.18: the stars line now waits the narration out and plays after it (bug 1).
- What's new 2.16.2: only the afterdark build's (`Extras.WHATS_NEW`): "Liam now talks you through every lesson."; Welcome.WHATS_NEW
  has no 2.16.2, so a build without the coach shows no sheet.
- Tests: CoachRulesTest `theCourseFilesAreTheCatalogsGrownUpLines` (every course file's key is a grown-up line of the catalog,
  variants come as a _w/_m pair and never beside a plain one, Liam covers at least 90%: re-run coach_bank.py after copy changes,
  it removes orphans); CoachWiringTest (2.16.2 What's new); AfterdarkWallTest (no 2.16.2 line of the app's own). Keyed main with
  the coach: 2008 JVM tests, all green (2 skipped, TesterTest's keyless checks); `-Psharpears.afterdark=false`: 1987, all green,
  `checkNoAfterdarkDebug` passed (155 captions checked). Lint 0 errors, 31 warnings (+1: NewerVersionAvailable, network-dependent).
  A keyless worktree fails PopPrivateTest by design.
- APK (keyed debug, clean builds): 147.4 MB (2.16.1) to 204.6 MB with the coach (+57.2 MB); 140.2 MB without it.
- Emulator (a `-read-only` copy of Fold_QA_GU on 5560, discarded after; the worktree's APK with `-Psharpears.afterdark=true`;
  logs and screenshots app-side only, not committed): Dana with Liam, as a woman: Finger numbers step 1 "Both hands number their
  fingers..." narrated; step 4 by a MIDI script (`--ei step 3`, notes 1.1 s apart): `voice: (narrated coach/male_us/course/
  fdf69183879055c6.ogg) Once more, from memory...`, `.../5471cf4b5dc0c672.ogg) Clean.`, `.../3475061240571901_w.ogg) Lesson
  complete.`; as a man the same run picked `3475061240571901_m.ogg`. The screen kept the original line in the pup's bubble while
  Liam spoke (cv-liam-m). Claire, Rory and Sienna: `voice: (recorded)` for all three lines (their coach start lines still played).
  Mia (little kid) with coachVoice=male_us, coachFor=w and coachNotice planted: `voice: (recorded)`, no coach line at all.
- Status: merged to main and pushed; released as v2.16.2 (https://github.com/bigpapituna/sharp-ears/releases/tag/v2.16.2, the
  keyed debug APK with AFTERDARK=true); installed on Roy's Fold over wireless adb, versionName 2.16.2, versionCode 34. Not walked
  on the Fold itself.

## 2.17 onboarding
2.17.0, versionCode 35 (2026-10-28, on main). From `sharp-ears-audits/onboarding-audit-2026-10-28.md` (OneDrive, Claude Code folder;
findings H1 to H4, M1 to M6, L1 to L4). Roy approved the scope and asked for no follow-up questions; the decisions are below.
The rules are one pure file, engine/nav/FirstRun.kt (FirstRunTest, FirstRunWiringTest; the coach's in CoachFirstRunTest).
- First run (OnboardingScreen): three cards (welcome, have you played before, daily goal), no fourth card, no permission asked.
  The welcome card asks the owner "Who is this for? Me / My child" while the phone has no kid (`FirstRun.asksWho`); My child opens
  `Screen.FirstKid`, the add-a-kid form (`NewProfileFlow(kidOnly = true)`, no kid-or-grown-up question) with no parent gate for the
  first kid (`FirstRun.addKidNeedsGate(hasKid)`), then the app opens as the kid (first lesson or the map; the coach's wall reads
  the profile's own isKid/bigKid as before). The owner's own cards wait for their next open as themselves (Skip works). Skip on
  any card is "You're all set" as Never with the lesson 1 button (L4). "You're all set" is calm (standing pup, no trophy,
  confetti or fanfare; L1).
- Help Roy test's notice (M1): a bottom sheet (`TesterDefaultNotice`, OK and Turn off = `Tester.setOn(false)`, the Settings,
  About, Testing switch), shown by the onboarding as the welcome card is left (`TesterRules.noticeAfterWelcome`) and never by
  MainActivity during the first-run cards (`showsNotice(..., onboarding)`).
- How they play (H1): a grown-up's first playing step (PLAY, FROM_MEMORY, PERFORM, RAMP) asks in place of the player "Got a
  piano or keyboard here? Play middle C and I'll listen." (other lessons: "Play along...") with "Use my piano (mic)" / "Use
  screen keys" and "MIDI keyboards connect automatically." Never for kids (their gated mic card as before), never with MIDI
  plugged in, never for someone who already chose (`Prefs.inputAsked` or `micDefaultChosen`: 2.16 phones and the mic button).
  Use my piano shows the short mic card (`MicTrust.shortCard`: three lines, More opens the full card; a recording build still
  says KEEP_LINE), then Android's prompt; Not now is the keys. The answer sets `micDefault`/`useMic`. The placement check asks
  through its card when the input was never chosen and no MIDI is in (`FirstRun.checkAsksMic`).
- The reminder (H2): off until asked. Under the owner's first finished lesson (the calm finish's slot), "Want a nudge tomorrow
  at 6:30 PM?" Yes / Not now (`NudgeOffer`, `FirstRun.asksNudge`, once: `Prefs.nudgeAsked`); only Yes asks POST_NOTIFICATIONS and
  the reminder is on only when allowed.
- Lesson 1 for a Never grown-up (H3): `FirstRun.lessonFor` puts two steps before "Sit, then shape your hand": Listen "Listen.
  This is middle C." and Play "Your turn. Play middle C." (one C4 each), then the posture, the four Cs and the play. The first
  note's cheer bar says "Your first note!" (with the step pop). In lessons the lane says "Wait for the note to reach the line"
  until the run's first right note (`FirstRun.waitCue`), and a key played early lights and says "Not yet. Play it when it
  reaches the line." for two seconds. Reading steps have "Skip to playing" (a grown-up's; to the next step where they play).
- Chooser and tour (M2): a beginner is Simple silently; the layout chooser asks a Never or A little grown-up only after two
  lessons or a second day (`FirstRun.asksLayout`), Some and A lot as before. The tour waits for the same (`tourReady`), and a plan
  without chords gets no band card and no chords row in the plan picture (`FirstRun.tour`, `LocalTourChords`).
- Polish: no chord badge on Learn or Learn chords until chords open (L2), no Continue tile for a lesson already finished (L2),
  the Plain look's offer at a lesson finish on the second day played or later (`PlainLook.SESSION_TWO_DAYS`, M6; never beside
  the nudge).
- Analytics (M5, analytics/EVENTS.md): `first_note` (`input` mic, midi, touch; `seconds_since_first_open`) once per profile, from
  the player's first right note (PlayerScreen knows the source; the placement check's scratch prefs are not used:
  `Events.profilePrefs`; profiles from before 2.17 never send it), `input_chosen` (`answer`), `notification_ask` (`result`
  granted, denied, not_now), `onboarding_step` with its answer (`who`, `level`, `goal`; steps welcome, experience, goal), super
  property `input_mode` (mic, midi, touch; `Tester.input`, at profile open and at the answer). Prefs: `inputAsked`, `nudgeAsked`,
  `firstOpenAt`, `firstNoteSent`.
- Coach (afterdark only; M3, M4): in a profile's first lesson the door is held (`Extras.hold`, both doors; `CoachHost.held`) until
  a step where they played is passed. After a line that made the listening mic deaf, "Listening again" shows for 1.6 s
  (`CoachSound.listeningCue`). A third answer "Just use my name" (`CoachGate.NAME`, stored "name"): only the lines for anyone; the
  course's split lines play in the normal voice (as unset). `coach_for` sends `name`. Settings shows the three as radio rows.
- Liam louder (Roy: the notes "overtake his voice"): `scripts/coach_bank.py` has per-voice targets (`TARGETS`, male_us
  `I=-20:TP=-2`) and checks every encoded file's true peak against `CEILING` -1.5 dBTP (turning a file down 0.5 dB at a time if
  the Opus encode crept over). Before: -23.7 LUFS (60 random files of 2,788), true peak at most -2.2 dBTP. After: -20.8 LUFS mean over all 2,790 files (the same 60: -21.0, +2.8 dB on average; files whose peaks reached the ceiling gained less, 0.8 to 3.9 dB), true peak at most -1.5 dBTP, none over (measured with ffmpeg ebur128 peak=true on the encoded Opus). The other voices are untouched. While a line plays the
  app's piano notes are ducked about 4 dB (`engine/Ducking.kt`, `audio/Duck.kt`: CoachHost sets it as a line starts and clears it
  as it ends or stops; sounding notes follow).
- New spoken lines: the two first-note lines. Natural voice: `render_voice.py` (Kokoro speaker 3), 3,974 lines. Liam:
  ElevenLabs (voice 9nIYcvlEcWsXwO47ktTW, eleven_v4, run_course.py settings), coach takes in STYLE.md round 2, in
  `tts-bakeoff/elevenlabs/course_male_us_2.17/` (coach_bank.py now also reads `course_<voice>_*` beside Roy's folder);
  56 credits used (27,109 remaining before, 27,053 after; cap 3,000). Coverage 2,528 of 2,528 grown-up lines, 0 orphans.
- What's new 2.17.0: two lines of the app's own, one of the coach's.
- Known: Learn's lesson sheet still says "3 steps" for lesson 1 where a Never grown-up gets five (the sheet reads the course's lesson). Fixed in 2.18.
- Tests: FirstRunTest (23), FirstRunWiringTest (4), CoachFirstRunTest (7, afterdark); PlainLookTest, NavTest, MicTrustWiringTest, TesterWiringTest, LevelsAgesWiringTest, PolishWiringTest, ShowOffWiringTest, CoachWiringTest re-pinned. Keyed main with the coach: 2042 JVM tests, all green (2 skipped, TesterTest's keyless checks); `-Psharpears.afterdark=false`: 2014, all green; `checkNoAfterdarkDebug` passed (155 captions checked). SpokenCatalogTest: 3,974 lines, 3,974 files. Lint not re-run.
- Emulator: a `-read-only` Pixel7_API37 on 5580 (airplane mode, never emulator-5554), the keyed APK with the coach; screenshots in sharp-ears-audits/2.17-screens/. Me with the mic (me-01 to me-17): the welcome card with Who is this for and Continue clear, the tester sheet after it, Never, goal, the calm You're all set, Listen C, the question, the short card, Android's prompt, the wait cue, middle C by touch (`first note: touch, 155 s after the first open`), "Your first note!", Skip to playing, the finish with the nudge, Yes, Android's notification prompt (`nudge: granted, reminder on`), Learn and Today with no chooser, no tour, no chord badge and no Continue tile. Me with the screen keys (keys-01 to 04): Skip on card 1 to You're all set, the tester sheet over the lesson (Turn off: `tester: help Roy test off`), Use screen keys, the early-key hint. My child (child-01 to 06): Who is this for, the form without the gate, the weekly time, the mic card naming Mia, then her first lesson (playground-1) at once. The coach's lines were not heard (no voice chosen on the emulator; the hold logged `coach: held until a step is passed` and `coach: free to talk`).
- Status: merged to main and pushed; released as v2.17.0 (https://github.com/bigpapituna/sharp-ears/releases/tag/v2.17.0, the keyed debug APK with AFTERDARK=true). Not on the Fold: it was on wireless adb at the start of the session but had dropped off adb and mDNS by install time (needs wireless debugging re-enabled, then adb connect or pair, then `adb install -r`). Note: the GitHub repo reported visibility PUBLIC on 2026-10-28 (gh api), not private as assumed; not changed here.

## 2.18 Stage sound and voice
2.18.0, versionCode 36 (2026-10-28, on main). From `sharp-ears-audits/architecture-review-2026-10-28.html`, candidates 3 (Stage sound)
and 6 (Voice split), as a behaviour-preserving refactor that fixes four audio bugs players hear. Roy approved the scope and asked for
no follow-up questions; the decisions are below.
- Stage sound (new): `engine/stage/StageRule.kt` (the one speaker-and-mic rule: an echo is quiet while the mic listens on the
  speaker, a cue plays with the mic deaf for it, nothing with App sound off, headphones lift both), `engine/stage/DeafWindow.kt`
  (timed windows for sounds of known length, held windows for lines that end when their playback ends, a limit for a lost end,
  closeAll), `engine/stage/StageSound.kt` (the logic, no Android: the rule with the phone's headphones, lines on the speaker with
  their deaf window, the 2.17 duck of the notes and "Listening again", the piano's streams; the `SoundBank` port), and
  `audio/Stage.kt` (the Android host: two SoundPools, piano CONTENT_TYPE_MUSIC and everything else SONIFICATION, loaded once per
  process; the headphones check). MicInput's deaf state is a DeafWindow (`mic.window`) that only the Stage writes. Sampler, Clicks,
  BandPlayer, MetronomeVoice, DrumSound and WorldSounds are handles on the Stage (six SoundPool setups gone); audio/Duck.kt is gone
  (the Stage ducks while a line asks for it); "Listening again" is `ui/ListeningAgain.kt`, drawn by the coach's overlay.
  Screens ask `Stage.tap(midi, velocity, holdMs, sound, listening)` (a touched key's echo, 20 call sites), `Stage.echo`,
  `Stage.quiet`, `Stage.cue`, `Stage.deafFor`; StepPopRules.chimeMode and CheerRules' mic rule delegate to StageRule.
  StageWiringTest: no SoundPool outside audio/Stage.kt, no headphones read, deafFor or window opened outside the Stage.
  To add a sound: load it in `Stage.load` (a res/raw file, an asset, or PCM through its `synth`, cached by hash) and give it a call.
- Voice split (new): `engine/voice/SpeakingPolicy.kt` (no Android): guidance on/off and the Plain look's words, the mic hold
  (SpeechQueue), one line at a time in order whichever speaker says it, a line that starts on the speaker while the mic listens
  (speakOverMic) deaf for exactly its length through the Stage, `RecordingChoice` (the coach's narration for a grown-up, never for
  the profile's own isKid or bigKid, then the recording, then the Kokoro model, then the phone), the pup-only rule, `ExtraTurn`
  (when a line of the build's extra may start). Speakers behind `engine/voice/Speaker`: `audio/SystemSpeaker.kt` (TextToSpeech,
  the voice list), `audio/ClipPlayer.kt` (one recorded clip at a time, MediaPlayer; the coach's CoachHost uses it too),
  `audio/KokoroSpeaker.kt` (the optional model, was NaturalVoice). `audio/Voice.kt` is the host and keeps its interface for the
  callers; MainActivity sets `voice.kid` (the profile's own isKid or bigKid). To add a speaker: implement Speaker and map its
  Source in Voice.
- Bug 1 (stars line dropped after Liam's narration): CoachHost waited at most 8 s (CoachSound.WAIT_MS) for the voice, and Liam's
  "Clean." plus "Lesson complete... good girl" run longer, so `stars3/stars2 dropped, no quiet moment`. Now an overlay line waits
  the voice out (ExtraTurn: only time blocked by something else counts, 30 s cap), one line at a time as before, and the lesson
  page and the song recap (new DisposableEffect) hush it as they go. Found on the emulator: the finish's lines are held for the
  mic's last ms, and the stars line slipped into that gap and played over the narration; it now also waits for held lines
  (`Voice.talkingOrAboutTo`). VoicePolicyTest red with the 2.17 rule, green after.
- Bug 2 (natural voice to phone voice mid-lesson): the phone's voice stays the fallback. SpokenCatalogTest
  `everyGrownUpAndKidLineHasItsNaturalRecording` (2,528 grown-up and 1,446 kid lines all recorded, 0 missing) and CoachRulesTest
  (Liam narrates every grown-up line, was at least 90%). Gaps that remain, by design or pinned: lines made at run time (notes,
  percents, a kid's name: "You did it, Mia!") are the model's, else the phone's, and the emulator (no Kokoro model) said them in
  the phone's voice; the Plain look rewords 4 grown-up lines ("You stuck with it.", "Step passed.", "Well played.", "Nicely
  done.") and up to 654 kid lines into words nobody recorded (pinned so a new one fails); a grown-up whose coach uses their name
  or "for" unset hears the pup's recording on the 105 lines Liam recorded only as a woman's and a man's take.
- Bug 3 (deaf window): the voice's window over the mic was capped at 8 s (a long narrated line let the mic hear its end) and
  the coach's 500 ms slices left the mic deaf up to half a second past a line cut short; a profile closed mid-line left it to
  the cap. Now every line's window is held from its start until exactly its end (finished, failed or stopped) plus the room's
  tail (voice 300 ms, coach StepPopRules.ROOM_TAIL_MS), with a limit of the clip's length plus 2 s for a lost end; Voice.stop and
  release, the coach's hush and Stage.release close it. Decision: the Playground's and arcade's fixed deaf windows (dings, demos)
  now follow the headphones rule too (with headphones the mic keeps hearing).
- Bug 4: Learn's lesson card shows `FirstRun.lessonFor` (the lesson LessonScreen plays): lesson 1 reads 5 steps for a Never
  grown-up. FirstRunWiringTest red first.
- Logs: `mic: deaf for N ms`, `mic: deaf while a line plays (N ms)`, `mic: hears again in N ms`, `mic: lines hushed`,
  `duck: notes down -4 dB` / `back to full`, `stage: listening again`; the voice's and the coach's lines as before.
- What's new 2.18.0: two lines of the app's own; the coach's door adds one (the stars line after the lesson's last words).
- Tests: StageSoundTest (8), DeafWindowTest (3), VoicePolicyTest (12), StageWiringTest (3), FirstRunWiringTest +1, WelcomeTest
  +1, SpokenCatalogTest +1, CoachRulesTest +1 (and the Liam check tightened), CoachFirstRunTest, StepPopWiringTest,
  CheerPopWiringTest, PlainWiringTest, TesterWiringTest, CoachWiringTest re-pinned. With the coach: 2072 JVM tests, all green (2
  skipped, TesterTest's keyless checks); `-Psharpears.afterdark=false`: 2043, all green; `checkNoAfterdarkDebug` passed (155
  captions checked). Lint 0 errors, 32 warnings (the one error, SuspiciousIndentation in LessonScreen from 2.17, fixed by
  joining its else onto one line).
- Emulator: a `-read-only` Pixel7_API37 on 5580 (airplane mode, never emulator-5554), the keyed APK with the coach; logs and
  screenshots in sharp-ears-audits/2.18-checks/: lesson 1's card with 5 steps (01), Liam as a woman on Finger numbers step 4 by
  injected mic (02 to 05: deaf windows matching each line to the ms, the duck, "stage: listening again", the stars3 line after
  the narrated Clean. and Lesson complete.; 04 is the overlap before the held-lines fix), Mia (little kid) with the coach planted
  in her progress file on playground-1 (06: no coach line, recorded lines, stage pops and dings with their deaf windows), the
  metronome (07: the app has exactly two SoundPools), the band on Riptide (08). No crash.
- Status: committed locally on main, not pushed and not released: the GitHub repo is public and Roy has not decided on its
  visibility. The APK is in sharp-ears-audits/sharp-ears-2.18.0.apk for sideloading. Not on the Fold: no mDNS service and adb
  connect to 10.0.0.171:5555 timed out on 2026-10-28.
- Later: the Ear (candidate 2) would own the DeafWindow and the listening state; screens still hold Sampler and Clicks handles (a
  rename to the Stage across 38 files was left out); the Plain look's 4 grown-up wordings could be recorded with render_voice.py.

## 2.18.2 Claire, Sienna and Rory narrate the course
2026-11-01, versionCode 38. Roy confirmed ElevenLabs' terms allow the trained voices. Each voice's 2,631 course lines (Chatterbox
fine-tunes, shared HiFT vocoder, best of 5 takes by Whisper WER; Rory with the round-4 expressive pick) went into
src/afterdark/assets/coach/{female_us,female_au,male_irish}/course. The audio is committed locally only, not pushed: the repo was
public at release time. Released as the keyed debug APK (AFTERDARK=true, 370 MB) so Roy can test; he wants the repo private afterwards.
Play: over the 200 MB base limit, so the voices must move to asset packs before a Play release.

## QA praise pass: shuffle bags (2026-11-02, branch `qa-praise`, not merged)
Roy: "a lot of the audio seems repetitive in terms of the praise it's giving."
- Measured first (`PraiseRepeatSimTest`, `CoachRepeatSimTest`, writing app/build/praise-sim-*.txt: 30 sessions x 7 lines per moment, a new object per session like a new lesson or a restart): before, 92 of 3,960 cheer pop / title / recap picks and 644 of 20,280 coach picks were the line just heard; 108 moment-pools had a gap of 1. The ear and chord games' cheer bar title used `round + score`, which steps by two per clean round: 3 of its 6 titles ever came up. Each CheerCoach / CoachBrain / lesson started its memory empty.
- Fix: `engine/praise/PraiseBags` (Android-free): one bag per moment, every line before any repeats, a new round keeps the last third of the pool (at least one line) off its opening, history persisted per profile (`Prefs.praiseStore`, "praise.<bag>" keys, no `version` bump, so it can be drawn while composing; `Praise.bags` is bound in MainActivity when a profile opens). Used by CheerCoach (bag per trigger family; a focus pop's minutes line goes first while unheard), CoachBrain (bag per bank and woman/man variant; CoachHost hands it `Praise.bags`), the cheer bar titles (`Praise.title()`, `rememberCheerTitle(key)` in ui/Celebrate.kt; LessonScreen, the quiz, both games, both ear trainers, sight reading) and a kid's recap title and line (RunRecap, one bag per star count). The old "never one of the last six" rule is now "never one of the last third of the pool".
- Frequency needed no change: 30 x 200 correct notes gave 3.0 pops per 100 notes at Often (1.5 grown-up, 2.0 kid at Less), the 15 s / 12 s wait and the minute cap already hold. Thin pools are content gaps, not recorded or written here: the coach's focus5/10/15/20/30 (2 lines each, 1 for a man/woman at focus20 plus 1 for anyone), run5/run10/run20/run40 (3), stars2 (3), hard (4), streak (4), and the kid recap titles/lines (3 per star), CHEER_TITLES (6), the kid's step line (1: "You did it! On to the next one."), the grown-up step feedback ("Clean."), HIGH_FIVE (1).
- Tests: PraiseBagsTest, the sims (they assert no immediate repeat), CheerRulesTest and CoachRulesTest updated. PopPrivateTest fails in a worktree with no secrets.properties (PRIVATE_BUILD false), same on main without it.

## 2.18.3 Learn tabs and the open gate
Branch `qa-tabs` (2026-11-02, from main b0c9bcd3; version not bumped). Emulator Fold_API37 on 5566 only.
- Learn tabs (Roy: "easier tabs where you could press different learning modes, such as theory, ear training, sight read, and
  also the current main learning road"). engine/nav/LearnTabs.kt (pure): Road | Theory | Ear training | Sight reading, Road the
  default. Who sees them is the old side rows' rule, moved: `(!kid || reader) && Simple.learnSideRows(layout)` (Simple's "Show
  more" widens it); otherwise the road alone and no tab row. ui/LearnScreen.kt: a fixed header ("Learn", the road's count, the
  pup), then `LearnTabRow` (one segmented pill, the chosen tab in the accent; a two-word label breaks at its space and shrinks
  with TextAutoSize before a word breaks, so all four stay visible on the cover screen at font scale 1.5), then the tab
  (AnimatedContent). Road is the old path (`Road`, with the Chords section pinned and LayoutMore). Theory draws
  `TheoryHome` (TheoryPath without Back or title), Ear training `EarHub` (the hub without Back or title), Sight reading
  `SightHome` (ui/SightReadScreen.kt: each open level, SightLevels.open, with its best). A lesson, game, workout or level opens
  as before as its own screen (`Screen.Theory(back, lesson)` with TheoryScreen `startLesson`, `Screen.EarTraining(back,
  EarStart)`, `Screen.SightRead(back, n)`), and leaving it returns to the tab (TheoryScreen `toPath` and EarTrainingScreen
  `toHub` call onBack when started from a tab). TheoryCard and SideRow are gone.
- The tab is kept per profile: `Prefs.learnTab` (key "learnTab", wire name). Logcat `learn: open on tab <wire> (<tabs>)`,
  `learn: tab <wire>`, `learn: sight level <n> opened`. Debug: `--es screen learn --es tab road|theory|ear|sight` (saved as the
  profile's tab once, `learnTabStart`). The old `--es screen theory|ear|sight` routes still open the full screens.
- Kids: a little kid has the map home (no Learn); a big kid in Simple has the road with "Show more" as before, in Full all four.
- Parent gate (Roy: "I'd rather that be fairly open for now"): ui/family/ParentGate.kt `ParentGate` shows `OneTapConfirm`
  ("Grown-ups only", the pup, "I'm a grown-up", "Not now"), marked `// ponytail: one-tap gate for Roy's testing; restore
  HoldThePup + SumPad before kids get the app`. HoldThePup, SumPad (`@Suppress("unused")`), ParentGateController, its two
  minutes, Lock now, the lockout and every caller are unchanged. Show Mum's light gate (KidBriefCard) still holds the pup.
- Tests: LearnTabsTest, LearnTabsWiringTest (tabs wired, back to the tab, the one-tap gate with the hold and sum kept);
  LayoutWiringTest and DepthWiringTest re-pinned. 2081 JVM, all green but PopPrivateTest (keyless worktree, as before). Lint 0
  errors, 33 warnings.
- Emulator: screenshots app/build/screens/qa-tabs-*.png (not committed): every tab on the inner and cover screens, the cover at
  font scale 1.5, opening and leaving a theory lesson, an ear game and a sight level, Leo (big kid) in Simple and Full, Mia
  (little kid) on her map, the gate, its pass (Settings with Lock now) and Not now.
- Open: the Ear hub's own workout tiles wrap mid-word ("Progressi/ons") and clip their art on the cover screen at font scale
  1.5 (the hub, unchanged by this branch).

## 2.18.3 audio QA (2026-11-02, branch `qa-audio`; version not bumped, emulator-5564 Pixel7_API37 only)
Roy: "a delay in audio, where some keys are not being played when it's asking me to play the keys".
- Root cause (proven): coach lines (afterdark) in the middle of a try ignored the pup's "skip the learner's turn" rule
  (CheerRules.micRule) and held the mic deaf for their whole length (3 to 6 s) on the speaker. Same `--es inject` script (a wrong
  A4 then six right notes) on fingers-right step 3 as Roy with Liam: before, `coach: mistake` 4320 ms, mic deaf 4620 ms, 5 of the
  6 right notes dropped and the step stalled 18 s (nudge line, another 3.8 s deaf); after, `coach: mistake_06 dropped, no quiet
  moment (the mic listens on the speaker)`, `coach: recovery left to the pup`, 6 of 6 heard, step passed. Fix (CoachHost,
  CoachSound.mayStart/waitMs): no coach line starts while the mic listens through the speaker; a bubble's line leaves the bubble
  to the pup, an overlay line asked during the turn waits 1.2 s for the try to end, then goes. Headphones or MIDI: as before.
  CoachRulesTest `noCoachLineStartsWhileTheMicListensOnTheSpeaker`.
- Timing logs added: `voice: uN sounds N ms after it was asked (source)`, `voice: mic stopped, ... held N ms`, the coach's `sounds
  N ms after it was asked`, `app note <name> at <ms> ms on|quiet`, `piano: <midi> did not sound (no stream)`, `frame: N ms`.
  Measured: voice lines 24-87 ms, coach lines 33-71 ms mid-run, 370-530 ms at a step's open (1252 ms on a cold launch).
  The rest of the "delay" is by design: the coach's start line (2.9-4.1 s) before the instruction, Liam's narration 1.7-2.3x
  the pup's recordings (the PLAY instruction 10.4 s vs 4.6 s), the step's feedback after the coach's step-passed line.
- Not reproduced: demo notes not sounding. Listen steps (fingers-right 9/9, lh-pop 22/22) and Rondo in Listen (97 notes): every
  note started, no `did not sound`, no frame over 100 ms. Piano samples are 2 s long, so notes held longer fade out early.

## 2.19.0 QA fix round
2026-11-02, branch `qa-merge` (main + praise bags + Learn tabs + 2.18.3 audio QA + the audit), versionCode 39, not pushed or
merged. The audit is docs/QA-2026-11-02-courses.md; its harness scripts/qa-audit (now `QA_OUT=<dir>` keeps a re-run's logs apart;
`b01.py`, `b02.py`, `pace.py`, `hold_check.py`, `passcount.py`, `after_all.sh` added). Emulators: 5562 (Fold_QA_GU), 5566 (cover).
- B-01: PerformScore graded a group on its first key and Transport called the chord's other keys WRONG (a perfect two-hand run
  said "You missed F twice"; a Ramp logged 17 phantom wrong keys a pass). `PerformScore.covers`: a key of a group already graded,
  inside its ok window, is CORRECT and counts nothing more. PerformTest. Before: 804 WRONG flags over the walk's Perform and Ramp steps; the 26 B-01 steps re-run: 0.
- B-02: `assets.list("voice")` came back short (596 of 3,975) in some launches and the lines it missed went to the phone's TTS
  for the rest of the process. engine/voice/AssetIndex: the listing, then an open of the file for a name it lacks (cached);
  Voice's recordings and the coach's course folders use it (`voice: the listing missed <key>; found on disk`). AssetIndexTest.
  80 launches: the listing was short in 4, 0 lines in the phone's voice (before: 13 of 307 launches).
- Coach reactions mid-try (afterdark): 977c7e4a dropped them while the mic listens on the speaker. Now CoachHold keeps the most
  relevant one (rank: hard > mistake = recovery > run and the rest > nudge; a newer one of the same rank or higher replaces it;
  stale after 8 s) and says it when the player has been quiet 1.5 s (Extras.heard from CheerFeed on every key) or in place of
  the line a step's end or a failed try gets (`coach: <id> held for a pause`, `said at a pause, held N ms`, `said for
  step_passed`). The line said at a pause makes the mic deaf for its length, so keys played in its first seconds are lost (the
  trade Roy asked for). Headphones, MIDI and `--es midi`: as before. CoachRulesTest aReactionMidTryIsHeldForThePauseAndExpires.
- Pacing: no coach START line before a step's words (the coach narrates them anyway); at a step's end a clean pass gives the
  moment to the coach's line ("Clean." stays on the bar, unsaid), a pass with something to say keeps the pup's feedback, said
  right after the chime, and the coach takes no step-passed line. Liam's longer narration itself is unchanged (content).
  Coach on (male_us), 6 steps: step open to its words 5.2-7.8 s before, 4-7 ms after; step open to play 14-19.5 s before,
  8.5-11.4 s after; step end to the feedback 5.9-6.4 s before, 0.4 s after.
- Long notes: assets/samples-long (scripts/extend_samples.py: each 2 s sample's sustain looped pitch-synchronously to 8 s, the
  decay slowed to 2-6 dB/s, mono, 706 KB decoded, under SoundPool's 1 MB). The 2 s set loads first as before (2.2 s); the 8 s set
  decodes about 5 times slower, so it loads behind and StageSound swaps it in (`sampler: 23 long samples in`, about 16 s after a
  cold start on the emulator). noteOff fades over 90 ms (StageSound.RELEASE_MS) before the stop. APK contents +1.2 MB.
- B-03: the phone's TTS engine starts 1.5 s after launch when the model will not say the run-time lines. B-04: the spoken
  feedback names a C by place ("the C below middle C"), FeedbackTest. B-07: one silent prepare warms the clip decoder; clip
  starts now log `clip: <asset> started, prepared in N ms` and `clip: <asset> end` (80 launches: median 77 ms, max 183 ms,
  none over 500; before 18 of 614 over 500, worst 1,027). B-08: a failed rhythm round counts notes right on the beat ("0 of 6
  ..., 6 close"), RhythmTest. B-09: a pass with misses is titled "Passed". B-10: `--es midi` reaches sight levels 1 and 2 (the
  Debug routes notes above). QaFixWiringTest pins the wiring.
- B-05, B-06: no audio made; docs/QA-2026-11-02-missing-lines.md lists the keys, files, folders and words per voice.
- UI: the daily workout's three tiles stack as rows where a tile would be under 100 dp x the font scale (the cover screen at
  1.5), a one-word name shrinks instead of breaking, the art draws at font scale 1. Learn's header counts placement's skips:
  "0 of 64 lessons, 6 skipped" (was "0 of 64" on the 70-lesson road), CoursePath.progressLine, CoursePathTest.
- Tests: 2104 JVM, all green but PopPrivateTest (keyless worktree). Lint 0 errors.
- B-06 rendered 2026-11-02 for Rory, Claire and Sienna with the local Chatterbox course pipeline (tts-bakeoff/voices
  course_render.py, rows in elevenlabs/course/coach_extra.json; picked takes WER 0). B-05 ("Listen to both hands together.",
  ac35d6394729a54a) is not a gap: the kids' Hall uses the same words, so it is a kid line and CoachRulesTest forbids coach
  audio for it; the normal voice says it. Give the grown-up course its own wording if it should be narrated.
- Early keys (re-test, t2-touch step 3): a right key up to EARLY_RIGHT_MS (600) ahead of its group now counts; before, a
  key over 200 ms early was dropped and the lesson waited for a note already played. Wrong keys keep the 200 ms window.
- Re-test of all 70 Road lessons on the fixed build: 155 of 155 scripted steps passed (after the two fixes below), 0 wrong flags on 50 Perform steps,
  62 of 62 Listen steps sounded. The first pass missed 2: the early-key bug above and a harness offset ("sit", walk.py and passcount.py).

## 2.20.0 subject packs
2026-11-02, branch `packs-merge` (main + packs-core, -voices, -strings, -chess, -cook, -content-strings, -content-chess-cook, merged
in that order), versionCode 40, not pushed, tagged or released. The plan is docs/PACKS-PLAN.md, the wave-1 reports docs/PACKS-NOTES.md.
- What exists: five subjects (engine/subject/Subject.kt: piano, ukulele `uke-`, guitar `gtr-`, chess `chess-`, cooking `cook-`),
  kept per profile (`Prefs.subject`), chosen in the subject gallery (2.20.1: the badge atop the rail opens it; the chips are gone) (grown-ups all five, big kids piano and chess, little kids none).
  Learn shows the subject's road and only its tabs, with its picture where piano has the pup. Courses: `Courses.of(subject)`
  (piano COURSE; engine/strings CourseUkulele.kt 20 lessons and CourseGuitar.kt 24; engine/chess/CourseChess.kt 20;
  engine/cooking/CourseCooking.kt from the 16 recipes in assets/cooking, Recipes.BUNDLED, 8 skills then 8 dinners). Any lookup by
  id goes through `Courses.lesson(id)` / `Subject.of(id)` (the debug route, a restored screen, Next lesson, LessonScreen's number).
- Steps with a `Game` carry no exercise. `Game` is a sealed interface (the Playground's 24 objects, `ChessPuzzle`, `ChessReach`,
  `CookSession`); ui/Subjects.kt `SubjectStage` draws the three new ones inside the shared runner (LocalCheers provided, the step
  pop's area set); `LessonStars.graded` counts a game step (Next asks before skipping a puzzle); a subject's last step has no Finish
  button (the puzzles or the session end the lesson).
- Strings: ui/Lane.kt (`Lane { Notes(LaneNotes); Surface(LaneSurface) }`, KeyboardLane exactly as before); ui/strings/FretboardLane
  draws through it (LaneNotes gained `expected`, LaneSurface `song` and `lights`, unused by the keyboard). StringsLesson swaps the
  sampler (samples-uke, samples-guitar) and the mic preset (MatcherConfig.strings) per lesson. Shapes gained E5 and A5 (the
  guitar's power chords); StringsTest checks every course chord is a shape and every note in range.
- Chess: chesslib 1.3.4 (JitPack, settings.gradle.kts exclusiveContent), assets/chess/puzzles.json (600 Lichess puzzles), ui/chess
  Board (tap, tap) and ChessStages. Cooking: CookSession (voice commands with a Next/Repeat fallback, pace bags), the pantry picker
  ("What have you got?") as a button under the Dinners banner on Learn's cooking road (ui/cooking/PantryPicker.kt PantryButton,
  `--es screen pantry` alone).
- Art (Roy's Gemini set, res/drawable-nodpi): tile_* in the chips and Learn's header, skill_*/dinner_* (ui/cooking `recipeArt`) on
  the recipe's lesson card, the pantry rows and the session header. Licences: a "Subject and recipe pictures" line. docs/ART-REQUESTS.md
  notes what they satisfy and what is still asked for (fretboard woods, hands, chess pieces: glyphs stay).
- Piano's words stay piano's: on another subject no "Got a piano?" ask, no pup at the piano (LISTENING in strings steps,
  GET_READY for a PLAY scene), no 3-star rule line on the finish, no pup-world drop (lessonDone returns null), no Chords tile on
  Today, "Your turn, the notes wait" for "Right hand, ...", and the coach (afterdark) held for the whole lesson (his bank speaks of
  keys and notes). Piano's paths are unchanged.
- Recordings: `Courses.recorded()` (piano's lessons) is what SpokenCatalogTest (both recording tests) and
  CoachRulesTest.theCourseFilesAreTheCatalogsGrownUpLines check against; `SpokenCatalog.all(library, lessons)` lists every subject
  by default. The render job removes the exemption (recorded() = lessons()). Until then the new subjects speak in the phone's voice.
- Voice packs: the APK ships Liam only; Claire, Sienna and Rory download (afterdark/VoicePacks.kt, scripts/voice_packs.py).
- APK: `packaging.jniLibs.useLegacyPackaging = true` stores the sherpa-onnx library deflated (24.2 MB to 9.7 MB, unpacked at
  install, ~24 MB more on the phone). Keyed-style debug APK (`-Psharpears.afterdark=true`, app/build/outputs/apk deleted first):
  202,605,013 bytes before, 188,155,073 after (the final 2.20.0 build). Assets, piano and Liam untouched.
- Tests: 2,173 JVM, all green but PopPrivateTest (keyless worktree). Lint 0 errors, 34 warnings.
- QA (emulator-5562 Fold_QA_GU): piano re-test `python run_all.py sit together five-g` (QA_COURSE = the 2.19 dump, QA_OUT and QA_SCR
  under app/build) 3 lessons done, every step passed. New subjects: scripts/qa-audit/packs_walk.py (copy jvm/QaPacksDumpTest.kt
  into app/src/test once to dump the courses to app/build/qa-packs; `--learn` for Learn and the pantry only; `PACKS_SLOW=2` on a
  busy host): Learn per subject, the first two lessons of each step by step (strings by `--es midi`, chess by tapping the squares
  found in a uiautomator dump with the targets and solution from the log, cooking by Next), one chess puzzle step, the pantry.
  Screenshots app/build/screens/2.20-*.png (not committed).
- Open (from PACKS-NOTES and the merge): voice-pack hosting is Roy's call (a public GitHub release publishes the voices; R2 or
  similar), until then Claire, Sienna and Rory cannot download and their existing users go quiet until they tap the row; no delete
  button, fixed "60 MB" label. New subjects' lines (lessons, pace bags, coach_cooking.json, coach_pace.json) not rendered. Cooking's
  voice commands untested by real speech (the emulator's recognizer has no on-device model, error 13); recognizer restarts may beep.
  Chess: the "check" lesson uses mateIn1 400..500, the "endgame" theme at 400..1100 may not be K+Q, "Nf3"/"d4" captions may need
  `say` overrides when rendered, glyph pieces, no drag. Strings: no hint glow, pointing hand, ghost hand or octave arrow on the
  fretboard; RunReplay and the lane dump are keyboard-only; no mic walk (scripted MIDI only), matcher gaps (G2 heard as G3, fast
  repeats under 500 Hz); Android 9 plays the piano samples; Oh Susanna and Amazing Grace want an ear check. Today (plan, Continue,
  comeback) and the road's last line ("Keep going with songs") stay piano's. The stock skill is 125 min, bolognese 90. AVD
  Fold_PK_Core (4.5 GB) can be deleted.

## 2.20.1 subject picker and lesson pictures
- Picker (Roy chose "badge + photo gallery"): engine/subject/SubjectPicker.kt (who gets the gallery, done/next per subject via CoursePath.next); ui/Subjects.kt badge atop the rail (slim row on phone and cover), photo-card gallery sheet ("What do you want to learn?", `--es screen subjects`, opens once after the update via Prefs.subjectGalleryShown); Today on a non-piano subject shows that subject's Continue card and hides piano rows; Songs/Practice headers say "Piano" off piano.
- Lesson pictures (Roy: "why are the new lessons just words"): engine/theory/SubjectVisuals.kt FretboardVisual (drawn with FretboardLane's shared drawFretboard/drawChordDiagram; strings via Neck "string:fret" counted from the floor), BoardVisual (read-only ChessBoard with tints and arrows; SubjectVisualsTest checks every FEN, move and promised mate/check/pin), PhotoVisual (12 technique_* photos from Roy's Gemini plan, falls back to recipeArt). Every READ scene has one except 7 posture scenes. PacksSpokenLinesTest + test/resources/packs-spoken-keys.txt freeze the spoken lines (the subjects coach render is keyed on them): change a caption only together with a re-render.

## 2.20.2 chess board restyle (branch packs-chessboard, merged in 2.20.2 below)
- Roy: "not a fan of how the chessboard looks". ui/chess/Board.kt: cream (#EDDFC4) and walnut-plum (#8B5D4F) squares in a dark wood frame with a groove, lamp sheen and inner shadow; coordinates inside the edge squares in the other colour; amber wash for last move (soft) and selected (strong), dots (rings on captures), red radial on a king in check (`BoardLook.check`, `checkedKing(board)`, "in check" added to the square's TalkBack label), teal tint for a lesson's squares, one rounded 78% amber arrow that stops short of its pieces. BoardColors holds the colours (BoardColorsTest holds the contrast).
- Pieces: res/drawable/chess_{w,b}_{k,q,r,b,n,p}.xml, Colin M.L. Burnett's Wikimedia set used under its 3-clause BSD option (also offered under GFDL, GPL, CC BY-SA 3.0); scripts/chess_pieces_to_vector.py converts scripts/chess-pieces/*.svg (fills warmed to ivory and near-black). Licences screen entry + assets/licenses/bsd3-cburnett-chess.txt. No glyphs left.
- Motion: a piece slides in 180 ms ease-out (wrong move: out 110 ms, back 180 ms); skipped when the system's animations are off (`reducedMotion()`), arrows then appear grown. Soft piece shadow: blurred silhouette on Android 12+, hard offset below.

## 2.20.2 riffs (branch packs-riffs, merged in 2.20.2 below)
- A sixth level, "Riffs", ends each strings course (CourseUkulele.kt RIFFS 6 lessons `uke-riff-*`, CourseGuitar.kt RIFFS 8 `gtr-riff-*`; the old five levels untouched). Each lesson: READ (3-4 FretboardVisual scenes), LISTEN the whole, PLAY half one, PLAY half two, PLAY whole, PERFORM twice through (pass 80). Built by the file-private `riff(...)` helper, so LISTEN = first + second, the last PLAY = the same, the PERFORM starts with the first half.
- Uke: chop (reggae off-beat, 72), island strum (calypso, 72), rolling fingerpick (C Am F G, 66), When the Saints (public domain tune, 80), campfire hook (hammer-on pairs as plain notes, 72), blues lick in C (blues scale, 76). Guitar: power chord riff (E5 A5, 80), boogie in E (72), pentatonic lick in E minor (80), campfire hook (76), Travis-style thumb and fingers (66), walking bass (76), Greensleeves in E minor (public domain, 3/4, 72), A minor roll (3/4 six-note roll, 66). Everything else is original, written in a plain style. No G2 anywhere, nothing past the fourth fret.
- RiffsTest guards what the matcher needs: no pitch at B4 or lower struck again within 400 ms at the lesson's tempo, no G2, the halves make the whole, the lane's dots (Placement, lowest fret) are all shown by the READ pictures. ExerciseRangeTest counts 26 and 32 lessons and a sixth level title.
- Spoken lines: 150 new lines (docs/RIFFS-NEW-LINES.json, [{key, orig}] for the coach render); packs-spoken-keys.txt only gained lines (289 added, none changed). The old levels' words are byte-identical.

### 2.20.2 status (branch `packs-merge2`, versionCode 42; main 2.20.1 + packs-chessboard + packs-riffs, CLAUDE.md the only conflict, both kept; not pushed or released)
- Chessboard and Riffs: the two sections above, unchanged by the merge.
- Step photos: every one of the 196 cooking steps has one. scripts/step_photos.py reads art/steps/steps-map.json, copies the 134 step-*.webp
  into res/drawable-nodpi as step_<recipe>_<index>.webp (3.7 MB; shared steps copied once) and writes ui/cooking/StepPhotos.kt
  (`STEP_PHOTOS`, recipe id -> one drawable per step, technique_/skill_/dinner_ reused). Rerun it when the set changes.
  CookSession shows ui/cooking/StepClip.kt `StepPicture` above the step text: the photo with SubjectScenes' kenBurns over 20 s,
  a 600 ms cross-fade between steps.
- Streamed clips: assets/cooking/clips.json ({recipeId: {stepIndex: file}}, `Recipes.clips`, `Recipes.clipUrl(base, id, i)`;
  RecipeTest and CourseContentTest skip it like coach_cooking.json) lists 25 steps over 18 clips: dice-onion, mince-garlic,
  pan-hot on every step whose photo is that technique, and steak-pan-sauce-greens-0..14 on that recipe's own steps (a recipe's
  own clip wins). A step with a clip plays it muted and looping in the photo's place from MEDIA_BASE_URL + "cooking/" + file:
  Media3 ExoPlayer 1.11.1 (media3-exoplayer only, no media3-ui: a TextureView cropped to cover, clipped round), one process-wide
  SimpleCache (cacheDir/clips, 200 MB LRU), the next step's clip prefetched by CacheWriter. The photo stays on top until the
  clip's first frame renders and comes back on any error, no network or empty base URL (no spinner, nothing waits). No audio
  focus is taken; the player is released when the session leaves (logged `cook: clip player released`). Logs: `cook: clip
  loading|playing|prefetched|prefetch failed|failed (<code>), the photo stays`. StepMediaTest: a photo per step, clips on real steps.
- scripts/encode_clips.py: art/video/*.mp4 -> art/video/stream/<same>.mp4 (960x540 H.264 High, CRF 26 capped at 1.5 Mbps, no
  audio, +faststart, 8 s; these clips come out at 0.37-0.84 Mbps, 0.37-0.84 MB each), skips a file still being written, then
  rewrites clips.json from what is in stream/. Clips are never in the APK; upload stream/*.mp4 to <MEDIA_BASE_URL>cooking/.
- MEDIA_BASE_URL (build.gradle.kts): `-Psharpears.mediabaseurl=<url>`, else secrets.properties MEDIA_BASE_URL, else empty (photos
  only). VOICE_PACK_URL now defaults to MEDIA_BASE_URL + "voices/" when MEDIA_BASE_URL is set and VOICE_PACK_URL is not (else
  the GitHub release as before). Roy's host is an R2 bucket (voices/<voice>.zip, cooking/<clip>.mp4), set in his secrets.properties.
- Emulator test (5562 Fold_QA_GU, `-gpu swiftshader_indirect`): the stock `c2.goldfish.h264.decoder` fails under swiftshader
  (ERROR_CODE_DECODING_FAILED; the photo stayed, so the fallback held); start the AVD with `-feature -HardwareDecoder` and
  c2.android.avc plays. Local server: a folder with cooking/<file>.mp4, `python -m http.server 8766`, `adb reverse tcp:8766
  tcp:8766`, build with `-Psharpears.mediabaseurl=http://127.0.0.1:8766/`, `--es lesson cook-shakshuka --ei step 1`. Seen:
  dice-onion streamed and played (one GET, loops from cache), mince-garlic prefetched and played 0.4 s after Next with no new
  GET, step 3 photo only, player released on Back; server stopped + cache cleared: prefetch failed, then
  ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, the photo shown throughout. Screens app/build/screens/2202-*.png (not committed).
- Checks: 2,196 JVM tests, all green but PopPrivateTest (keyless worktree); lint 0 errors, 35 warnings. Keyed-style debug APK on a
  clean package: 199,129,298 bytes (under 200,000,000 by 0.87 MB; step photos 3.7 MB, Media3 the rest of the growth).
- Open: the clips are not uploaded by this branch; no real-phone or real-R2 playback check yet; the muted clip keeps playing if the
  app goes to the background mid-step (it stops when the session closes); the APK margin is thin (next trims: re-encode the step
  photos at a lower webp quality, about 1.5 MB, or move them to the media host like the clips).

## 2.21.0 kitchen
Branch `packs-kitchen` (2026-11-03, from main 2.20.3 cf930f44), versionCode 44, not pushed, merged or released. Roy: dinner is not a
Duolingo-style path. Cooking is three areas: Learn on the cooking subject has three tabs (LearnTabs TONIGHT, SKILLS, COOKBOOK; wire
"tonight", "skills", "cookbook"; Subject.COOKING.tabs; a subject with no ROAD tab shows its tabs in every layout; `pick` falls back to
the first tab shown, so cooking opens on Tonight and a piano tab kept never lands on Skills). Debug: `--es screen learn --es tab tonight`.
- Tonight (ui/cooking/Tonight.kt `KitchenTonight`): "What are we cooking tonight?" or "This week: N dinners planned" with Plan my week, then
  shelves of 240 dp photo cards (RecipeCard: photo 4:3, title, Kitchen.time, Kitchen.difficulty, up to three skill tags): Trending this week
  (from the media host, a "New" ribbon and its category; chips per category present when there are more than 4), Under 30 minutes (the
  dish's whole minutes <= 30, worked out, never a tag; no bundled dinner is that quick, so it fills from Trending), Date night, Comfort
  food, Impress someone (the recipe JSON's new "shelves": date-night, comfort, impress; all 8 dinners tagged), and What have you got? (the
  pantry, now a shelf: Choose opens the chips in a sheet). Skills are never on Tonight. PantryButton and the road's levelExtra are gone;
  `--es screen pantry` still shows PantryPicker alone.
- Recipe page (RecipePage.kt `RecipeSheet`, a full sheet): hero, category (not dinner), time and difficulty, "Inspired by ..." (Trending),
  the coach's DINNER_START line, Serves - n + (Servings.scale: only a line's leading number, "1 1/2", "3/4", plural unit words; kept per
  dish in the kitchen store), You need, Contains <allergens>, Uses <skills> with "New to searing? A 40-minute lesson" (the first skill
  not done; its lesson), To go with it (the new "pairing": a drink and a song mood, all 8 dinners), Shopping list (ACTION_SEND text,
  scaled), Start cooking (the dish's lesson opened at step 1, the session: the recipe page and the checklist replace "what you need").
- Skills: the road (Road, unchanged) on Courses.path(COOKING), which is now the Skills level only, so the gallery and Today count the 8
  skills and a dinner's finish has Done, not Next lesson. COURSE_COOKING keeps both levels (the spoken catalog and Courses.lesson unchanged);
  Courses.lesson also finds a Trending recipe ("cook-<id>"); LessonScreen's header says "Tonight" for a lesson on no road.
- Cookbook (CookbookTab.kt `KitchenCookbook`): a grid of plates (the photo taken, else the dish's), day, category, stars, note, Cook again
  (its recipe page); empty: a warm line and "Find something for tonight". Stored per profile: data/KitchenStore.kt, preference file
  "kitchen" (ProgressFiles.NAMES, so backup, import and profile deletion carry it) through engine/cooking/Cookbook.kt (KitchenStorage:
  "cookbook" JSON newest first, "plan" = "<ISO week>|ids", "serves:<id>"). Plates' photos: filesDir/cookbook/<profile>-<ms>.jpg.
- The session (CookSession.kt): PREP (each ingredient for the servings chosen as a checkbox, PREP_LINE said, Ready or "next" or Skip; a
  dish of 2 ingredients or fewer goes straight in), COOK, FINISH. Timers (engine/cooking/CookTimers.kt): a timed step starts its timer when
  it opens, once; it keeps running after Next; a slim bar shows every timer (label = CookTimers.shortName, the step's food: "Onion",
  "Tomato paste", else "Step 5"), ended ones in the accent; a tap shows that step (Next reads "Back to step N" and returns without
  grading); each end is said once: "Time's up: the onion." / "Time's up on step 5." The old single "Time's up." is gone. Pace, check-ins,
  voice commands, clips, stars as before. FINISH (CookFinish.kt): the coach's DINNER_DONE line (a skill: the stars line), Snap your plate
  (ActivityResultContracts.TakePicture into a FileProvider uri, res/xml/file_paths.xml `files-path cookbook/`, no CAMERA permission;
  EXIF turned upright), 1 to 5 stars, a note, Save to Cookbook / Not now (deletes the photo), then the share card (ShareCard drawn by
  Compose, captured with rememberGraphicsLayer, PNG in cache/share, Share.files) and Done; Done calls onEnded, then the usual finish.
- Coach: PaceBag DINNER_START and DINNER_DONE, 6 grown-up lines each; coach rows in src/afterdark/coach/coach_pace.json (key =
  SpokenCatalog.key). Cooking is grown-ups only (Subject.forProfile), so kids never see it.
- Remote (ui/cooking/Media.kt; MediaHost.bind in MainActivity): everything from BuildConfig.MEDIA_BASE_URL is mirrored at the same path
  under filesDir/media (engine/cooking/Trending.kt TrendingCache, written whole then renamed; a 404 is not asked again this process).
  Trending: `trending/trending.json` ({"week","recipes":[{id,title,category,photo,json,shelves}]}) fetched once per app start
  (TrendingFeed.start, the first time Tonight opens), the kept copy shown first and on any failure (none: no shelf), old recipes' folders
  pruned; each `trending/<id>/recipe.json` fetched once (Recipes.parse remote=true: the strict shape plus "photos"/"clips"
  {stepIndex: path}, "allergens", "inspiredBy"; unknown shelves such as "trending" dropped; the manifest's category wins; a bad entry,
  bad path or bundled id is left out). Card photo `trending/<id>/hero.webp`, step photos as the recipe names them, clips at base + path.
  Step photos: the 134 step_*.webp are out of res; scripts/step_photos.py writes StepPhotos.kt (local(R.drawable.technique_x) or
  host("step-x-n.webp") = `cooking/steps/step-x-n.webp`) and art/steps/upload-list.txt (134 host paths, files in art/steps). A host photo
  shows the dish's hero until it is here and when it never comes; the next step's is fetched ahead.
- Tests: KitchenTest (shelves, skills, difficulty, time, scaling, groceries), CookTimersTest, TrendingTest (the W45 manifest and one recipe
  in test/resources/trending, the mirror with a fake host), CookbookTest; RecipeTest, StepMediaTest, PaceBagsTest, LearnTabsTest,
  SubjectTest, SubjectWiringTest, ProfilesStoreTest, ProgressFilesCoverageTest updated. 2,212 JVM tests, all green but PopPrivateTest
  (keyless worktree). Lint 0 errors, 36 warnings.
- APK (keyed-style debug, `-Psharpears.afterdark=true`, app/build/outputs/apk deleted first): 195,766,355 bytes (2.20.2: 199,129,298; the 134 step photos, 3.7 MB, are on the media host now).
- Emulator (5562 Fold_QA_GU, `-gpu swiftshader_indirect -feature -HardwareDecoder`; a scratch folder with cooking/steps and the W45 drop
  served by `python -m http.server 8766`, adb reverse, `-Psharpears.mediabaseurl=http://127.0.0.1:8766/`; then the real
  https://pub-7518ad1cba3b4747815b445b25704d47.r2.dev/ with filesDir/media cleared): Tonight with Trending (5, then 6 with a 3-step,
  2-ingredient QA drink that skipped the checklist and went through to the Cookbook), a recipe page at 4 servings, the share of the list,
  the checklist, Garlic, Onion and Tomatoes timers at once, "Time's up: the garlic." said, a timer tapped and back, the finish with the
  emulator camera's photo, 4 stars and a note, the share card shared (878x1110), the Cookbook with entries, Plan my week (4 dinners, 14
  cloves garlic merged) and "This week: 4 dinners planned"; on the real host Trending loaded and the not yet uploaded step photos fell
  back to the hero. Screens app/build/screens/2210-*.png (not committed).
- Open: upload art/steps per upload-list.txt to <MEDIA_BASE_URL>cooking/steps/ (until then the bundled steps show their dish's photo);
  the plates' photos stay when a profile is deleted (named after it, not removed); the new lines (PREP_LINE, timer lines, dinner bags)
  are not rendered (the phone's voice); "Under 30 minutes" is empty without a quick Trending dish; LessonScreen's Back button shows under
  the finish screen (it steps back to "what you need").

## 2.23.0 light dinners (versionCode 50)
- Recipes carry `calories` (about how many a serving has, 0 = not known; a Trending recipe.json may carry it too). Tonight's new
  `Shelf.LIGHT` "Under 500 calories" sits after "Under 30 minutes" and, like it, is worked out (`Kitchen.LIGHT_CALORIES`), never a tag.
  The card shows "390 cal", the recipe page "About 390 calories a serving" (per serving, so the servings stepper leaves it alone).
- Four new dinners, each under 500: lemon-garlic-chicken-beans (310), cod-tomato-olive-beans (390), chickpea-spinach-curry (340),
  turkey-lettuce-cups (370). The eight old ones are 630 to 940 (estimates from their ingredient lists). Chicken and turkey also fill
  "Under 30 minutes". Steps reuse old step texts where they say the same thing (same key, same audio).
- Images are made in Gemini (Roy's Google plan, through Claude in Chrome) by default; fal only when Roy asks (2026-11-03).
- Art: 29 fal nano-banana pictures in the old moody style (art/light-sheet.jpg): four dinner_* drawables, 25 step photos uploaded to
  R2 cooking/steps/; art/steps/steps-map.json gained the four (shared steps reuse old photos), StepPhotos.kt regenerated.
- Liam: 89 new lines (C:\dev\tools\elevenlabs\course\coach_light.json, render chain tts-bakeoff/voices/liam_light.sh). Claire, Sienna
  and Rory don't have them yet.

## 2.24.0 Candlelight look, voice notes, only with headphones (2026-11-04)

- Why: Roy, "the dog mascot doesn't really match" the coach; mockups at https://claude.ai/artifact/3Qrqb4pd6NiYXuv3d2auVS (A Candlelight chosen;
  B Velvet's voice notes kept). Dipsea's tasteful no-face look and Replika's voice-retention data were the reasons given.
- Candlelight (ui/Candle.kt): ONE switch, `LocalCandle`, provided by MainActivity from `Extras.candle(profile, prefs)` (afterdark:
  CoachHost.candle = CoachGate.narrates, a grown-up with a voice chosen and the Plain look off; noafterdark: false). Pup, PupClip
  (and so PupBow) draw `CandleGlow` in the pup's place (a clip flares); Confetti and the paper's paw prints stay off; SharpEarsTheme
  reads LocalCandle: `candleColors` (always dark, amber E8A25A on 0E0A09, wine-dark containers) and `candleType` (headlines in
  FontFamily.Serif). `CandleState.speaking` (set by CoachHost while a line or note plays) makes the glow breathe faster.
  The picker (no profile yet) and kids keep the pup.
- Voice notes: assets/coach/notes.json (src/afterdark: 30 {key, caption}, written by C:\dev\tools\elevenlabs\course\coach_notes.json),
  recorded by Liam into male_us/course/<key>.ogg (liam_notes.sh, 30 of 30). `Extras.VoiceNote()` in the grown-up calm finish's
  `below` (not after a skip): CoachUi.VoiceNoteCard, "<voice> left you a voice note", play/stop, the words once it plays.
  VoiceNotes.index: in order, then the 26 that name no count (COUNTED 0, 9, 19, 29) in turn; given count in
  Prefs.extraString(coachNotesGiven). Other voices show no card until they record the notes.
- Only with headphones (Settings > Playing > Coach voice, Prefs.extraFlag coachPhonesOnly): CoachHost.on() and narration() say
  nothing while Stage.headphones() is false (the pup's voice narrates instead). Notifications were already neutral ("Sharp Ears" +
  what is waiting); no PIN added (turning the coach on already asks the parent gate).
- Tone (Roy, 2026-11-04): Liam's four refs are all soft (low voice 31%, warmly 29%, seductive 26%, chuckles 14%); he wants no
  re-record, NEW lines in other tones mixed in (playful, upbeat, proud) and the thin moments filled out (stars2 3, focus 2 each, hard 4).
- Checks: keyed 2,248 JVM tests, 0 failed (2 skipped); keyless `checkNoAfterdarkDebug` passed (155 captions). Emulator Fold_QA_GU
  read-only on 5560: Today, What's new and Settings in Candlelight; the finish's voice note card was not walked on screen.
- 2.24.1 (Roy: Songs and Practice "better suited for learning instruments"): ui/HomeShell.kt `homeTabs(instrument)`, a subject with
  Subject.mic false (cooking, chess) has Today, Learn and You only; MainActivity shows Today for a link to a tab it lacks.
  HomeTabsTest; NavTest reads the new HomeShell call. Seen on the emulator: Cooking's rail with three tabs.
- 2.24.2 (Roy: "Remove the whole tab for cooking ... piano is just taking over every other skill"): `homeTabs(subject)`: cooking
  has one tab (LEARN) and HomeShell draws no bar or rail for one tab, only the subject badge and a gear (onSettings: openSettings
  behind guardForKids); chess keeps Today, Learn, You; the instruments all five.
- Open: the Trending recipes (remote) are not in Liam's voice: coach_trending_2026W45.json (102 rows) was written, never rendered,
  and the app has no way to fetch coach audio for a remote recipe (narration reads the APK's or the pack's course folder only).

## 2.25.0 Liam's livelier tones

- Roy picked tone samples 2 (playful: `[chuckles softly]`, EX 0.6 CF 0.3) and 4 (proud: `[warmly]`, EX 0.55 CF 0.3) of
  tts-bakeoff/voices/liam_tones.sh. 140 new moment lines (Sonnet; C:\dev\tools\elevenlabs\course\coach_tones.json, {key
  <moment>_tNN, moment, tone, orig, coach}; 68 playful, 72 proud; 7 gendered -> _w/_m), rendered by voices/liam_moments.sh
  (D:/tts-voices/liam/moments_<tone>, 147 files, all clean; stars3_t03 marked clean by hand: the ASR wrote "everyone" for
  "every one"). scripts/coach_tones.py encodes them like coach_bank.py's male_us (-20 LUFS, ceiling) and appends them to
  male_us/lines.json (157 -> 304); rerun it after coach_bank.py, which rewrites lines.json without them. No code change: the
  bags (PraiseBags) draw every line of a moment before a repeat, so the soft and the lively ones take turns. Thin moments now
  11-12 (stars2, hard, streak, nudge, comeback, goodnight), focus and runN 6-7. Liam only; the other voices keep 157.
- 2.25.1 (Roy: "robotic" when Liam talks low, then lifts): tts-bakeoff/voices/whisper_lab.py + whisper_lab2.py + whisper_score.py.
  Real ElevenLabs Liam through every vocoder stays smooth, so the rasp is in the generated whisper, not the vocoder. Roy picked
  file 4 by ear (stock Chatterbox vocoder, EX .5 CF .5, no watermark). course_render.py `LOWFIX=1` applies it to low voice /
  seductive lines only (other tags keep r3 vocoder, EX .35 CF .15, watermark). voices/liam_lowfix.sh re-recorded Liam's 717
  such lines in D:/tts-voices/liam/subjects (old takes/finals/oggs kept in *_r3/, asr_r3.json, lines_r3.json) and copied the
  oggs into male_us/course (711; 6 are retired lines the app no longer ships). 80-line check (take 1): UTMOS 3.59 -> 3.95 (ElevenLabs Liam 3.57), rough 0.49 -> 0.47; 10 of the
  717 have no clean take (as before). The other voices are untested with it (they already use the pool vocoder).

## 2.26.0 recipe library (2026-11-11, branch `cook-library`, versionCode 56)

- Roy (2026-11-11): the 100 recipes of `Claude Code\recipes\batches.json` (all four batches) go into the app. Delivered like
  Trending, from the media host, but on Tonight's ordinary shelves: `recipes/library.json` (`TrendingManifest.LIBRARY`, the
  Trending shape with "version" for "week") read by the same TrendingCache (now given its manifest path; it prunes only that
  manifest's folder) through `LibraryFeed` (ui/cooking/Media.kt: `RemoteFeed`, which TrendingFeed now also is). The library asks
  its 100 recipe.json again only when the host's manifest differs from the kept one (`TrendingCache.changed`; the version is a
  hash of everything staged); Trending still asks every start. Offline: the kept copy, as Trending.
- Tonight: the library's dishes join `dinners` (Under 30 minutes, Under 500 calories, the tagged shelves, the pantry, Plan my week
  for the dinners) and a new shelf per kind after the tagged ones (`Kitchen.byCategory`, "Dinners", "Breakfast", "Sides",
  "Snacks", "Desserts", "Drinks"; bundled and Trending dishes are on them too). Never on "Trending this week". Recipes.find,
  the Cookbook, "Cook again", clips (`clipUrl`) and the card photo (`trendingPhoto` reads both manifests) work as for Trending.
- Staging: `python scripts/stage_library.py` writes `D:\ai\sharp-ears-media` at the host's paths (library.json,
  recipes/<id>/recipe.json with "clips" for each step with a pick in `D:\ai\sharp-ears-steps\picks`, cover.webp, step-<n>.webp,
  clip-<i>.mp4 encoded like encode_clips.py but 24 fps kept and cropped to 16:9) and UPLOAD.md (counts, paths, the stand-ins).
  A step photo not made yet points at the latest earlier one there, else the cover; re-run the script as files arrive.
  2026-11-11: 741 files, 117.0 MB; 248 clips; 413 stand-in steps in 44 recipes (batch 3's last 19, all of batch 4).
- Coach: the script appends every library coach.json row to assets/cooking/coach_cooking.json (1,054 new, 1,280 rows) and copies
  Liam's renders (D:\tts-voices\liam\recipes_b1..3\app_opus) into male_us/course (811 files). Narration finds them by
  SpokenCatalog.key like any step. Batch 4 (243 lines) has no render: those steps, and every library chat and ask line (the
  coach.json rows cover step texts only), fall back through RecordingChoice: no narration, no assets/voice recording, so the
  Kokoro model if installed, else the phone's voice, reading the plain text. CoachRulesTest accepts a course file whose key is
  a coach_cooking.json row; the library is not in "Liam narrates every grown-up line" (bundled only).
- Tests: LibraryTest (the staged manifest and miso-salmon-greens with clips, in test/resources/library, through the mirror; with
  SHARP_EARS_MEDIA set, every staged recipe.json parses and every photo and clip it names is staged).
- Open: upload D:\ai\sharp-ears-media to the host; the stand-in photos; batch 4's clips and Liam's batch 4 lines; the chat and
  ask lines in Liam's voice; the category shelves are new on Tonight (Roy may prefer chips on one shelf).
- 2.26.1 (versionCode 57; Roy: the step clip was about 40% of the unfolded Fold's width): layout E of the cook-video test (five
  layouts, screens and sheets in D:\ai\sharp-ears-layout-test) is the only one. ui/cooking/CookLayout.kt `CookStepLayout`: two
  panes (the picture at its shape, up to 60% of the width) when that gives the picture over 1.15x a stack's area and the words
  a pane of 260 dp, else the picture stacked full width as tall as it can be with 250 dp left under it (about three lines, the
  slim one-row timer, the buttons); words 22 sp in a pane under 360 dp. LessonScreen: no pup's bubble over a Game.CookSession
  step, and its column and Back row are 1200 dp wide at most (720 elsewhere). The debug switch (`--es cooklayout`) is gone.

## 2.27.0 What should I eat? (2026-11-12, branch `cook-video`, versionCode 58)
- Roy: a button that asks a few simple questions so nobody is "lost searching through hundreds of recipes". Tonight has a
  ChunkyButton "What should I eat?" under the header; it opens ui/cooking/WhatToEat.kt, a full-screen Dialog (column 1200 dp at
  most like the cook step, choices 520 dp), one question per screen, one tap answers; Back (button or system) undoes the last
  answer, the cross closes. Up to four questions (engine/cooking/Picker.kt, Ask): What are you after? (the kinds there are, Surprise
  me), How much time do you have? (About 15 minutes = 20 or less, Up to 30 minutes, Up to an hour, No rush), What sounds good?
  (Chicken incl. turkey, Beef, pork or lamb, Fish or seafood, Vegetarian, Anything; never for dessert or drink), What mood?
  (Something light = 1..500 cal, Comfort food, Date night, Impress someone, Anything). `Picker.next` lists every choice in order
  (cook-pick, Roy 2026-11-20; 2.27 hid the ones that led nowhere or gave what Anything gives, and skipped questions that narrowed
  nothing); one that would leave no dish is in `PickQuestion.empty`, drawn greyed out with "No dishes yet" and not tappable. A
  question is skipped (counts as Anything) only when every choice but Anything would leave no dish, so the flow cannot dead-end;
  one dish left goes straight to the result.
- Result: every match (`Picker.picks`, shuffled by a seed per opening; cook-pick, Roy 2026-11-20 "All available options should
  be shown": 2.27's cap of three and its "Show me others" paging are gone), in a LazyColumn, "Start over" beside the count at the
  top; cards like the shelves, three to a row, when the window is 600 dp or wider, else photo rows; one line of what it matched ("Dinner, up to 30 minutes,
  chicken: 8 dishes"); a tap opens the recipe page (logged "tonight: <id> opened from picker"). Dishes: bundled + Trending + library.
- Protein (`Picker.protein`, ponytail): the first ingredient line naming poultry, fish or meat words (stock, broth, fish sauce,
  Worcestershire left out, but they make a dish not vegetarian). Kitchen of 112 (bundled + library): dinners chicken 15, meat 14,
  fish 10, vegetarian 23.
- Tests: PickerTest (answers combine, a dead choice hidden, protein on real lists, every path through the bundled dishes ends on a
  dish; with SHARP_EARS_MEDIA the staged library too: 225 paths, none empty). No coach lines.
- Emulator Fold_API37 on 5556 (real media host): phone, Fold and a landscape tablet check; D:\ai\sharp-ears-picker-test.

## 2.27.2 Only Liam in the kitchen (2026-11-13, branch `cook-video`, versionCode 60)
- Roy: "make sure that Liam's voice is the only one playing. I don't want the robotic voice." LessonScreen sets
  `Voice.narratedOnly` while a `cook-` lesson is open; `SpeakingPolicy.enqueue` then drops (logs "voice: shown, not said (no
  coach narration)") any line whose source is not NARRATION when `World.narratedOnly` (that flag and
  `Extras.narratesCooking()`: CoachHost.narration finds the coach's recording of COOK_ALONG, so a grown-up, a voice chosen with
  the kitchen recorded (Liam; the other packs hold piano's only), the Plain look off, not hushed by Only with headphones),
  Natural voice on and not a kid. No pup recording, no Kokoro, no phone voice. Kids, other subjects, other voices, Natural
  voice off: as before. An interrupting line that is dropped still cuts off what was playing.
- Finite lines: `CookPace.words` is a fixed set of 43 times (10 to 50 seconds by tens, 1 to 20 minutes, 25 to 55 by fives,
  1 to 6 hours by halves; the screen's "About ..." uses it too); `howLong` says "Another timer is up in about X." (not the
  food's name); `CookTimers.line` is "Time's up on step N." (the bar keeps the name). engine/cooking/CookLines.kt lists every
  line: `fixed()` (lesson lines, PaceBag, finishes, 131 how-long lines, the timer lines for steps 1 to 20) and `of(recipe)`
  (what you need as scenes, each step's text, chat, ask, timer line). Not voiced on purpose: the reward sheet's lines.
- Gap: scripts/cooking_gap.py (from CookingVoiceTest.exportTheLines with COOK_LINES_OUT and COOK_RECIPES) wrote
  scripts/liam_cooking_gap.json, 1,775 rows (129 how long, 20 timer, 1,031 library chat, 265 library ask, 234 what you
  need (library 210, Trending W45 24), 96 Trending W45 steps), and appended them to coach_cooking.json. Render with
  `bash scripts/liam_cooking_gap.sh` (GPU, D:\tts-voices\liam\cooking_gap), copy its app_opus/*.ogg into male_us/course, re-run
  the export and cooking_gap.py. CookingVoiceTest fails on a cooking line with no recording that is not in the gap list.
- Open: new library batches and Trending weeks need their chat, ask and what-you-need lines rendered too (stage_library.py
  copies step lines only); until then those lines are shown, not said, with Liam on.
- Tests: CookingVoiceTest, VoicePolicyTest (the coach-only rule), CookPaceTest (the 43 times); 2,259 JVM tests, 0 failed (2 skipped).
  Not walked on an emulator or a phone; not pushed.

## 2.27.3 Liam voices every cooking line (2026-11-13, branch `cook-video`, versionCode 61)
- The 1,775 lines 2.27.2 left silent are recorded (scripts/liam_cooking_gap.sh, D:\tts-voices\liam\cooking_gap, about 3.5 h on the 5080) and copied into app/src/afterdark/assets/coach/male_us/course/ (33 MB).
- cooking_gap.py now reports 3,410 cooking lines, 3,410 voiced, 0 missing; scripts/liam_cooking_gap.json is empty. CookingVoiceTest passes; 2,259 tests, 0 failed. Debug APK 292 MB.

## cook-talk: Liam's talk variants (2026-11-15, branch `cook-talk` from cook-video 2.27.3; version not bumped)
- Roy: Liam should stop repeating the same words. A recipe may have a talk file, {"steps": {"<step index>": {"chat": [tips],
  "ask": [questions]}}} (both optional): engine/cooking/Talk.kt `Talks.parse` reads it strictly against its recipe (an unknown
  key, a step it lacks, an empty line: "cooking/<file>: <field>: ..."), but `Talks.of(recipe)` never throws: missing or bad, it
  logs ("cook: talk: ...") and gives `RecipeTalk.NONE`, so the steps say their own chat and ask as before.
- Where they come from: bundled, app/src/main/assets/cooking/talk/<id>.json (20, copied from Claude Code\talk-work\bundled;
  read through Recipes.read as "talk/<id>.json"). Library: recipes/<id>/talk.json on the media host, named by the library.json
  entry's new "talk" (TrendingEntry.talk; a bad path drops the talk, not the entry). recipe.json never changes for it: installed
  older versions read recipe.json strictly and ignore an entry field they do not know, so they never ask for talk.json.
  `TrendingCache.talk` keeps it in the mirror like the recipe (fresh asks again; only one that parses against the recipe is
  kept; a kept one that no longer parses is deleted); RemoteFeed puts it in `Talks.remote`, `cachedTalk` serves a restored lesson.
- Staging: scripts/stage_library.py checks each <recipes>/<id>/talk.json as the app reads it, stages it beside recipe.json,
  names it in the entry and hashes it into the version (so phones ask again); one that does not check is skipped and printed
  (UPLOAD.md "Talk files"). 2026-11-15, staged into a scratch copy: 100 of 100, all read by LibraryTest with SHARP_EARS_MEDIA.
- Turns (`TalkTurns`, Prefs.praiseStore "praise.talk.<recipe id>" = "<step>c=<n>,<step>a=<n>"): a step's tips are its chat then
  the talk file's, its questions its ask then the talk file's. CHATTY: each opening says the next tip in turn not heard this cook
  (CookSession `heard`, saved state), none once every one has been; each question is the next of the step's, still one when all
  are heard, CHAT_ASK only for a step with none. The place is kept unwrapped, so a tip added later comes up next. A recreate
  says nothing again (2.22.1, `opened == at`). The session only moves forward, so "back on a step" is TalkTurns' rule for now.
- CookLines.of(recipe, talk = Talks.of(recipe)) lists every tip and question; CookingVoiceTest.exportTheLines reads each
  COOK_RECIPES folder's <id>/talk.json beside recipe.json (one that does not parse is skipped and printed, as staging does).
- PaceBag: nine more lines each (Claude Code\talk-work\bags-more.json), 15 a bag, 150 in all (PaceBagsTest).
- Tests: TalkTest (parse, fallbacks, bundled files, turns across sessions, back on a step, all heard, a tip added later, CookLines,
  the manifest and mirror), PaceBagsTest, KitchenFixWiringTest (`heard` saved), LibraryTest. Keyless: 2,227 tests, only
  PopPrivateTest fails (no secrets.properties). Afterdark (`-Psharpears.afterdark=true`): CookingVoiceTest (537 cooking lines
  without Liam: 90 bag, 447 bundled talk) and CoachRulesTest's "Liam narrates every grown-up line" (the 90 bag lines) fail until
  the export, scripts/cooking_gap.py and a render; until then those lines are shown, not said, with Liam on (2.27.2).

## 2.28.0 Liam varies what he says while you cook (2026-11-15, branch `cook-video`, versionCode 62)
- cook-talk (64939690): each step's tips and readiness questions rotate through its talk file (2 more tips, 1 more question per step; bundled in assets/cooking/talk/, library recipes' talk.json staged beside recipe.json), and the pace bags hold 15 lines, not 6. The rotation is kept per profile, so a step said in an earlier cook gets a different tip next time.
- The 2,972 new lines are recorded (scripts/liam_cooking_gap.sh, about 4.5 h on the 5080) and copied into app/src/afterdark/assets/coach/male_us/course/. cooking_gap.py: 6,382 cooking lines, 6,382 voiced, 0 missing.
- Tests: 2,269 JVM tests, 0 failed (2 skipped). Debug APK 334 MB. Not walked on an emulator or a phone; not pushed.

## 2.29.0 Liam re-recorded with the Qwen3 fine-tune (2026-11-16, branch `cook-video`, versionCode 63)
- Every Liam clip that was not an ElevenLabs original is re-recorded with Qwen3-TTS 1.7B fine-tuned on his ElevenLabs clips, delivery tags kept (D:\tts-liam\qwen_ft\tags-2; scripts in C:\dev\tools\tts-bakeoff\liam\qwen_ft: build_list, full_render, full_whisper, full_post, install). 7,221 lines (piano, the other subjects, cooking, 147 tone moments `_tNN`), 8 takes each at temperature 1.0, Whisper large-v3-turbo on every take, the pick nearest real Liam's pitch for the tag, a light EQ, his AP-BWE to 48 kHz, then coach_bank.convert at -20 LUFS (2.17's level; the Chatterbox course clips had been left at -23). Kept as they were: the 2,631 ElevenLabs course originals, the 157 bank moments, and 11 low-voice lines with no take Whisper passed after 8 more takes. The moments' `ms` in male_us/lines.json is updated (144 changed).
- Render about 15 h on the 5080 (the first run spilled the GPU cache into system RAM and slowed to 4x; full_render now empties it after each batch).
- Known: 35 cooking lines say "1 4 teaspoon" for 1/4 (the app's spoken text drops the fraction; every voice has it). Not fixed here.
- Tests: 2,269 JVM tests, 0 failed (2 skipped). Debug APK 347 MB. Not walked on an emulator or a phone; not pushed.

## cook-hosted: the built-in recipes' clips from the media host (2026-11-16, branch `cook-hosted` from cook-video 2.29.0; version not bumped)
- Roy: every video hosted, like the library's, so new step clips for the built-in recipes reach phones without a new APK. No mp4
  was ever in the APK (2.20.2 streamed them from `<base>cooking/<file>.mp4`); what shipped was the map, assets/cooking/clips.json
  (28 steps in 9 recipes). It is gone, with scripts/encode_clips.py (it wrote that map; its 28 steps are now `OLD` in the new script).
- The map on the host: `cooking/clips.json` = {"version": "<8 hex>", "clips": {"<recipe id>": {"<step index>":
  "cooking/clips/<id>/clip-<i>-<h>.mp4"}}}, <h> 8 hex of the source file's sha1 (a remade clip gets a new path: the step player's
  cache keys by URL and never asks again). engine/cooking/HostedClips.kt: `ClipManifest.parse` (an id that is not a built-in
  recipe, a step it lacks, a bad path, a value of the wrong type: that clip or recipe dropped, the rest kept; not JSON, no version,
  "clips" not an object: null, the kept copy stands; ids are checked against this app's recipes each time it is read) and
  `HostedClips` (the mirror at filesDir/media/cooking/clips.json through TrendingCache's file() and write(), never its refresh(),
  which would prune cooking/steps; `fetched`, `changed`). ui/cooking/Media.kt `ClipFeed`: the kept copy into `Recipes.clips` at
  once, then the host's (one fetch per app start, from Tonight or the first cook step; taken when it changed). `Recipes.clipUrl`
  is base + the map's path; StepPicture reads `ClipFeed.manifest` (and so does stepAspect), so a map that arrives while a step is
  open brings its clip in; the player and its cache are the library's (no second player). A step with no clip shows its photo.
- Staging: scripts/stage_builtin_clips.py (run by stage_library.py, which now imports its `encode` and `newer`; alone it stages the
  clips and the map but not UPLOAD.md): per built-in recipe (assets/cooking/<id>.json for the step counts), an approved pick
  `<picks>/<id>-<i>.mp4`, else the clip 2.29 played there from `<art>/video/<name>.mp4`; encoded as the library's; any other file
  under cooking/clips/ deleted. 2026-11-16 into D:\ai\sharp-ears-media: 98 steps in 20 recipes (73 picks, every one's step text
  checked against shots.json; 25 of the old 28), 38 MB; steak-pan-sauce-greens 0, 4 and 5 skipped (their clips are in
  art/video/rejected). UPLOAD.md has the line. dice-onion and mince-garlic are encoded once per recipe that uses them (13 copies).
- A new clip for a built-in step: approve it into D:\ai\sharp-ears-steps\picks as `<id>-<i>.mp4`, run `python
  scripts/stage_library.py`, upload cooking/clips.json and the new cooking/clips/<id>/clip-<i>-<h>.mp4; the next app start asks
  for the map, sees it changed, and the step streams its clip. A new built-in recipe (the skill lessons) is picked up by staging
  from its assets file; phones on an older APK ignore its id.
- Tests: HostedClipsTest (the staged map in test/resources/clips, unknown ids and steps, bad paths, bad manifests, the kept copy
  offline and after junk, a changed map taken, cooking/steps not pruned, a kept map read against newer recipes; with
  SHARP_EARS_MEDIA, every clip it names is staged), StepMediaTest (no clips.json and no mp4 under src; a built-in step with and
  without a clip), RecipeTest and CourseContentTest no longer skip clips.json.
- Open: upload D:\ai\sharp-ears-media\cooking\ (clips.json and cooking/clips/, 99 files); keep the old `<base>cooking/*.mp4`
  files for 2.29.0 and older. Until the upload, a build with this branch shows photos on every built-in step (2.29 showed 28
  clips). Library clips keep clip-<i>.mp4 names, so a remade library clip does not reach a phone that cached it. Not run on an
  emulator or a phone.

## cook-basics: eight more skills (2026-11-16, branch `cook-basics` from cook-video 2.29.0 dcb1737b; version and What's new not touched)
- Roy: more fundamentals a home cook builds on. Eight new skill lessons in assets/cooking (strict shape, "skill": true, serves 0), each with a
  talk file in assets/cooking/talk (2 more tips on every step, 1 more question on every step that asks one; validate_talk.py ok on all eight):
  season-to-taste "Seasoning to taste" (10 steps; one pot of unsalted stock, tasted as salt, lemon, oil and pepper go in), broth "A chicken
  broth" (11; bone-in thighs, the 74 C / 165 F check, seasoned to drink, chilled within two hours; says how it differs from stock),
  roux-white-sauce "A roux and a white sauce" (11; 30 g butter, 30 g flour, 300 ml milk), tomato-sauce "A tomato sauce" (11; one tin, garlic,
  20 minutes), caramelised-onions (10; about an hour, three timers), roast-vegetables "Roasting vegetables" (10; 220 C / 425 F, a hot tray, a
  single layer), pasta-water "Pasta and its water" (11; 200 g spaghetti, salt, the saved water, finished in the pan), mayonnaise "Mayonnaise
  and aioli" (12; the raw-egg caution is step 1's text, two days in the fridge at most, how to rescue a split sauce).
- Road order (Recipes.BUNDLED, skills now 16): knife-cuts, pan-heat, season-to-taste, eggs-three-ways, roast-vegetables, caramelised-onions,
  pan-sauce, tomato-sauce, roux-white-sauce, stock, broth, vinaigrette, mayonnaise, rice, pasta-water, searing. The old eight keep their order.
- Wired: Recipes.BUNDLED; CourseCooking TECHNIQUE_PHOTOS (the closest technique photo over each "what you need" scene; season-to-taste has none,
  so its recipe picture shows); PantryPicker `recipeArt` (a borrowed picture each); Kitchen.SKILLS chips (tomato-sauce, pasta-water,
  roux-white-sauce, caramelised-onions, roast-vegetables, mayonnaise; none for broth, which a dish pours in as it does stock, nor for
  season-to-taste, which every dish does; today shakshuka, bolognese, the curry and the spaghetti show Tomato sauce, the spaghetti and
  bolognese Pasta, the cod Roasting, the other dinners are unchanged); StepPhotos (each step borrows an existing photo, only host paths
  already uploaded or local drawables, so nothing new to upload; scripts/steps-map-basics.json is merged into art/steps/steps-map.json's map by
  scripts/step_photos.py, which regenerated the file with 8 lines more and nothing else changed); the spoken catalog (it reads Courses, so
  packs-spoken-keys.txt gained 61 lines). coach_cooking.json gained 84 rows (one per new step text, the coach's gentle line around it; two step
  texts already had rows) because CourseContentTest wants a row for every step.
- Written to the repo's rules: step text and tips have numbers as words (a temperature keeps its digits), no `!`, no long dash, none of next,
  done, finished, repeat, again, how long; chat at most 25 words, ask at most 15; checkIn 120 on a step over 300 s, else 0.
- Tests: BasicsTest (new: shape, a tip on every step, no digits or command words, talk files, road order, the safety lines, the chips),
  RecipeTest, CourseContentTest and SubjectTest counts 8 to 16, packs-spoken-keys.txt regenerated. Afterdark full suite: 2,274 tests, 3 failed:
  PopPrivateTest (no secrets.properties, expected) and the two that name the new lines as unrecorded, left failing on purpose:
  CookingVoiceTest "440 cooking lines have no narration of Liam's" (every new step, tip, question and what-you-need scene) and CoachRulesTest
  "Liam narrates every grown-up line; missing ... of 241". Keyless: AfterdarkWallTest, ExtrasDoorTest, BasicsTest, RecipeTest and
  CourseContentTest pass.
- Open: Liam's render of the 440 lines (CookingVoiceTest.exportTheLines with COOK_LINES_OUT, scripts/cooking_gap.py, the render, copy into
  male_us/course); the covers and step photos wanted (docs/ART-REQUESTS.md "cook-basics"); Kitchen chips are keywords, so a library dish that
  says "roast the" or "cooking water" carries them too; not walked on an emulator or a phone; not pushed.

## cook-play: wait moments, taste and rescue, yes chef (2026-11-16, branch `cook-play` from cook-video 2.29.0; version not bumped)
- Roy: make the cook-along more interactive and fun. Three features; the rules Android-free in engine/cooking/CookPlay.kt, the
  cards and the sheet in ui/cooking/PlayCards.kt, the wiring in CookSession.kt.
- Content: app/src/main/assets/cooking/play/play.json (the plain lines, shown and said by the normal voice; a subfolder so
  CourseContentTest and RecipeTest do not take it for a recipe), read strictly by `CookPlay.parse` ("cooking/play/play.json:
  <field>: <why>"), loaded once by `CookPlay.content` through Recipes.read, which never throws (missing or bad: no cards, no
  Help). Shape: {"wait": [quiz {id, kind, say, answers[2], answer 0|1, right, wrong} | tease {id, kind, say, answers[2],
  react[2]} | dare {id, kind, say, done}], "rescue": [{id, problem, fix[2]}], "taste": {salt, sharp, heat, nothing: [lines]},
  "yesChef": [lines]}. The coach's takes: app/src/afterdark/coach/coach_play.json, [{for, orig, coach}] (the course index
  shape, key worked out from orig; behind the wall because a yes chef line has a woman's and a man's take, `for` w and m,
  recorded <key>_w / <key>_m and picked by CoachGate.narrationOf). docs/cook-play-content.md is the writer's brief (24 quiz,
  24 tease, 12 dare, the 12 rescue ids, 4 lines per taste answer, 16 yes chef lines: 8 any, 8 with w and m takes). Now: 3 of
  each kind, 3 rescue, 1 per taste answer, 3 + 3 yes chef; 42 lines, 45 takes.
- 1, while we wait: CHATTY only; the step being cooked is timed and on screen, its own timer has 2 minutes or more, every
  running timer outlasts the card by 30 s (`LAST_MS + CARD_MS`), the voice quiet 4 s (counted from the later of its last word,
  the step's opening and the last command), no question, card, peek or sheet up; three a cook, one a timer (`waitDue`). Picked
  from a shuffle bag (Praise.bags "cook.wait", per profile, every moment before any repeats). The card: the question and two
  buttons (a dare's Done / Skip); by voice "first" / "second" or a word only that answer has ("true", "music", "done", "skip").
  Unanswered it leaves 25 s after the voice's last word, answered 6 s after the reply; a wait card leaves when any timer enters
  its last 30 s; moving on or a CHATTY question drops it; the quiet question waits for it to go.
- 2, taste and rescue: Help (a text button beside Repeat) or "help" (four words at most) opens "What's wrong?" (a sheet of the
  problems; a pick shows and says its fix, the two in turn per profile, "play.fix.<id>" in Prefs.praiseStore). A step whose
  text has taste / tasting, or season except with "pat" or "both sides" (raw food), gets the taste card after its line and tip,
  once per step, NORMAL and CHATTY: "Taste it. What does it need?" Salt / Something sharp / Heat / Nothing (by voice salt,
  sharp, lemon, vinegar, heat, chilli, pepper, nothing...), each answer's lines in turn ("play.taste.<key>"). 9 bundled steps.
- 3, voice (CookCommand): YES_CHEF ("yes chef", "yes, chef") is Next (the question's yes while one waits; Ready on the
  checklist); the 1st, 3rd, 5th... earn a yesChef line in place of the pace line (not QUIET), in turn ("play.chef"), passing
  over a line the coach has no take of for this player (the gendered pairs for "just my name"). WHATS_NEXT ("what's next")
  says the following step's text (recorded already) or "This is the last step. Nearly there." and shows it as a peek under
  the step for 12 s. HELP. PICK_1..4 only while a card waits: CookListener now takes a parse, the session passes the card's
  words (CookPlay.ears), so "first", "salt" or "done" in a step never count. The mic chip says the card's words.
- Saved state (2.22.1): card (PlayCard, Serializable), waits, waitedOn, tasted, chefs, peek, peekAt, rescueOpen, rescueId,
  rescueFix; the taste card is offered after `if (opened == at) return@LaunchedEffect`, so a recreate shows a card, says nothing.
  `voiceAt` is a clock local to the loop.
- Voice road: CookLines.play() (TASTE_ASK, LAST_STEP and every play.json line) is in CookLines.fixed(); exportTheLines marks
  them kind "play"; scripts/cooking_gap.py reads coach_play.json for their coach text, writes a gendered line as two gap rows
  with "for" and "file" (<key>_w, <key>_m), and never appends play rows to coach_cooking.json (src/main). Run here (export with
  no COOK_RECIPES, empty recipe and row folders): 1,310 lines, 42 without Liam (45 takes) in scripts/liam_cooking_gap.json.
  CoachRulesTest accepts a course file whose key is a play line. Until the render, with Liam on, these lines are shown, not said.
- Tests: CookPlayTest (13: the whole file, the writer's targets printed, strictness, a bad file, waitDue's every rule, a card's
  time, the new commands, a card's ears, every answer in the file sayable, the taste test on bundled steps, turns, praise every
  other time, CookLines), CookPlayWiringTest (3, the composable's rules by its source), CoachPlayRowsTest (3, afterdark: a take
  for every line, w and m only for yes chef, one known tag first, a word list against explicit words, gendered takes not in
  main). `-Psharpears.afterdark=true`: 2,288 JVM tests, only PopPrivateTest fails (no secrets.properties).
- Open: the writer fills play.json and coach_play.json, then the export and cooking_gap.py again, then Liam's render
  (liam_cooking_gap.sh; whether course_render.py names a row by its "file" for the w and m takes is not checked here, it lives
  outside the repo). Not walked on an emulator or a phone: the card's room under a stacked picture (140 dp, 188 for the taste
  card), the Help button's fit beside Repeat and Next on a narrow phone, the recogniser hearing "yes chef" and "what's next".
  The rescue sheet is tap only (no voice pick). The taste test is a word test (ponytail; a recipe field if wording misleads).

## cook-play content: the words (2026-11-16, branch `cook-play`)
- What: the content writer filled both files to the brief's targets. play.json: 24 quiz (12 with the right answer first, 12
  second), 24 tease, 12 dare, the 12 rescue ids with 2 fixes each, 4 lines per taste answer, 16 yes chef lines (8 for anyone,
  8 neutral lines with a woman's and a man's take). 226 spoken lines. coach_play.json: 234 rows (the 2 fixed lines, 224 'any'
  takes, 8 'w' and 8 'm' for the yes chef pairs); each take is one of the four tags and a space, then the line with flirt around it.
  The quiz reactions, fixes and taste lines keep their instruction word for word; a tease, dare or praise line is rewritten freely.
- Rules kept: plain lines 6 to 28 words (a yes chef line 2 to 8, as the brief says), numbers as words ("seventy four degrees
  Celsius, one sixty five Fahrenheit"), no command word anywhere (next, done, finished, repeat, again, help, how long, yes
  chef), no "first" or "second" in an answer label (they are the card's own pick words), spelling as the recipes ("flavour",
  "chilli", "cornflour"). No line repeats any string in the bundled cooking assets or the afterdark coach rows.
- Voice road: cooking_gap.py re-run (export with no COOK_RECIPES, empty recipe and row folders): 1,494 lines, 226 without Liam
  (234 takes) in scripts/liam_cooking_gap.json. CookingVoiceTest passes with it. 8 + 8 gendered rows carry "for" and "file".
- Tests: CookPlayTest and CoachPlayRowsTest green; full suite with `-Psharpears.afterdark=true`: 2,288 tests, only PopPrivateTest
  fails (no secrets.properties).
- Open: a human read of the coach takes before the render (the word list only catches the obvious); the gendered pet names in the
  w and m takes (w: good girl, gorgeous, sweetheart, darling, beautiful, my girl, pretty girl, clever girl; m: good boy, handsome,
  my man, sir, gorgeous man, my boy, tough guy, clever boy; one each, after the review gate) follow the precedent of the run lines in
  male_us/lines.json; whether course_render.py honours "file" for the w and m rows; none of it is rendered, so with the coach on
  these lines show on screen and are not said until Liam's render.

## cook-notes: voice notes after dinner (2026-11-16, branch `cook-notes` from cook-video 2.29.0; version not bumped)
- Roy: finishing a cook earns the next voice note from the coach, and they collect in the Cookbook. 2.24's machinery reused
  (CoachHost.Note, playNote, the card); no second player.
- Content: `src/afterdark/assets/coach/cook_notes.json`, [{key, trigger, for, caption}] (for = any, or a w row and an m row
  sharing the key; never all three, the course folder's rule); trigger "seq" (given in file order) or one of
  `CookNotes.MILESTONES` (first-cook, cook-3, cook-5, cook-10, cook-20, first-dessert, first-date-night, first-skill,
  three-in-a-week, cooked-again, five-stars). key = SpokenCatalog.key(the any caption, or the w one). Read strictly by
  `CookNotes.parse` (CoachRules.kt); a bad file logs `coach: cook_notes.json: ...` and gives no notes. The recording list is
  `scripts/liam_cook_notes.json`, [{key, for, orig, coach}], coach = one tag + " " + caption. Recordings go where 2.24's do:
  `coach/<voice>/course/<key>.ogg` or `<key>_w.ogg` / `<key>_m.ogg` (CoachGate.narrationOf, packs first). The file now holds all
  41 notes (30 seq, 3 of them with w and m versions, and the 11 milestones, all for anyone); the writer's guide is docs/cook-notes-content.md.
- The log (src/main, every build, neutral): engine/cooking/Cookbook.kt `Cooked` {at, recipe, day, category, shelves, rating}
  under "cooks" in the kitchen file (500 newest), written by CookFinish when it opens (`cookAt` = rememberSaveable time, so a
  recreate is the same cook; `cooked()` is a no-op for a time already logged); Save to Cookbook also `rate(cookAt, stars)`.
  Before the first logged cook, the Cookbook's plates stand in (no shelves: a ponytail). `Cookbook.extra/setExtra` keep the
  door's strings under "extra:<key>" in the same file, so backup, import and profile deletion carry them.
- Earning (afterdark, `CookNoteBook`, Android-free): `earn(at, notes, recorded)` once a cook (HEARD = the last cook time heard;
  the same cook asked again gives the same note, an older one nothing). `CookNotes.met(history)` is about the cook just
  finished: count exactly 1/3/5/10/20, its kind or shelf for the first time, three or more in its ISO week, a dish logged
  before, the cook before it saved with 5 stars (stars come after the finish screen, so heard one cook late). Met milestones
  join DUE (kept in MILESTONES order behind older ones) only while their note is recorded in the voice; one note a cook: the
  first due, else the next unearned seq note recorded. A milestone met while the coach was off, or not recorded, is never
  heard later. Stored: extra:cookNotes [{key, at, day}] newest first, extra:cookNotesDue, extra:cookNotesHeard.
- The gate: CoachHost.cookNote asks `narratesCooking()` first (a grown-up, a voice with the kitchen recorded, Plain look off,
  not hushed by Only with headphones); `recorded` = narration(key) != null (the player's w/m file, else the any one), so a
  "Just use my name" player skips w/m notes (they stay unearned). The composables also check CoachGate.offered and LocalPlain.
- Screens: CookFinish shows `Extras.CookNote(kitchen, cookAt)` at the top (CoachUi.CookNoteCard, 2.24's card, NoteCard now
  shared): "<voice name> left you a voice note", play / stop, the words once it plays; it stays through the share step.
  LessonScreen passes `cooking` to `Extras.VoiceNote`: a dish's lesson finish shows no 2.24 note while the voice has a cook note
  recorded (`CoachHost.cookNotesHere`). CookbookTab: `Extras.CookNotes(kitchen)` after the plates (a full-span grid item) or
  under the empty state's button: "Voice notes", each earned note the voice has recorded, newest first, title =
  `CookNotes.title` (the first words to the first pause after three, six words at most then "..."), the day, play / stop, the
  words once played; then "Cook once more to hear the next one." (none earned yet: "Finish a dish to hear the first one.")
  when another cook would give one. Locked notes' words never show. With Only with headphones on and none in, the list stays,
  without play buttons, and says "Put your headphones in to listen." No recording in the voice: no section.
- noafterdark: `CookNote`, `CookNotes` and `VoiceNote(cooking)` do nothing (AfterdarkWallTest: same calls, no word of it).
  AfterdarkWallTest also checks no cook note caption is in src/main.
- Tests: CookNotesTest (afterdark, 14: the file against the recording list, keys, collisions with notes.json /
  coach_cooking.json / coach_pace.json, the strict parser, titles, sequence order, milestones first, several at once, each
  milestone's rule, once only, the gate, persistence, wiring; `theWritersFileIsComplete` runs now the 41 are in), CookbookTest (the log, rate, the plates standing in, extra), CoachRulesTest (cook_notes.json at the top, course
  files may be cook note keys), AfterdarkWallTest.
- Open: Liam's recordings of the 41 notes (44 rows in scripts/liam_cook_notes.json) (course_render.py does not read "for": flatten
  to key_w / key_m first); until recorded, no card and no section with Liam. Not walked on an emulator or a phone. The card
  sits above the coach's finish line and adds about 70 dp, so on a short screen Save may need a scroll. What's new not written.

## 2.30.0 cook-fun: hosted clips, eight basics, play while you cook, voice notes (2026-11-16, branch `cook-fun` from cook-video 2.29.0 dcb1737b, versionCode 64)
- Roy: every video hosted like the library's, more basics to teach (pan sauces, stock, broth and the like), and a more
  interactive, fun kitchen, where the niche is the coach's flirting. Four branches, each described in its own section above,
  merged in this order with merge commits: cook-hosted (5e5144f1), cook-basics (990068f3), cook-play (d940d880), cook-notes
  (1014c432). Not pushed; main and cook-video untouched.
- What each does and where it lives:
  - cook-hosted: the built-in recipes' step clips come from `<base>cooking/clips.json` and `cooking/clips/<id>/clip-<i>-<h>.mp4`
    (engine/cooking/HostedClips.kt, ui/cooking/Media.kt ClipFeed, StepClip.kt; staged by scripts/stage_builtin_clips.py, run by
    stage_library.py). assets/cooking/clips.json and scripts/encode_clips.py are gone.
  - cook-basics: eight skill lessons in assets/cooking (+ talk files), the road now 16 skills (Recipes.BUNDLED), 84 coach rows.
  - cook-play: CHATTY wait moments (a quiz, a tease or a dare on a card in a long timer's dead time), the taste card (NORMAL and
    CHATTY), Help's rescue sheet, "yes chef" and "what's next" (engine/cooking/CookPlay.kt, ui/cooking/PlayCards.kt, CookSession;
    words in assets/cooking/play/play.json, the coach's takes in src/afterdark/coach/coach_play.json).
  - cook-notes: every finished cook is logged (Cookbook "cooks"); the afterdark door gives one voice note a cook on the finish
    screen and lists the earned ones under "Voice notes" in the Cookbook (src/afterdark/assets/coach/cook_notes.json, CoachRules
    CookNoteBook, CoachUi CookNoteCard / CookNotesSection).
- Conflicts: only CLAUDE.md (every branch appended its section at the end: all kept, in merge order) and CoachRulesTest's
  course-file check, where cook-play added "a play line" and cook-notes "a cook note" to the same assert (now the union: a
  catalog line, a voice note, a cook note, a library step or a play line). CookSession.kt, CookFinish.kt and CookLines.kt merged
  without conflict (cook-play owns CookSession and CookLines, cook-notes CookFinish); the count tests (RecipeTest,
  CourseContentTest) merged clean with cook-basics' 16 skills and cook-hosted's clips.json removal side by side.
- Made to work together (cook-fun's own commit):
  - Taste card in the new lessons: the word rule put it on 8 steps in a row of Seasoning to taste, each of which already says what
    to add, on the tomato sauce's "if it tastes sharp, add sugar" (the card offers lemon) and on pasta's "Taste a strand" (a
    doneness check, like the risotto's "Taste a grain"). Now `CookStep.taste` (a bundled step's optional "taste": true / false;
    Recipes.parse rejects it in a remote recipe.json, which installed older apps read strictly) wins over the words, and the words
    skip "taste a strand / grain / noodle / bean / lentil / piece". CookPlay.asksToTaste(step). Seasoning to taste has the card on
    steps 2 and 8 (before the first pinch, and "ask what it needs"); broth 10, white sauce 8, onions 9, roasting 9, pasta 11,
    mayonnaise 7 and 10; tomato sauce none. 17 bundled steps have it (26 before).
  - Rescue in the mayonnaise lesson: Sauce split's second fix said cream only; it is now "Pull it off the heat and whisk hard.
    Still split? Whisk it slowly into a fresh yolk or some cream in a clean bowl." (play.json and its coach take; the lesson's own
    fix is a fresh yolk).
  - Nothing over a voice note: CoachHost.playNote makes the coach busy (no line of its own starts) and sets Voice.extraTalking
    for the note's length; CookSession holds a due timer line while extraTalking is true (a timer ending on the finish screen
    waits for the note, then is said). Before, a timer line could start over a note playing.
  - Wait moments and Help need nothing per lesson: the new lessons' long timers (broth's 40 minutes, the onions' three, roasting's
    two, tomato sauce, white sauce, pasta) get wait moments in CHATTY. Chatty's line on the recipe page now names the quiz and dare.
  - Hosted clips for the new lessons: they are built-ins, so the map takes their steps (HostedClipsTest
    theBasicsLessonsTakeTheirClipsFromTheMap) and staging reads them from their assets files. A dry run of
    stage_builtin_clips.plan on this branch gives the same 98 steps in 20 recipes as the staged map (version 3db11248, identical):
    no pick exists yet for any of the eight lessons, so they show their step photos until clips are approved into
    D:\ai\sharp-ears-steps\picks as `<id>-<i>.mp4` and staged.
  - A voice note is earned by a finished skill lesson too: CookFinish is every cook's finish (a skill's category is "skill", so
    first-skill counts it), and its lesson finish skips 2.24's note when the kitchen's notes are recorded, as for a dinner.
- The recording list (nothing rendered): CookingVoiceTest.exportTheLines with COOK_LINES_OUT and
  COOK_RECIPES=`D:\ai\sharp-ears-media\recipes;C:\Users\roy_y\OneDrive\Desktop\Claude Code\trending\2026-W45`, then
  `python scripts/cooking_gap.py <export>` (default coach-row folders). The export now also lists the cooking road's own lesson
  lines (kind "lesson": a reading step's whole text and "Next: the lesson <title>"), which CoachRulesTest wants and CookLines
  lacked (15 for the new lessons). cooking_gap.py now also lists the voice notes (kind "note", from scripts/liam_cook_notes.json)
  in the same rows, and never appends them to coach_cooking.json. scripts/liam_cooking_gap.json: 722 lines, 733 rows:
  - basics 455 lines, 455 rows: 84 step, 258 chat, 83 ask, 15 what you need, 15 lesson (the 371 not already rows of
    coach_cooking.json were appended there, the clean register "[warmly]" / "[low voice]" + the plain words; the 84 step rows
    are cook-basics' flirty ones);
  - play 226 lines, 234 rows: 218 "any", 8 "w" + 8 "m" (the paired yes chef praise, `{"for", "file": "<key>_w|_m"}`);
  - voice notes 41, 44 rows: 38 "any", 3 "w" + 3 "m".
  Render warning: tts-bakeoff/voices/course_render.py ignores "for" and "file" and names a take `<key>` or, when the coach text has
  good girl / my girl / there she is, `<key>_w` plus a for_man `<key>_m`. On these rows it would write the "m" yes chef and note
  takes as `<key>.ogg`, and both takes of the pairs with other pet names (gorgeous / handsome, sweetheart / my man...) as
  `<key>.ogg`. Render the gendered rows by their "file".
- Version 2.30.0 (64); What's new in the afterdark door's map (Extras.WHATS_NEW, as 2.26 to 2.27.2): the eight skills; Chatty's
  quiz or dare, Help and yes chef; Liam's voice note after a dish, kept in the Cookbook.
- Tests: afterdark (`-Psharpears.afterdark=true --max-workers=6 testDebugUnitTest`) 2,319, 2 failed: PopPrivateTest (no
  secrets.properties in the worktree, expected) and CoachRulesTest.theCourseFilesAreTheCatalogsGrownUpLines, "missing ... of 241
  (241 of them in scripts/liam_cooking_gap.json, not yet recorded; not listed: [])" (the message now says how many wait in the
  render list). CookingVoiceTest passes (681 bundled cooking lines without Liam, every one in the list). Keyless
  (`-Psharpears.afterdark=false`) 2,259, 1 failed: PopPrivateTest. New: CookPlayTest theBasicsAskToTasteWhereTheCardHelps and
  onlyABundledStepSaysTaste, HostedClipsTest theBasicsLessonsTakeTheirClipsFromTheMap, CoachWiringTest aVoiceNoteIsNotTalkedOver;
  CookPlayWiringTest updated. Merged baseline before the fixes: 2,315 (2,269 + 6 + 5 + 19 + 16).
- Open: Liam's render of the 733 rows, then copy into male_us/course and re-run the export and cooking_gap.py (until then, with
  the coach on, these lines are shown, not said, and no voice note card or Cookbook section appears); upload
  D:\ai\sharp-ears-media\cooking\ (clips.json and cooking/clips/, 99 files; keep the old flat cooking/*.mp4 for 2.29.0 and
  older; until then every built-in step shows its photo); clips for the eight lessons; their covers and step photos
  (docs/ART-REQUESTS.md "cook-basics"); Roy's read of the flirt (the 16 gendered yes chef takes, the notes the review named, the
  flirt tails on safety lines, the 84 basics coach rows in src/main); never walked on an emulator or a phone (the cards' room,
  Help beside Repeat and Next on a narrow phone, "yes chef" and "what's next" through Android's recogniser, the note card's
  70 dp above Save); not pushed.

## heat-dial: Sweet, Flirty or Spicy (2026-11-17, branch `cook-heat` from cook-fun 2.30.0 80c1e53f; version and What's new not touched)
- Roy: the cook (any grown-up with the coach on) chooses how forward the coach is. Engine, setting and content format here;
  the writer follows with docs/heat-content.md (what to write, where, how many).
- Heat, as a plain number (engine/praise/Heat.kt, src/main, neutral): 1 sweet (warm, kind, no innuendo), 2 flirty (a line's
  heat when nothing says, today's tone), 3 spicy (bolder innuendo and wanting, never explicit). `Heat.allowed`: Sweet 1, Flirty 1
  and 2, Spicy 2 and 3; `Heat.levels`: the allowed heats a bag has, else the nearest it has (never silent). `Heat.bag`: a heat-2
  line rotates in the bag's own key (the history from before the dial still counts), 1s in "<bag>.h1", 3s in "<bag>.h3".
- The draw (`PraiseBags.heated(key, pool, dial, heatOf)`): no dial, `next` exactly as before; one heat, its bag; Sweet and
  Flirty across their heats as one round (a heat picked by its unheard count, all heats' rounds restarted together, so no line
  twice before all came); Spicy picks a 3 `Heat.REACH` (2) times as readily per unheard line and each heat restarts on its own,
  so the 3s come round more often than chance. Rounds are per heat, per profile (Prefs.praiseStore), so a change of dial or a
  restart loses nothing. Random is drawn for the heat only when the bag has two, so today's seeded picks are unchanged.
- Bag lines (the dial picks among them): the praise moments of coach/<voice>/lines.json (CoachBrain.pick, its new `dial`,
  `heats`), the 10 PaceBag bags plus the lines play.json adds to them, the wait moments and a tease's several reactions, the
  yes chef praise (now a shuffle bag "cook.chef", no longer CookPlay.turn "play.chef"), and the voice notes of both sets
  (VoiceNotes.pick: in order, passing over the heats the dial does not draw and the notes not recorded, the count to store in
  Note.after; CookNotes.pick: the sequence passes over, a skipped note stays unearned; a milestone is its one note whatever its
  heat). In the kitchen: ui/cooking/Heated.kt `Heated.next` (CookSession, RecipePage): no `Extras.dial()`, the bag as before;
  with one, only lines the coach has recorded for this player (`voiced`, moved here from CookSession; none recorded: all), heat =
  play.json's, else `Extras.heat(line or id)`, else `Extras.heat(words said)`, else 2.
- Fixed lines (said as they come: steps, tips, questions, rescue fixes, taste lines, every subject's lesson lines): no heat, but
  `CoachGate.narrationOf(key, forWho, files, heat)` plays `<key>_s.ogg` at Sweet ("[warmly] " + the plain words) and
  `<key>_h.ogg` at Spicy when the voice has it, else the ordinary one (VoicePacks.narration passes it; CoachHost.course asks at
  `heatDial()`). CoachRulesTest's course check allows `_s` and `_h` beside a line's own takes, never alone.
- The heat of existing bag lines is data: src/afterdark/assets/coach/heat.json, {"<line id or SpokenCatalog key>": 1 | 2 | 3}
  (`HeatMap.parse`, strict; a line not listed is 2; a bank line by its id, one entry for every voice; a wait moment by its id;
  a pace, yes chef or note line by its key). New lines carry "heat" where they are written: lines.json rows (CoachBank.parse),
  play.json (a wait moment's "heat"; a yesChef, react or bags line may be {"say", "heat"}; a tease's react[i] may be a list,
  WaitMoment.reacts; new top-level "bags": {"<PaceBag key>": [lines]}; PlayContent.heat by id and line, .bags, .bagLines()),
  cook_notes.json and notes.json rows ("heat", both versions of a note alike). Unknown heat, bag or field fails, named.
- The setting (CoachUi `HeatChoice`): "Heat", Sweet "Warm and kind. No innuendo." / Flirty "Playful teasing and a little
  innuendo." / Spicy "Bolder innuendo and more wanting. Never explicit." In Settings > Playing > Coach voice under "How should
  your coach talk to you?" as radio rows with the line under each; on the recipe page under "While you cook" as chips with the
  chosen one's line (`Extras.HeatPart()` -> `CoachHeatPart`: CoachGate.offered, Plain look off, a voice chosen). Stored as
  Prefs.extraString `coachHeat` = sweet / flirty / spicy (CoachGate.HEAT_KEY, heatOf, heatWord; Flirty when never set), read at
  every line, so a change takes effect at the next one. `CoachHost.dial()` (Extras.dial) is null unless CoachGate.narrates and
  Only with headphones does not hush, so a kid, Off and the Plain look never feel it. The noafterdark door: dial() and heat()
  null, HeatPart() nothing (ExtrasDoorTest). No analytics property.
- Content samples (3 of each new kind): heat.json (comeback_t04 1, "Everything alright over there?" 1, run_03 3); play.json:
  3 spicy tease reactions (music, apron, taster), 3 wait moments with a heat (quiz-lid-boil 1, dare-spices-away 1, tease-dance
  3), 3 yes chef lines with heat 3 (one with a woman's and a man's take), 3 bag lines (pace.on_time 3, pace.check_in 1,
  dinner.done 3, its plain words kept plain: "Dinner looks wonderful. You made all of that."), with 18 takes in coach_play.json; cook_notes.json 3 seq notes with heat 3 (+ liam_cook_notes.json);
  scripts/liam_heat_moments.json (new: new praise moment lines {id <moment>_hNN[_w|_m], moment, for, heat, caption, coach}, 3);
  src/afterdark/coach/coach_spicy.json (new: spicy takes of fixed lines {orig, coach}, 3: two rescue fixes, one taste line).
- Recording list: CookingVoiceTest.exportTheLines now marks "bag" (PaceBag and play.json bags), "play" (wait moments,
  reactions, yes chef) and "play fixed" (fixes, taste lines, TASTE_ASK, LAST_STEP), and exports every other subject's grown-up
  catalog lines as "course". scripts/cooking_gap.py adds {key, orig, coach: "[warmly] " + orig, file: <key>_s} for every fixed
  line whose take is more than one tag and the plain words (the recorded words first: the ElevenLabs index and the 2.29 render
  list D:\tts-liam\qwen_full\lines.json, read only; else the coach rows), and {key, orig, coach, file: <key>_h} for each
  coach_spicy.json row; neither goes into coach_cooking.json. Run (COOK_RECIPES = the media host's recipes and Trending W45):
  10,303 lines, scripts/liam_cooking_gap.json 5,716 rows: the 733 of 2.30.0 unchanged, 21 for the samples, 4,959 _s rows
  (cooking 1,813: step 1,459, chat 179, ask 69, play fixed 42, lesson 32, needs 24, fixed 6, how long 2; other subjects 3,146,
  every one of them, since their takes all add flirt), 3 _h rows. 981 of the _s rows have digits in the plain words (the
  lines' own: "You need 1 carrot, 1 onion...", "220 degrees Celsius"); the render reads them as written, as it did the takes.
- Tests: HeatTest (7, src/test: the dials, the fallback, a content heat, no dial as before, Sweet and Flirty rounds, Spicy's
  reach, rotation across dial changes and restarts), PlayHeatTest (3: the format, unknown heat / bag / field, the samples),
  HeatDialTest (9, afterdark: the setting, _s / _h and their fallback, heat.json strict and bag lines only, the bank at each
  dial, both note sets, the gate by source, the recording list's _s and _h rows, the moment lines' list, the writer's targets
  printed and HEAT_LINES_OUT's sheet), ExtrasDoorTest (keyless: no dial), CoachRulesTest (heat.json at the top, _s / _h
  beside), CookPlayWiringTest and KitchenFixWiringTest (Heated.next), CookNotesTest (one call's lambda in parentheses).
  `-Psharpears.afterdark=true` full suite: 2,338 tests, 2 failed, the expected two: PopPrivateTest (no secrets.properties) and
  CoachRulesTest.theCourseFilesAreTheCatalogsGrownUpLines (241 missing, all 241 in scripts/liam_cooking_gap.json). Keyless
  (`-Psharpears.afterdark=false`): 2,269, only PopPrivateTest; `assembleDebug` keyless ran checkNoAfterdarkDebug: no coach
  asset, class or caption (302 captions checked). 2.30.0 had 2,319 and 2,259.
- Open: the writer (docs/heat-content.md: 590 existing bag lines to rate, then 4 sweet lines per moment and bag, about 60 + 40
  + 12 + 24 + 12 spicy lines, 29 spicy takes); Liam's render of the 4,959 _s and the _h rows (GPU; course_render.py ignores
  "file", render by it), then copy into male_us/course; the new praise moment lines' post-render append to lines.json with
  "heat" (coach_tones.py's way, not written); coach_bank.py's course step deletes any .ogg not in its indexes (as before, it would
  take the cooking and _s / _h files too). Not walked on an emulator or a phone: the Heat rows in Settings, the chips on the
  recipe page (three chips beside each other on a narrow phone), how Spicy sounds. The 2.24 notes.json gets no new rows (its
  30 are counted by CoachRulesTest); if it has fewer than 4 sweet notes once rated, Sweet plays its nearest.

## heat-content: the writer's pass on the heat dial (2026-11-17, branch `cook-heat`, after the engine's 1e01f7ae; version and What's new not touched)
- Roy's brief: docs/heat-content.md. Content only, no engine change. Rated every existing bag line, wrote the sweet lines the
  bags lacked, the spicy lines the brief counts out, and the spicy takes of fixed lines. Nothing recorded or rendered.
- (a) heat.json: 372 entries (from 3): 362 at heat 1, 10 at heat 3, every other bag line stays 2. The rule is what the take
  says. 1 = warm or kind, nothing added that flirts (no "Mm", "for me", "just like that", "all night", "I like that", pet name,
  [seductive] tag or wink). 2 = it flirts. 3 = the boldest kind, already wanting ("That touch... yeah", "you know exactly how
  to please me", "it does something to me", "I'd happily be that spoon"). A w or m twin takes its other twin's heat. The 8 yes
  chef lines with a woman's and a man's take ("good girl", "gorgeous", "handsome") are 2, never 1. Quizzes and dares are 1
  unless tagged [seductive] or they say "for me", "be ready for me", "attractive" (those stay 2). All 25 teases stay 2 (their
  reactions flirt), so Sweet gets quizzes and dares only. A single-line reaction answer was rated too, so a spicy line beside
  it is picked at Spicy and the old one at Flirty. Counts now (738 bag lines): heat 1 368, heat 2 271, heat 3 99. Praise
  moments 186 / 115 / 3, pace and kitchen bags 113 / 38 / 40, wait moments 23 / 39 / 1, tease reactions 21 / 29 / 25, yes chef
  9 / 13 / 8, after-lesson notes 10 / 16 / 4, kitchen notes 6 / 21 / 18. `HeatDialTest.theWritersTargets`: no bag is short of 4
  sweet lines for anyone.
- (b) Sweet: only the yes chef bag was short (3). Six new heat-1 lines in play.json "yesChef" ("Lovely. You sound calm and sure
  of this."), their take "[warmly] " + the words, 6 to 8 words each, none a command word.
- (c) Spicy, all heat 3. 66 new praise rows in scripts/liam_heat_moments.json (69 with the 3 samples: step_passed 9, run 9,
  recovery 7, stars3 6, steady 6, finish 6, mistake 5, halfway 5, hard_passed 5, start 5, run5 3, run10 3; 60 lines, 9 of them
  a woman's and a man's pair, which is two rows). 38 pace and kitchen lines in play.json "bags" (4 spicy in each of the 10
  bags with the samples; the plain words stay plain, the takes are in coach_play.json). 8 yes chef lines (4 for anyone, 4
  neutral with a woman's and a man's take, samples included). 22 spicy tease reactions (a list beside the answer's own line;
  25 of 25 teases have one now). 12 after-dinner notes in cook_notes.json and liam_cook_notes.json (keys from the captions).
- (d) 26 new rows in coach_spicy.json (29 with the samples): the taste card's question, 10 rescue first fixes, 15 taste lines.
  Each keeps its plain words whole and in order, the heat around them.
- Recording list rerun the 2.30.0 way (COOK_RECIPES = the media host's recipes and Trending W45): scripts/liam_cooking_gap.json
  5,716 to 5,828 rows: 80 "any" takes (68 bag, play and reaction lines, 12 notes), 6 yes chef w and m takes, 26 _h rows.
- Not checked: a human read of the new lines (Roy's read of the takes before the render is the real check; the word list
  catches the obvious, not the sly); how Spicy sounds. The praise moment rows still need their post-render append to
  lines.json with "heat" (not written). At Spicy a moment with no heat 2 or 3 line plays its nearest heat: nudge, hard,
  comeback, stars2, streak, goodnight, run20 and run40 have 2s but no 3, focus5 to focus30 have one or two 2s. A sweet tease
  would need a heat-1 reaction in each answer's list; none was written.

## cook-two: cooking for two (2026-11-17, branch `cook-heat`, after heat-content 3dee383d; version and What's new not touched)
- Roy: a date-night mode where the coach cooks with a couple and hands the work back and forth. Engine, UI and content format
  here, 3 samples of every kind; the writer follows with docs/cook-two-content.md.
- The switch: the recipe page's "Cooking together" (under "While you cook", before the Heat chips), a Switch with "You and
  your date take the steps in turn. Tap whose turn it is to swap a step." KitchenStore.together, the profile's kitchen file
  ("together" = "on", absent when off; off by default), so backup, import and deleting the profile carry it. No second
  profile: the second cook is "your date" on screen and in speech, never a gendered word (the parser and CookTwoCoachTest).
- Turns (engine/cooking/CookTwo.kt, Android-free): `whose(step, swapped)` alternates from you on the first step; a step in
  `swapped` goes to the other, the rest keep theirs (`swap` toggles one). The session reads `together` once as it opens
  (rememberSaveable). On the step: `TurnChip` above the buttons ("Your turn" / "Your date's turn", "Tap to swap"; a timer's
  step shown gives whose without the tap), its room in CookStepLayout's `extra` (TURN_ROOM 44 dp). Voice: CookCommand.SWAP
  ("swap", four words at most like help: "swap the trays round" is not one), ignored in PREP and when not together; the mic
  chip says "Say next, swap, repeat". SWAP sits before PICK_1 (CookCommand.pick counts from it).
- Handoffs: `handoffAt(at, swapped, handed, talk)` at the step's opening, after the 2.22.1 recreate guard and before the
  step's own line: the step's cook when it differs from the step before's; never on the first step (the start line greets the
  pair), never at QUIET, never for a step in `handed`. A swap is a change of turn: `handoffOnSwap` says the new cook's line,
  queued (the step's words are not cut), unless the step was handed over already. The line: `Heated.next("cook.two.you" |
  "cook.two.date", play.two.toYou | toDate)`, so at the coach's dial.
- The checklist (`Prep`, together): two halves under "You" and "Your date" headings, items taken in turn (`halves`: even
  places yours, odd your date's); ticking keeps each item's place in `ticked`, as before.
- Wait moments: together, `CookTwo.waits(play, true)` (play.two.wait) in their own bag "cook.wait.two"; the solo ones are not
  drawn while it is on, nor the pair's while it is off. Same CookPlay.waitDue, same three a cook and one a timer, the same card,
  ears and reactions (PlayContent.wait finds an id in either set).
- Start and finish: `greetTwo()` once a session (saved `greeted`), as it opens: before PREP_LINE, or before CHAT_START and the
  first step for a dish with no checklist; not QUIET. A dinner's finish together takes `Heated.next("cook.two.finish",
  play.two.finish)` in place of DINNER_DONE (a non-dinner keeps its stars line, 2.22.1 K-09).
- The Cookbook mark: CookbookEntry.together and Cooked.together, written as `"together": true` only when true (an older entry,
  or one cooked alone, is stored and read as before; anything but true reads false); CookFinish takes `together`, logs and
  saves it; the plates standing in for an empty log keep it. KitchenCookbook's Plate shows a small "Cooked together" label
  (COOKED_TOGETHER) under the stars.
- The milestone (afterdark): CookNotes.MILESTONES gains "first-dinner-together", first in the list (so a first cook done
  together hears it and first-cook waits for the next cook), met by the first cook with together on whose category is dinner.
  Its note in cook_notes.json (for anyone, heat 1, key 01c4aa2502f75dba) and liam_cook_notes.json; docs/cook-notes-content.md
  lists it (12 milestones).
- Content format, play.json's new optional "two" (CookPlay.parse, strict, `TwoContent`): {"toYou": [line], "toDate": [line],
  "wait": [wait moment], "start": [line], "finish": [line]}, a line ALWAYS {"say", "heat": 1|2|3} (a bare string or a missing
  heat fails, naming the field), a wait moment the solo shape (quiz, tease or dare) with a required "heat"; ids unique across
  both sets; every list non-empty; no line repeats any line of the file; no line says he, she, him, her, his, hers, man, woman,
  guy, lady, husband, wife, boyfriend, girlfriend, sir, madam... (fails naming "two"). The lines are bag lines
  (PlayContent.bagLines, kind "play" in the export, no _s take) and in CookLines.play(), so the recording road is the
  existing one: coach takes in coach_play.json ("any" only; CoachPlayRowsTest), the export, scripts/cooking_gap.py.
  lineProblem now refuses "swap" in any spoken line, however long (docs updated: cook-play-content.md, heat-content.md).
- Samples: toYou 3, toDate 3, 3 questions (tease: two-first-dish, two-who-tastes, two-music), 3 dares (two-water,
  two-blind-taste, two-compliment), start 3, finish 3, one of each heat in every kind; 27 takes in coach_play.json; the
  milestone note. Recording list rerun (COOK_RECIPES = the media host's recipes and Trending W45): scripts/liam_cooking_gap.json
  5,828 to 5,856 rows, the 27 play takes and the note, nothing else changed.
- ponytail (CookTwo.kt): steps alternate, one cook a step. True side-by-side jobs (one chops while the other heats the pan) need
  each recipe written for two (which jobs run at once, who holds the knife), so they are not built; a recipe field if Roy wants them.
- Tests: CookTwoTest (8: the section whole, the writer's targets printed, strictness, turns and swap, the handoff rules, the
  pair's set drawn and the solo never, the halves, the swap command), CookTwoWiringTest (3: saved state and the recreate guard,
  chip / swap / halves / set, finish and Cookbook wiring), CookbookTest.aDishCookedTogetherKeepsItsMark, CookTwoCoachTest
  (afterdark, 2: the takes for anyone with no gender or command word, the milestone). Changed to match, not loosened:
  KitchenFixWiringTest (K-09's finish string), HeatDialTest (the wait draw's string, the two bags in the writer's sheet),
  CookNotesTest (12 milestones, CookFinish's Cooked call).
- Open: the writer (docs/cook-two-content.md: 20 + 20 handoffs, 12 questions, 12 dares, 10 start, 10 finish lines, at least 4
  sweet in each kind; HeatDialTest's sheet now lists the two bags short of sweet lines); Liam's render of the 28 rows. Not walked on
  an emulator or a phone: the switch, the chip above the buttons (44 dp more under a stacked picture), the two-half checklist,
  "swap" through Android's recogniser. A library recipe's chat "Swap the trays and turn them round" is spoken (the mic waits while
  the voice talks, and it is longer than four words, so it is no command). The handoff after a swap is queued behind whatever the
  voice is saying, so it can come a few seconds late.

## cook-two content: the writer's lines (2026-11-17, branch `cook-heat`, after 581ba45a; version and What's new not touched)

- docs/cook-two-content.md's targets are met: play.json "two" now holds toYou 20 and toDate 20 (heat 1 / 2 / 3: 5 / 10 / 5 each),
  12 questions (teases, 3 / 6 / 3) each with its two reactions, 12 dares (3 / 6 / 3) each with its reply to Done, start 10 and
  finish 10 (4 / 4 / 2 each). Sweet is never under 4 in any kind. The three samples of each kind were kept.
- Every plain line is a bag line with its heat; 93 new rows in coach_play.json, all "for": "any", one tag, the plain words kept whole
  and in order, the flirt added before or after them (heat 1 warm and calm, 2 playful, 3 seductive and close, never explicit).
  The takes name no one's gender (your date, the two of you, them) and hold none of the app's command words. Handoffs are 4 to 10
  words; a question 25 words at most; answers are labels of 20 characters at most, each with a word the other lacks.
- Recording list: scripts/liam_cooking_gap.json 5,856 to 5,949 rows (the 93 takes, nothing else changed; COOK_RECIPES as the engine
  commit). CoachRulesTest.theCourseFilesAreTheCatalogsGrownUpLines still fails, as allowed: the same 241 lines, every one listed.
  Until Liam records them the coach shows these lines and does not say them.
- Tests: CookTwoTest, CookPlayTest, CoachPlayRowsTest, HeatDialTest, CookNotesTest pass; the full afterdark suite is 2,352 tests with
  2 failures, both allowed (PopPrivateTest, the 241 unrecorded lines). Nobody has read the lines aloud or heard them yet; the
  word lists catch the obvious, not a line that would make a pair wince.

## 2.31.0 cook-heat: the heat dial and Cooking together (2026-11-17, branch `cook-heat` from cook-fun 2.30.0 80c1e53f, versionCode 65)
- Roy: the cook chooses how forward the coach is (Sweet, Flirty, Spicy), and a date-night mode where the coach cooks with a
  couple. Four commits, each with its section above: heat-dial (1e01f7ae), heat-content (3dee383d), cook-two (581ba45a), cook-two
  content (dca1a8c4); then this gate's commit. Not pushed or merged; main, cook-video and cook-fun untouched.
- Code the gate fixed, each with a test:
  - Cooking together is the coach's. Before, every grown-up with Cooking saw the switch, in either build, and its lines reached a
    profile with the coach Off (a kiss dare, "Dim the lights and sit a little closer", said by the normal voice). Now the recipe
    page shows it, and the session takes a stored "on", only where `Extras.together()` says so (afterdark: CoachHost.coachOn =
    CoachGate.narrates, a grown-up with a voice chosen and the Plain look off, heard or hushed by Only with headphones; the empty
    door: false). A stored "on" stays in the kitchen file, unused, until the coach is back. ExtrasDoorTest, CookTwoWiringTest,
    CookTwoCoachTest.cookingTogetherIsTheCoachsAndNoDialDrawsItsSpicyLines.
  - No dial, no spicy line. A bag drawn with no dial (the coach off for the profile, the build without it, or the coach hushed by
    Only with headphones, when the normal voice says the line on the speaker) drew every heat. `Heat.unspiced` in Heated.next now
    leaves its heat-3 lines out unless only they are left. Their plain words were written for the spicy take, and the pair's carry
    the heat themselves. Old lines are unaffected (no heat-3 line was in a Heated bag before this round). HeatTest, HeatDialTest.
  - A voice note that names a count came early. VoiceNotes.pick walked notes.json past the ones the dial skips and stored the
    walk's place as the count, so at Sweet "Ten lessons" came as the third note and "Thirty lessons" as the tenth. Now
    `coachNotesGiven` stays the real count, the walk's place is `coachNotesAt` (VoiceNotes.AT_KEY, Prefs.extraString; absent: the
    count, so a 2.30 profile carries on), and a COUNTED note (0, 9, 19, 29) comes at its own count and is never walked to.
    HeatDialTest.aNoteThatNamesACountComesAtItsCountAtEveryDial plays 40 finishes at each dial against the real file.
  - Never hotter than the dial for a note tied to its moment (`Heat.fits`: Sweet 1, Flirty up to 2, Spicy all). A kitchen
    milestone's note played "whatever its heat", so Sweet heard the flirty cook-3, cook-10, first-dessert and first-skill notes. Now
    a milestone note, and a counted note, plays only at a dial at least as hot as it; a milestone that does not fit passes unheard
    (dropped from cookNotesDue, as one met with the coach off). first-cook and five-stars are heat 1 now (heat.json), with
    first-dinner-together, so Sweet keeps three. HeatTest, HeatDialTest, CookNotesTest.aMilestoneHotterThanTheDialPassesUnheard.
- Words the gate changed (30 recording rows replaced; nothing new added):
  - Safety, Cooking together: the blind taste ("holds a spoon, the other tastes with eyes closed") and the feed-each-other dare
    used a hot spoon; now "holds out a cooled spoonful" / "Cool two small spoonfuls, then feed each other a taste". "Taste from the
    same spoon" is "Share one cooled spoonful, a taste each". The slow turn steps back from the stove first; the in-the-way tease
    keeps its bump "away from the hot pans". docs/cook-two-content.md says so.
  - A line that asks for the command again: yes chef "Say that once more for me." (the cook says "yes chef" again and a second
    step goes by) is "That has a lovely ring to it."; two takes ending "Say it like that all night" / "Say it in that voice for me"
    end "I'll be smiling all night" / "Don't ever lose that voice". Questions the mic cannot answer: chat.ask "Describe it to me"
    is "Just how you want it?"; the taste card's spicy take "Tell me exactly what you're tasting" is "Mm, slowly now. Taste it."
  - Unsafe advice: chat.ask "Have a look, or a taste" (asked on a raw-chicken step too) is "Look closely, and breathe it in."
  - Too close to the line: a kitchen note's "your hands doing exactly what they were told ... I'll tell you what else I'd like
    to watch" is "doing exactly what I asked ... I've already thought of a few more things to ask for"; "let me enjoy you a little
    longer" is "let me keep you a little longer"; praise moments "Don't stop..." is "Keep going...", "I wonder what else you can
    keep that steady while I'm watching" is "I find that very hard to ignore", "just give me that" is "That's exactly what I
    wanted". A spice tease's "before I get my turn" is "before I get a taste".
  - Wrong for the instrument: "all you did was play the piano" and "Sit close, hands on the keys" (every instrument hears the
    moments) are "all you did was play" and "Come sit a little closer".
  - Heat: 19 lines rated 1 flirt, so they are 2 again (out of heat.json): the 12 bank lines Liam recorded [seductive] (start_09,
    run10_01, run20_01, run_05, halfway_02, hard_passed_05, steady_06, focus20_02, finish_06, stars3_02, comeback_05, streak_01;
    the writer saw captions without their tags), 6 [low voice] ones with an innuendo ("Don't stop now", "nice and slow", "give me
    three", "It's just you and me now", "don't lose it now") and the note "Wipe the counter, switch off the light... That's you."
    Spicy takes that were flirty at most got bolder (the same spoon, the compliment, "You say that so confidently").
    run10 is now 3 sweet lines for anyone, not 4 (HeatDialTest prints it).
  - Flat or repeated, Cooking together: six dare replies opened "Lovely.", six dares "A dare for you both.", three teases "Be
    honest, you two."; varied. "two-compliment" (heat 3) said "one thing you love about the way the other cooks", a sweet line; it
    is "one thing you find irresistible about the other tonight".
- Recording list, the 2.30.0 way (export with COOK_LINES_OUT and COOK_RECIPES = `D:\ai\sharp-ears-media\recipes` plus Trending
  W45, then `python scripts/cooking_gap.py <export>`): scripts/liam_cooking_gap.json 5,949 rows (30 replaced, 0 added to
  coach_cooking.json). New: scripts/liam_gap_231.json, the 5,216 rows of it that cook-fun's list (733) does not have, same
  shape: 4,959 sweet `_s` takes of fixed lines, 29 spicy `_h` takes, 92 solo bag lines (12 heat 1, 72 heat 3 for anyone, 4 + 4
  heat-3 yes chef takes for a woman and a man), 120 lines for two (33 heat 1, 58 heat 2, 29 heat 3), 16 kitchen notes (15 heat 3,
  the first-dinner-together note at 1). 4,996 rows name their "file" (`_s`, `_h`, `_w`, `_m`); render by it (course_render.py
  ignores it). Not in either list: the 69 new praise moments, scripts/liam_heat_moments.json (bank lines, rendered as
  male_us/<id>.ogg; their append to lines.json with "heat" is not written).
- Version 2.31.0 (65); What's new in the afterdark door's map (Extras.WHATS_NEW; both features are the coach's now): Heat, and
  Cooking together.
- Tests: afterdark (`-Psharpears.afterdark=true --max-workers=6 testDebugUnitTest`) 2,356, 2 failed, both allowed: PopPrivateTest
  (no secrets.properties) and CoachRulesTest.theCourseFilesAreTheCatalogsGrownUpLines ("... of 241 (241 of them in
  scripts/liam_cooking_gap.json, not yet recorded; not listed: [])"). Keyless (`-Psharpears.afterdark=false`) 2,282, only
  PopPrivateTest. 2,352 and 2,281 before the gate; new: HeatTest 1, HeatDialTest 1, CookNotesTest 1, CookTwoCoachTest 1. Changed to
  the new rules, not loosened: HeatDialTest's no-dial string, the nearest-heat case now starting past note 0 (it names a count),
  and its milestone case (now at a dial as hot as it).
- Open, none of it seen or heard: nothing has run on an emulator or a phone (the Heat chips and rows, the Cooking together switch,
  the turn chip's 44 dp, "swap" through the recogniser). Liam's render of 5,216 + 69 rows (GPU); until the `_s` takes land, Sweet
  still hears Liam's ordinary takes of steps, tips and lessons, which flirt (the dial reaches only the bag lines and notes), and
  until the rest land the coach shows these lines and does not say them. 981 `_s` rows keep the screen's digits ("1 carrot",
  "220 degrees"), as the recorded takes did. coach_bank.py still deletes course .ogg files not in its indexes (it would take the
  `_s` / `_h` files). Roy's read of the spicy lines before the render is the real check.

## 2.32.0 cook-basics2: 24 more skills, the Skills road in seven levels (2026-11-17, branch `cook-heat` from 2.31.0 a5984ede, versionCode 66)
- Roy: the basics a home cook builds on, 24 more, so the Skills tab goes from 16 lessons to 40. Merged with merge commits:
  cook-fun (89cddede, Liam's 733 recorded 2.30.0 kitchen lines, files only) as d32b4ab3, cook-basics2 (d27deafa, the 24
  lessons as content files, reviewed: assets/cooking/<id>.json, talk/<id>.json, scripts/basics2/<id>.coach.json, and
  docs/basics-road.md) as 593f15f3; both clean. Then this commit. Not pushed; main, cook-video and cook-fun untouched.
- The road (engine/cooking/CourseCooking.kt `SKILL_GROUPS`, docs/basics-road.md's seven groups as proposed: the cross-references
  and BasicsTest's old order rules held, so nothing moved): each group is a CourseLevel with its one line.
  - First moves "Knife, heat and salt: the three things every dish starts with.": knife-cuts, garlic-ginger-herbs, pan-heat,
    season-to-taste, saute-sweat, caramelised-onions.
  - Water and steam "Boil, simmer, steam and poach: cooking with water.": rice, pasta-water, blanch-steam, mashed-potatoes,
    poach, beans-lentils.
  - Eggs, batter and dough "Eggs in every state, then what flour and eggs make together.": eggs-three-ways, boiled-eggs,
    omelette, pancake-batter, simple-dough.
  - Browning and crisping "Salt ahead, then high heat for a crust, crisp skin and colour.": brine-marinate, searing,
    crisp-skin-fish, breaded-cutlet, stir-fry, roast-vegetables, roast-chicken.
  - Pan and flour sauces "Sauces built in the pan, or thickened with a roux.": pan-sauce, roux-white-sauce, cheese-sauce, gravy,
    tomato-sauce, brown-butter.
  - Whisked and blended sauces "Emulsions, a custard and a green sauce: oil, yolks and patience.": vinaigrette, mayonnaise,
    hollandaise, custard, pesto.
  - Low and slow "Stocks, soups, a curry base and a braise: the long pots.": stock, broth, pureed-soup, curry-base, braise.
  Recipes.BUNDLED takes its skills from SKILL_GROUPS (one list, so they cannot disagree). cookingCourse builds the seven levels,
  then Dinners; a skill no group lists would land in a last "More skills" level (COOK_SKILLS_ID, kept for it; none does).
  Courses.path(COOKING) now leaves out Dinners instead of keeping the one Skills level, so the road, the gallery and Today count
  the 40 ("0 of 40 lessons"), Next lesson runs on from one level into the next, a dinner is on no level and leads on to nothing.
  Unchanged and tested: the 16 old lesson ids (stored progress), a dinner's "New to ...?" link (Recipes.find + cookLesson, no
  level), the first-skill voice note (category "skill", every new lesson has it). Level ids are new (nothing stores one).
  The old line "No shopping." is gone with the single level (groups 4 and 7 need meat or fish).
- Wired as 2.30.0 wired its eight: assets read by the real parsers (BasicsTest.eachIsReadByTheAppsOwnParsers: Recipes.parse,
  Talks.parse; nothing failed, so no content changed); the spoken catalog (reads Courses; packs-spoken-keys.txt regenerated:
  189 lines more, none of the old ones gone, the old 16 only moved); pictures: recipeArt (PantryPicker.kt) and
  TECHNIQUE_PHOTOS (CourseCooking.kt) borrow the closest picture the app ships, step photos borrow one already on the host or a
  technique drawable per step (scripts/steps-map-basics.json, picked by the words of the step each photo was made for;
  scripts/step_photos.py regenerated StepPhotos.kt: 600 steps, still the same 159 host files, so nothing new to upload; it was
  run without rewriting art/steps/upload-list.txt, which would come out identical). docs/ART-REQUESTS.md "cook-basics2" lists the
  covers and the steps that matter most. Coach rows: the 273 rows of scripts/basics2 appended to coach_cooking.json in its shape
  {key, orig, coach}, key = SpokenCatalog.key(orig) (no clash, every orig a step in order, one tag first, the plain words whole);
  cooking_gap.py then added 1,179 clean-register rows (819 tips, 268 questions, 47 what you need, 45 lesson lines).
- "Uses" chips (Kitchen.SKILLS), only where a step does the lesson's move: Crisp skin ("fillets in the pan, skin side down":
  the salmon), Steaming ("blanch", "steam for": the chicken and green beans), Curry base ("curry powder", "garam masala",
  "cumin seeds": the chickpea curry), Garlic and ginger ("the ginger": the curry and the turkey cups); Stir-fry, Marinating,
  Poaching, Braising, Brown butter and Beans and lentils name moves no bundled dinner makes (library dishes may: "stir-fry
  until", "the marinade", "poached egg", "brown butter", "the lentils"). No chip for gravy, custard, pesto (a dish pours them
  in) or for words that mislead ("batter" and "mash" in a banana bread). Today's chips: BasicsTest prints them.
- The kitchen's features in the new lessons (Basics2PlayTest): the taste card on 11 steps, each a "taste, then salt (or lemon,
  or cayenne) if it needs it" (garlic-ginger-herbs 10, blanch-steam 10, mashed-potatoes 10, poach 8, cheese-sauce 6, gravy 8,
  brown-butter 5, hollandaise 8, pesto 7, pureed-soup 10, braise 11); the content's own "taste": false keeps it off the
  side-by-side tasting, the custard's sugar, the stir-fry's too salty or sweet, the curry's sugar for sharp tomatoes; a bite for
  doneness never has it (28 bundled steps now, CookPlayTest's range 6..32). Wait moments: every timer of 150 s or more is due a
  card in CHATTY (21 lessons; garlic, the omelette and brown butter have none that long). Cooking together: turns, handoffs and
  the two-half checklist in every new lesson. Help and the heat dial need nothing per lesson. Hosted clips: HostedClipsTest
  takes all 32 basics from a map; the dry run of stage_builtin_clips.plan (scratch output folder, D:\ai\sharp-ears-media read
  only) gives the staged map exactly (98 steps in 20 recipes, version 3db11248): no pick exists for any new lesson, so their
  steps show photos until clips are approved into D:\ai\sharp-ears-steps\picks as `<id>-<i>.mp4` and staged.
- Scripts: coach_bank.py's course step now removes only the .ogg of one of its own index rows whose key left the catalog;
  every other course file (the Qwen renders, the `_s` / `_h` takes, recorded gap lines) is left alone (not run). New
  scripts/coach_heat.py (coach_tones.py's way): copies the recorded `<id>.ogg` of scripts/liam_heat_moments.json's 69 rows from
  a folder (default D:\tts-liam\qwen_gap231a\app_opus) into male_us/ and replaces its rows in male_us/lines.json with {id,
  moment, for, caption, ms, heat}; idempotent, a copy already in the bank counts, rerun after coach_bank.py and coach_tones.py.
  Not run on real files; its row logic was checked on a scratch folder with fake files and a stub duration.
- The recording list, the 2.30.0 way (CookingVoiceTest.exportTheLines with COOK_LINES_OUT and COOK_RECIPES =
  `D:\ai\sharp-ears-media\recipes` plus Trending W45, then `python scripts/cooking_gap.py <export>`): 11,959 lines,
  scripts/liam_cooking_gap.json 6,803 rows (the 733 of cook-fun are recorded now and gone from it; the 5,216 of liam_gap_231
  stay). New: scripts/liam_gap_232.json, the 1,587 rows in neither liam_gap_231.json nor cook-fun's list as they stood at
  a5984ede, all from the 24 lessons: 273 steps, 819 tips, 268 questions, 47 what you need, 45 lesson lines (24 "Next: the
  lesson ..." and 21 reading steps' whole text), and 135 sweet `_s` takes of the steps whose take flirts ("file": <key>_s; the
  tips, questions and the rest are one tag and the plain words, so they need none). Render by "file".
- Version 2.32.0 (66); What's new in the afterdark door's map, as 2.30.0: the 24 skills and the seven levels.
- Tests: afterdark (`-Psharpears.afterdark=true --max-workers=6 testDebugUnitTest`) 2,361, 2 failed, both allowed:
  PopPrivateTest (no secrets.properties) and CoachRulesTest.theCourseFilesAreTheCatalogsGrownUpLines ("... of 769 (769 of them
  in scripts/liam_cooking_gap.json, not yet recorded; not listed: [])": 2.31's unrecorded lines and the 24 lessons' catalog
  lines). CookingVoiceTest passes (every cooking line without Liam is in the list). Keyless (`-Psharpears.afterdark=false`)
  2,287, only PopPrivateTest. 2.31.0 had 2,356 and 2,282. New: BasicsTest's parser, road and seven-level tests (it now covers
  all 32 basics), Basics2PlayTest (3: taste, waits, Cooking together). Changed to the new counts, not loosened: RecipeTest
  (seven levels then Dinners, 6/6/5/7/6/5/5 and 12), CourseContentTest (40 and 12), SubjectTest (the seven level ids, 40),
  CookPlayTest (taste range 6..32), HostedClipsTest (all 32 basics), packs-spoken-keys.txt.
- Open: Liam's render of liam_gap_232.json (1,587 rows; until then, with the coach on, these lines show and are not said),
  besides 2.31's 5,216 + 69; the covers and step photos (docs/ART-REQUESTS.md "cook-basics2"; some borrowed step photos are
  only near); clips for the 32 basics; Roy's read of the 273 step takes (the reviewer's pass is the only one); never run on an
  emulator or a phone (seven banners on the Skills road, the new chips on a narrow card); not pushed.
- Walk fixes (2026-11-17, a screen walk of 2.32.0 on Pixel7_API37 and Fold_QA_GU, D:\ai\sharp-ears-walk-232; after-fix screens in
  its fixed\ folder; version unchanged). Each rule with a JVM test (StepRoomTest, CookTimersTest, VoicePolicyTest, CookNotesTest,
  WalkFixWiringTest), each seen on an emulator (software GPU) before and after:
  - The step's words cut mid-sentence under the timer bar, the turn chip and a card (phone), the card's line ellipsized (Fold):
    CookStepLayout's column is a multi-content Layout shared by engine/cooking/StepRoom.kt: the words first (their whole height,
    or 40% of the column against a card when longer; past that they scroll), then the extras (turn chip, cards; a card's own
    words scroll inside it, no more maxLines = 3), the picture last (it shrinks, and goes under 96 dp). The extras moved out of
    `buttons` into an `extras` ColumnScope slot (the shown lines' card weighted, so a play card is measured first).
  - Shown, not said: Voice.silent / SpeakingPolicy.silent (the kitchen with the coach on, a line without his narration). The
    session's `say(line, onScreen)` puts such a line on ShownCard (PlayCards.kt) for CookPlay.readMs (1.5 s + 0.4 s a word, 5 to
    15 s), the newest two, under the step (or over the checklist and the finish): handoffs, tips, pace lines, the pair's start,
    check-ins, questions, timer lines. Lines already on screen pass onScreen (the step, a card's question and reply, the taste ask,
    a fix, the peek, a skill's stars line). An answered card stays max(REPLY_MS, readMs(reply)). A silent line never makes the
    voice speak (VoicePolicyTest), so the listener does not pause for it; the walk's "Paused while I talk" was Liam saying the
    recorded lines around it (logcat).
  - Timers: the bar is a FlowRow (it wraps; the LazyRow clipped the first and last of three). Two timers of one food both name
    their step ("Chicken, step 5", "Chicken, step 6"; the first is renamed when the second starts). A finished cook shows no
    timer bar and says no "Time's up" (only COOK announces).
  - A skill's finish: no status row ("Ready" read as the mic's state; a dinner keeps "Dinner's ready"); the recogniser is
    released there as before (the green pill in the walk was Android's own mic indicator fading). Voice notes: first-cook,
    cook-3/5/10/20 and three-in-a-week count dishes, not skills (CookNotes.met), and after a skill a note whose caption says
    dinner(s) is passed over (CookNotes.pick skill = true, aboutDinner, a word test; it stays for a dish, a due milestone stays
    due). No line reworded, nothing to re-record.
  - LessonScreen: no Back under a cook session (open since 2.21) and no empty row there; a cook session's title wraps to two lines.
  - Help is an OutlinedButton beside Repeat (both 18 dp side padding); the taste card's "Something sharp" is "Sharp" (the voice
    words were already "sharp", "lemon"...); Settings' Heat is a heading like Coach voice (HeatChoice's `heading` = Settings'
    Sub); the recipe page's Heat already matched "While you cook" and "Cooking together" (labelLarge, the same grey).
  - Not a bug: Kai's grey Go. After "Can they read yet? Yes", "Has Kai had piano lessons?" (No / A few / Lots) comes under the
    fold and Go waits for it (the 2.14 rule); the pup's bubble asks it too.
  - Tests: afterdark 2,374, 2 failed, both allowed (PopPrivateTest; CoachRulesTest.theCourseFilesAreTheCatalogsGrownUpLines, the
    same 769 unrecorded, all listed); keyless 2,299, only PopPrivateTest (2,361 and 2,287 before). New: StepRoomTest (6),
    WalkFixWiringTest (5), VoicePolicyTest 1, CookNotesTest 1; CookTimersTest, CookNotesTest's several-milestones case (a skill
    counts toward no count), HeatDialTest, CookPlayWiringTest, CookTwoWiringTest and KitchenFixWiringTest changed to the new code.
  - Not verified: voice commands (no recogniser model on the emulators); a real phone's GPU; the line card's timing by ear.

## 2.33.0 cook-audio: Liam's recipe lines from the media host (2026-11-17, branch `cook-audio` from cook-heat 72d4164a, versionCode 67)
- Roy: Liam's cooking audio leaves the APK, is hosted on the media host, and comes down per recipe as people cook.
- What moved (ddf5a1b1, git mv, R100): every course take whose line a recipe says itself (CookingVoiceTest.exportTheLines kinds
  step, chat, ask, needs with a recipe: each step, its tips and questions, what you need), with its `_s`, `_h`, `_w`, `_m` takes:
  9,792 files, 189.5 MB, from app/src/afterdark/assets/coach/male_us/course to hosted/coach/male_us/course (not packaged).
  Bundled still (7,363 files, 151.8 MB): every other subject's lines (6,313 files, 130.5 MB: piano, guitar, ukulele, chess...),
  and the kitchen's shared lines, 20.6 MB, under the 25 MB line so no shared pack: CookLines.fixed (pace bags 2.6 MB, play and
  wait moments with Cooking together's 7.3, fixes and taste lines 3.1, how long 1.2, timers 0.1, fixed 0.2), the cooking road's
  lesson lines 4.3, the kitchen's voice notes 1.8, and the 2.24 lesson notes. COOK_ALONG stays bundled, so narratesCooking (and
  with it "shown, not said") holds before anything is downloaded. Roy's 334 MB estimate counted the other subjects' takes too.
- Host (scripts/stage_coach_audio.py; `--sort <export>` does the move, then it stages): `coach/<voice>/audio.json` = {"version":
  "<8 hex of files>", "path": "coach/<voice>/course/", "files": {"<stem>": [bytes, "<8 hex sha1>"]}} and
  `coach/<voice>/course/<stem>.<h>.ogg` (a re-recorded take is a new path). The manifest is also written to
  hosted/coach/<voice>/audio.json (CookAudioTest reads it). No recipe list: the app works out a recipe's lines itself
  (CookLines.of with its talk file, the export's own list), so a library recipe added later needs only its takes staged.
  Idempotent (a rerun copies nothing), deletes staged takes no longer listed, never uploads. 2026-11-17 into
  D:\ai\sharp-ears-media: 9,792 takes, 189.5 MB, manifest 5c478df2 (375 KB). stage_library.py copies library renders into
  hosted/ now and counts coach/ on one UPLOAD.md line; cooking_gap.py reads both folders.
- App (src/afterdark only): CookAudio.kt (Android-free: AudioManifest.parse, strict, a bad take dropped; CookAudio.wanted: for
  each line the one take it would play, CoachGate.narrationOf over the bundled and hosted names at the Heat and for the player,
  minus bundled and already here; pick; nextSkill; AudioStore: filesDir/media/coach/<voice>/course/<stem>.<h>.ogg, bytes checked
  for size and sha1, written to a .part then renamed, a leftover .part swept, the older take of a re-recorded line deleted).
  CookAudioHost: `want(recipe)` from the recipe page (Extras.CookAudioPart, under Heat, a quiet "Downloading Liam's lines for this
  recipe: N%" with a bar, or "Some of Liam's lines did not download..." when some failed) and the cook session's opening
  (Extras.cooking, every way into a cook); the manifest from the host once a start (MediaHost.fetch, kept with TrendingCache.write),
  else the kept copy; four takes at once; one recipe at a time (a new one cancels, what came is kept); again() when the Heat or
  the woman / man / name answer changes; the next skill on the road (SKILL_GROUPS order) prefetched only on an unmetered network.
  Lookup (VoicePacks.narration, `local`): a pack's course, then the APK's course and the downloaded takes as one set (the APK's
  copy when both have it); not here: null, so with the coach on the line is shown, not said (2.27.2), and cooking never waits.
  Settings > Coach voice: "Kitchen lines on this phone: N MB" and Clear, once there are some.
- The wall: CoachHost.fetchFor (CookAudio.mayFetch = CoachGate.narrates: a grown-up, a voice chosen, the Plain look off) is asked
  before a recipe and before each take; the store is read only inside course(), behind narrates. The empty door's cooking() and
  CookAudioPart() do nothing; checkNoAfterdarkDebug passed (358 captions checked).
- ponytail: resumable per take (a take is 5 to 100 KB; no byte ranges); a line dropped from the manifest stays on the phone until
  Clear; the manifest (375 KB) is asked once a start that opens a recipe with the coach on.
- What's new 2.33.0 (afterdark map): "The app is much smaller: Liam's lines for each recipe now download when you open it, and
  stay on your phone for next time."
- Tests: CookAudioTest (11: manifest parsing, the staged manifest is the hosted folder, nothing a recipe says is bundled and each
  is hosted or in the render list at every heat for w and m (with SHARP_EARS_MEDIA the library's 100 too), the session's lines
  bundled, the take per heat and player, the lookup order, no download for a kid or with the coach off, whole and checked writes,
  resume, the prefetch); CoachRulesTest, HeatDialTest, CookingVoiceTest read both folders; HeatDialTest's source pin; ExtrasDoorTest.
  Afterdark (`-Psharpears.afterdark=true`, SHARP_EARS_MEDIA set) 2,385, keyless 2,299: only PopPrivateTest fails in each (no
  secrets.properties). APK (debug, packaged fresh): afterdark 295.5 MB (2.32.0: 489.5 MB), keyless 136.7 MB. A bundled recipe
  at Flirty for a woman is 1.1 MB on average, 1.6 MB at most.
- Open: upload D:\ai\sharp-ears-media\coach\ (the takes first, then audio.json); until then a build of this branch says only the
  bundled lines and shows the recipes' own. Not run on an emulator or a phone: the download, the progress line, the Settings row.
  scripts/liam_cooking_gap.json is stale (rerunning cooking_gap.py gives 86 rows, the sweet takes that never came out clean; not
  rewritten here).

## 2.33.0 hosted narration: all of it, a lesson at a time (2026-11-17, branch `cook-audio`, after the cook-audio commits above; version unchanged)
- Roy: all narration audio on the media host, loaded per recipe and per lesson; the APK keeps almost none. Supersedes the
  section above where they differ (the coach's manifest moved, the door's cooking() and CookAudioPart() are gone).
- Hosted now (scripts/stage_audio.py, run by scripts/stage_coach_audio.py and scripts/stage_voice_audio.py; `--sort <export>`
  moves each take to its half with git mv, the export from SpokenGroupsTest.exportTheGroups with SPOKEN_GROUPS_OUT and
  COOK_RECIPES): Liam's course 17,034 takes, 338.9 MB (hosted/coach/male_us/course, host coach/male_us/course/), the plain
  narrator 3,774, 49.1 MB (hosted/voice, host voice/), both staged into D:\ai\sharp-ears-media (uploads nothing). Every
  manifest is `<folder>audio.json` {version, path, files {stem: [bytes, sha1 8]}, packs {name: [key]}}, takes at
  `<folder><stem>.<h>.ogg`. Packs (shared lines): plain common 205, games 1,460, kid 1,272; Liam common 235, games 1,460, kitchen
  795. A lesson's, a Theory lesson's and a recipe's own lines are worked out by the app (engine/voice/SpokenGroups.kt, CookLines.of).
- Bundled (the starter set: SpokenGroupsTest.starter): the first run's middle C, the first grown-up lesson "sit", playground-1,
  the outcome lines (SpokenCatalog.OUTCOMES), the cheers, the Playground's call-outs, COOK_ALONG and the checklist line, and
  knife-cuts (the first skill). Plain 200 files, 1.8 MB; Liam's course 121 files, 2.4 MB; Liam's praise bank (real time, 4.9 MB)
  and the other voices' greetings (0.4 MB) as before. Coach APK narration 9.4 MB, keyless 1.8 MB (CookAudioTest, HostedAudioTest).
- App: engine/voice/HostedAudio.kt (AudioManifest with packs, AudioStore, wanted, find; Android-free), audio/Narration.kt (one
  queue, newest first, prefetch last and on unmetered networks only; AudioHost per folder: PlainVoice in both builds and every
  profile, the coach's CoachAudio registered by CoachHost.open with CoachHost.fetchFor as its token, so never for a kid, Off or
  the Plain look). When: a lesson (LessonScreen, narrationReady: waits up to 5 s with "Getting the voice ready: N%" and Start
  now, then starts while the download goes on), a Theory lesson (TheoryScreen, the same), the recipe page (NarrationLine) and
  the cook session (its recipe and the kitchen pack), Tonight (the kitchen pack), the chord games and ear training (games pack),
  the profile's open (kid pack for a kid, common for a grown-up; games on unmetered). Next lesson on its road / next skill
  prefetched on unmetered networks. Narration.again() on a Heat or woman / man / name change. Lookup: the APK's file first, then
  the downloaded one (Voice.recording through PlainVoice.recording; VoicePacks.narration with CoachAudio.local); not here: the
  existing fallback (a grown-up hears the Kokoro model or the phone's voice, a kid reads, the kitchen with the coach shows it).
  No lesson needs its audio to work, so none waits past the 5 s. Settings > Sound > Voice: "Voice recordings on this phone: N MB"
  and Clear (every host). What's new 2.33.0 (afterdark map) names lessons and recipes.
- The wall: src/main names no coach folder and registers only PlainVoice (HostedAudioTest); checkNoAfterdarkDebug passed.
- Tests: HostedAudioTest (6, both builds), SpokenGroupsTest (2), CookAudioTest (8, rewritten), SpokenCatalogTest reads both
  plain folders, HeatDialTest's pin. Final numbers in the commit message.
- Not changed: scripts/render_voice.py and coach_bank.py still write into the bundled folders; rerun the stage scripts with
  --sort after a render (the starter stays, the rest moves). Not run on an emulator or a phone.

## 2.33.0 walk fixes (2026-11-18, branch cook-audio after d242dc40; version unchanged)
- Crash offline on opening any lesson (Unsupported concurrent change during composition): the queue wrote a SnapshotStateMap from
  IO threads and the gate wrote it during composition (want() inside remember). Now engine/voice/NarrationQueue.kt (Android-free)
  holds the queue, its status is a StateFlow (collected with collectAsState), the byte total too, and the gate asks in a
  LaunchedEffect; its latch is a plain field. A fetch that fails or throws marks the unit failed, which releases the gate.
- The gate held 5 s at 0%: it now opens at once when Narration.missing says every line of the unit is bundled or downloaded
  (kept manifests and download listings are read in the background at bind and profile open), and as soon as nothing of it is
  coming in; the bar shows the StateFlow's progress.
- Priority: two lanes. A lesson's, Theory lesson's or recipe's own lines are the foreground lane (newest first); packs and
  prefetches the background lane, whose takes wait (yieldTo) while the foreground has work.
- A host's manifest is asked again at most once a minute after a failed fetch (offline).
- Settings: the Voice recordings row stays at 0 MB, Clear disabled.
- Kids: the coach's source token is CoachHost.fetchFor, read live for the profile open at every unit and take: a kid gets none
  whatever voice the grown-up chose (NarrationQueueTest.aSourceWhoseWallSaysNoIsNeverAsked, CookAudioTest).
- Tests: NarrationQueueTest (5). Not run on an emulator or a phone.

## cook-shelves: Skills as open shelves, not a road (2026-11-18, branch `cook-shelves` from 2.33.0 e5e8f78b; version not bumped)
- Roy: the Skills road read like school; people come for one thing ("show me hollandaise"). Cooking's Skills tab only; the
  music subjects keep their road. For an emulator comparison against 2.33.0's road.
- Skills tab (ui/cooking/Skills.kt KitchenSkills, LearnScreen's new `skills` slot, MainActivity passes it for cooking): a
  "Try this next" card, "Start here", then the seven SKILL_GROUPS as Tonight's shelves (its `Shelf` and `RecipeCard`, now
  internal / with a `done` tick), each with "N of M"; every card opens its lesson. No numbers, no path, no Start tag, no lock.
  Group 1 retitled "Knife, heat and salt" (was "First moves", a stage); ids unchanged; the header still counts "N of 40 lessons".
- Engine (CourseCooking.kt SkillShelves, SkillShelvesTest): START_HERE = knife-cuts, pan-heat, season-to-taste, saute-sweat,
  eggs-three-ways, shown while not done; tryNext(cooked, done) = the first not done in the group of the skill cooked last
  (Cookbook.cooks(), newest first), else Start here's, else any; after(lessonId) is the finish's Next lesson for a skill (a dish
  still leads on to nothing). LessonScreen's header names a skill's shelf only (no "lesson N").
- The card's words: "Try this next", or with the coach on (Extras.tryNext = CoachHost.coachOn(): a grown-up, a voice chosen,
  Plain look off) one of three short written lines, shown only, never said, nothing recorded; the empty door returns null.
- Recipe page: the old "New to X? A N-minute lesson" is "Learn this first: <lesson title>, N min", the same Kitchen.skillsOf
  keyword map (bundled and library recipes alike), the first of the dish's skills not done.
- Not changed: Courses.path(COOKING) (the count, a lesson's shelf name), Narration.nextSkill's prefetch (SKILL_GROUPS order).

## cook-variety: a different opener every time (2026-11-20, branch `cook-variety` from cook-video 2.35.0 521b3e0e; version not bumped)
- Roy: "I don't want it to be repetitive each time they start a recipe; I want something different every time."
- Bags (engine/praise/PaceBags.kt): DINNER_START (the recipe page, shown), CHAT_START (the first step, Chatty, said) and
  DINNER_DONE (a dinner's finish) 15 -> 60 lines. Six new bags for the moment: OPEN_FIRST 30, OPEN_REPEAT 25, OPEN_LATE 25,
  OPEN_WEEKEND 25, OPEN_QUICK 25, OPEN_SLOW 25 (keys open.*). Shuffle-bag rules as before (PraiseBags, per profile). The new
  start lines and the openers name no dinner (they are said for skills and desserts too) and no time of day (only OPEN_LATE).
- Per recipe: 3 or 4 openers that name the dish for each of the 52 bundled recipes and lessons and the 100 library recipes
  (608 lines) in app/src/main/assets/cooking/openers/openers.json, {"openers": {"<id>": [lines]}}, read by
  engine/cooking/CookOpeners.kt (strict parse; a missing or bad file is logged and the bags play). Not recipe.json or
  talk.json: installed older versions parse both strictly (Recipes.parse, Talks.parse fail on an unknown key) and would drop the
  recipe or its talk. A library recipe staged later has none until the asset lists it. A subfolder, because RecipeTest takes
  every top-level assets/cooking/*.json but coach_* for a recipe.
- Choice (CookOpeners.kinds / pick): GENERIC (the moment's own bag) always; RECIPE when the dish has openers; FIRST when this
  profile never finished it (Cookbook.cooks(), every cook that reached its finish, no new record), else REPEAT; LATE 21:00 to
  03:59; WEEKEND Saturday and Sunday; QUICK at 25 minutes or less, SLOW at 75 or more. Weighted draw: FIRST 5, RECIPE 4,
  GENERIC 4, LATE 3, REPEAT 2, WEEKEND 2, QUICK 2, SLOW 2 (GENERIC is at least a fifth of any draw). The page's kind is not
  drawn at the first step within 30 minutes (CookOpeners.echo, in memory). ui/cooking/Heated.opener draws the kind, then its
  bag through Heated.next (the heat dial as before); logs "cook: <id> opener <kind> of <kinds>: ...". Kids: cooking is
  grown-ups only, nothing changed there. The recipe page line is still shown only, never said (as before).
- Voice: the bag lines are in CookLines.fixed (kitchen pack), a dish's openers in CookLines.of (its recipe unit, hosted with
  its lines; knife-cuts' stay in the starter). The export marks them kind "opener" (cooking_gap.py: a bag kind, no sweet take).
  2026-11-20 run (COOK_RECIPES = the library and trending/2026-W45): 12,857 lines, 984 takes without Liam = 290 bag + 608
  opener + 86 old _s rows; 898 new rows in scripts/liam_cooking_gap.json and appended to coach_cooking.json. Until the render
  lands, with the coach on they are shown on a card, not said (Voice.silent); at a heat dial a bag draws its recorded lines.
- Tests: PaceBagsTest (sizes, rules, the new lines' words, rounds across a restart), CookOpenersTest (kinds by time, day,
  minutes and history, the echo, the weights, every bundled and library id covered, the lines' rules, CookLines.of, the strict
  parse), KitchenFixWiringTest and HeatDialTest pins. Keyless 2,326, afterdark 2,409: PopPrivateTest fails (no
  secrets.properties) and, afterdark, CoachRulesTest's "Liam narrates every grown-up line" (the 290 bag lines, all in the gap
  list) until the render. assembleDebug passed. Not run on an emulator or a phone; not pushed.
- Content: drafted by Sonnet agents to the bags' rules, then reviewed and edited (contractions, articles, nothing that only
  fits some recipes). The lines live only in PaceBags.kt and openers.json; edit them there.

## cook-basics3 wiring: 30 more skills, shelves 8 to 12 (2026-11-20, branch `cook-basics3` from cook-shelves 2.35.0 521b3e0e; version not bumped)
- Roy: wire the 30 lessons of 68bfe412 (French sauces, stocks, world sauces, pantry skills) the way 2.32.0 wired cook-basics2's
  24. Skills goes from 40 lessons to 70. Not pushed, not merged.
- Shelves (engine/cooking/CourseCooking.kt `SKILL_GROUPS`, docs/basics-road-3.md as proposed; the cross-references hold, so
  nothing moved): five more SkillGroups after the seven, each a shelf on the Skills tab with its one line.
  - French sauces (`cook-french-sauces`) "Butter, cream, wine and stock: the sauces a restaurant kitchen is built on.": veloute,
    brown-sauce, red-wine-reduction, mushroom-cream-sauce, peppercorn-sauce, beurre-blanc, bearnaise.
  - Stocks (`cook-stocks`) "Vegetable, fish, dashi and brown beef: the liquids that sit under everything.": vegetable-stock,
    fish-stock, dashi, brown-beef-stock.
  - Sauces and spice from around the table (`cook-world-sauces`) "Herbs, yogurt, tahini, peanut, soy and lime: the sauces of the
    other cuisines in the library.": fresh-salsa, chimichurri, yogurt-sauce, tahini-sauce, peanut-satay-sauce, teriyaki-glaze,
    nuoc-cham, toast-grind-spices, tadka.
  - Rice, dough and the fryer (`cook-rice-dough-fryer`) "Rice for the bowls, flatbread and pasta from flour, pickles, and hot oil
    used safely.": sushi-rice, quick-pickles, flatbread, fresh-pasta, deep-frying.
  - Butter, sugar and meat (`cook-butter-sugar-meat`) "Shaping and mixing: the butter and sugar behind baking, the chocolate and
    egg whites of dessert, and ground meat.": compound-butter, creaming-butter-sugar, meringue, melting-chocolate,
    ground-meat-shaping.
  Recipes.BUNDLED takes them from SKILL_GROUPS (after the 40); Courses.path(COOKING) counts "N of 70 lessons"; SkillShelves'
  tryNext / after and Narration's next-skill prefetch read the same list. Start here is unchanged (the five fundamentals).
- Content fixes (only what the tests rejected; in scripts/basics3/src, then `python scripts/basics3/gen.py`, which rewrote only
  these four lessons and their coach files; check.py and photo_lint.py pass): five step texts had digits the voice would read
  as figures: brown-sauce 6 and vegetable-stock 5 "forty-five minutes", brown-beef-stock 1 "thirty minutes" and 2 "twenty-five
  minutes more", deep-frying 6 "between 170 degrees and 180 degrees". Every lesson parses with Recipes.parse and Talks.parse.
- Pictures, borrowed until the photos land (docs/ART-REQUESTS.md "cook-basics3"): recipeArt (PantryPicker.kt) and
  TECHNIQUE_PHOTOS (CourseCooking.kt) the closest existing picture; step photos: scripts/steps-map-basics.json gains the 30
  lessons (277 steps), each step the hosted photo whose own step reads most like it (tf-idf over its text and its brief in
  scripts/basics3/photos.json), a technique drawable for 8. Only the 30 lessons' lines were added to StepPhotos.kt (same
  format as step_photos.py writes; still the same 252 host files, nothing to upload). A full rerun of step_photos.py now
  would also switch about 326 older lesson steps to own photos already in art/steps (578 host files), so it was not run.
- "Uses" / "Learn this first" chips (Kitchen.SKILLS), only words a step says when it does the move. No bundled dinner makes
  one; library dishes do (listed in the comment): Fresh salsa, Yogurt sauce, Tahini, Peanut sauce, Glaze, Creaming, Meringue,
  Melting chocolate, Meatballs and patties, Flavoured butter. Chips with no dish yet: Veloute, Brown sauce, Red wine
  reduction, Mushroom sauce, Peppercorn sauce, Beurre blanc, Bearnaise (and béarnaise), Fish stock, Dashi (kombu, bonito),
  Brown stock, Chimichurri, Nuoc cham, Toasting spices, Tadka, Sushi rice, Quick pickles, Flatbread, Fresh pasta, Deep frying.
  No chip for vegetable stock, and no plain "stock" word: a dish pours a stock in (the 2.22.1 rule the Stock chip keeps).
- Coach rows (2.32.0's way): the 277 rows of scripts/basics3 appended to coach_cooking.json as {key, orig, coach} (every orig a
  step in order, one tag first, the plain words whole), 276 of them: bearnaise's last step has hollandaise's exact words, so it
  keeps hollandaise's row and recorded take ("Over the eggs, while it's warm"), not its own ("Over the steak..."). Then
  CookingVoiceTest.exportTheLines (COOK_RECIPES = D:\ai\sharp-ears-media\recipes plus Trending W45; 13,400 lines) and
  `python scripts/cooking_gap.py <export>`: 1,222 clean-register rows added to coach_cooking.json (831 tips, 272 questions,
  60 what you need, 59 lesson lines). scripts/liam_cooking_gap.json rewritten (it was stale since 2.33.0): 1,649 rows for 1,584
  lines; the 86 rows of before are the sweet takes that never came out clean. New: scripts/liam_gap_basics3.json, the 1,563
  rows (1,498 lines) for the 30 lessons: 276 steps, 831 tips, 272 questions, 60 what you need, 59 lesson lines (30 "Next: the
  lesson ..." and 29 reading steps' whole text) and 65 sweet `_s` takes of the steps whose take flirts. Render by "file"
  (not rendered). Until then, with the coach on, these lines show and are not said.
- packs-spoken-keys.txt regenerated: 239 lines more, none gone.
- The kitchen's features (Basics3PlayTest): the taste card on 22 steps in 21 lessons, as the content's words give it (no
  lesson sets "taste": false; gen.py has no field for it); wait moments on every timer of 150 s or more (28 lessons, none in
  the tadka or melting chocolate); Cooking together in every lesson. 50 bundled steps get the taste card (CookPlayTest 6..54).
- Tests: keyless (`testDebugUnitTest`, no secrets.properties) 2,318, only PopPrivateTest fails; afterdark
  (`-Psharpears.afterdark=true --max-workers=6`) 2,401, 2 failed, both allowed: PopPrivateTest and
  CoachRulesTest.theCourseFilesAreTheCatalogsGrownUpLines ("... of 808 (808 of them in scripts/liam_cooking_gap.json, not yet
  recorded; not listed: [])"). CookingVoiceTest and CookAudioTest pass. assembleDebug passes (checkNoAfterdarkDebug: 371
  captions). New: Basics3PlayTest (3); BasicsTest covers all 62 basics (IDS3, OLD40; twelve shelves, 4 to 9 lessons each,
  "N of 70 lessons", the new shelves' order and picks, the bearnaise, fryer and minced-meat safety lines). Changed to the new
  counts: RecipeTest (6/6/5/7/6/5/5/7/4/9/5/5 and 12), CourseContentTest (70 and 12), SubjectTest (70), CookPlayTest (taste
  6..54), HostedClipsTest (all 62 basics), packs-spoken-keys.txt. ColourWordsTest: its "C red, D orange" list rule now skips
  a letter and colour followed by another word, so the lesson line "Next: the lesson A red wine reduction" is not read as the
  key A (it said A should be blue).
- Open: Liam's render of liam_gap_basics3.json; the photos (briefs in scripts/basics3/photos.json) and covers; the taste card
  on steps it does not fit (vegetable-stock 6 and 8, dashi 7, sushi-rice 6, teriyaki-glaze 6, quick-pickles 7: a `taste:
  false` in the content would turn each off); bearnaise's shared last step; clips for the 30; never run on an emulator or a
  phone (twelve shelves on the Skills tab).

## 2.36.0 cook-236: four branches merged, the voices' breath fix, every lesson's own step photos (2026-11-21, branch `cook-236` from cook-video 2.35.0 521b3e0e, versionCode 70)
- Merged with merge commits: cook-motion (b94944d0, with cook-pick: the UX and motion pass, What should I eat? shows every
  option), clean; cook-variety (7bc44983, openers), auto-merged (CookSession.kt, RecipePage.kt, KitchenFixWiringTest.kt: the
  opener call sites and cook-motion's Tonight pin are separate hunks; the pins still match); cook-basics3 (1da12a32, 30 lessons,
  shelves 8 to 12), three conflicts, all two sides appending: CLAUDE.md (both sections kept), coach_cooking.json (the union: base,
  then cook-variety's 898 rows, then cook-basics3's 1,498; no key added twice, so the coach texts the renders were made from are
  kept), scripts/liam_cooking_gap.json (the union, then regenerated by cooking_gap.py below). Not pushed; main and cook-video
  untouched.
- Content (scripts/basics3/src, then gen.py): bearnaise's last step has its own words ("Spoon it over the sliced steak, keep the
  bowl somewhere warm, and serve within one hour. Throw away what is left."); it had hollandaise's exactly and so said
  hollandaise's "Over the eggs" take. Not recorded: scripts/needs_recording_236.json (the step and its `_s`, gap-file rows).
  gen.py's S() takes `taste=False` (written as the bundled step's "taste": false, which Recipes.parse already reads): off on
  vegetable-stock 6 and 8, dashi 7, sushi-rice 6, teriyaki-glaze 6, quick-pickles 7 (Basics3PlayTest: 16 steps in 16 lessons).
- Voices: D:\tts-fix (manifest.json 2026-11-21 03:51, the approved breathiness fix) copied over the repo at its mirrored paths:
  22,637 clips replaced (Liam 14,738: 307 bundled, 14,431 hosted; Claire, Sienna, Rory 2,633 each); the 2 orphans (no output)
  and the clips with no source untouched. New Liam lines, the breath-fixed renders in D:\tts-fix\new (qwen_gap236: cook-variety's
  984 takes; qwen_gap236b: cook-basics3's 1,563), installed by install_232.py's rule: an unclean sweet take is skipped unless
  Whisper heard it exactly (61 skipped; the flirty take plays at Sweet), the rest copied into male_us/course (2,486), then
  `stage_coach_audio.py --sort` with SpokenGroupsTest.exportTheGroups' export: 2,482 hosted, 4 bundled (knife-cuts' openers).
  Manifest hosted/coach/male_us/course/audio.json cc105f45 -> 0e1fdc02 (19,516 takes, 378.2 MB; kitchen pack 795 -> 1,085).
  Installed though Whisper heard them otherwise: 3 homophones (roux, cornflour, Veloute) and 4 low-voice lines that drop a
  phrase (720947aa79023803 "good company", 2447fda14ccc1627 "and entirely good", 3b1a13dcdfad7c60 "a little honey at the end",
  969a74897869743a a paraphrase): re-record candidates. cooking_gap.py: 14,356 lines, 14,294 voiced; scripts/liam_cooking_gap.json
  63 rows (the bearnaise step and its `_s`, the 61 skipped sweet takes).
- Voice packs (Claire, Sienna, Rory): rebuilt by scripts/voice_packs.py (upload/voices/*.zip). A phone with a complete pack
  (VoicePacks.OK) never downloads it again and the pack has no version, so the fixed takes reach only new downloads until a pack
  version (or a new marker) is added.
- Step photos: step_photos.py rerun, 877 steps, 609 host photos (252 before): every step with art/steps/step-<id>-<i>.webp shows
  it, the about 326 older ones and the basics3 ones so far (beurre-blanc 11, peppercorn-sauce 10, bearnaise 7, veloute 3).
  StepMediaTest 252 -> 609. The script now also copies art/covers-basics3/skill_<id>.webp into res/drawable-nodpi and prints a
  cover recipeArt does not name yet; beurre-blanc and peppercorn-sauce on their own covers. A new photo needs only an upload and a
  rerun (a new path). A redone photo under a name already uploaded does not: Media.kt keeps a host file by its path and never
  asks again, so the 32 redone on 2026-11-20 (on the host with other bytes) reach only phones that never showed them; a cover
  needs its recipeArt line and an APK.
- Upload folder (not committed, /upload/ in info/exclude), at the bucket's paths: coach/male_us/course (16,913 takes and
  audio.json, upload the takes first), cooking/steps (389: 357 new, 32 redone; cooking-steps.txt / .json list them), voices
  (3 zips, for wherever VOICE_PACK_URL points). Checked against the live host by HEAD and ETag.
- Version 2.36.0 (70); What's new in Extras.WHATS_NEW (two lines).
- Tests: keyless (`-Psharpears.afterdark=false`) 2,334, only PopPrivateTest fails (no secrets.properties); afterdark
  (`-Psharpears.afterdark=true --max-workers=6`, SHARP_EARS_MEDIA set) 2,417, 2 failed, both allowed: PopPrivateTest and
  CoachRulesTest's "Liam narrates every grown-up line" (missing [fecf74027570d96a] of 1, the bearnaise step, in the gap list).
  Re-pinned for the merge: CookOpenersTest (the 30 basics3 lessons have no openers yet), Basics3PlayTest (taste), StepMediaTest
  (609). APK as 2.35.0's: `assembleDebug` in a worktree with secrets.properties (AFTERDARK from it), 98,939,291 bytes.
- Walk (emulator-5570, Pixel7_API37, `-gpu swiftshader_indirect`, D:\ai\sharp-ears-walk-236): a walk build with
  `-Psharpears.mediabaseurl=http://127.0.0.1:8766/` and adb reverse to a local host that answers from upload/, then
  D:\ai\sharp-ears-media, then the live host, so the new takes and photos were fetched as phones will once uploaded. Seen:
  What's new 2.36.0; Tonight, What should I eat? (every answer, "A drink" greyed with "No dishes yet", the remembered answers,
  14 chicken dishes in groups); the recipe page's opener (recipe, then weekend); Chatty, the first step's opener said from a new
  hosted take ("Small steps. That's the whole secret."); a 6-minute timer with a wait card, the timer bar with two chicken
  timers; the finish with Liam's voice note, stars and Save to Cookbook; the Skills tab "2 of 70 lessons" and shelves 8 to 12;
  Beurre blanc from its own cover, its own step photos from the host, the taste card at step 7, its finish. No crash.
- Open: Liam's render of needs_recording_236.json; openers for the 30 basics3 lessons (none written; CookOpenersTest leaves them
  out, they draw the moment's bags); the 61 sweet takes; the 4 re-record candidates; the remaining basics3 photos and covers
  (rerun step_photos.py); the voice-pack version.

## 2.36.0 follow-ups: pack versions, hashed step photos, the basics3 openers (2026-11-21, branch `cook-236`; version unchanged, APK not rebuilt)
- Voice-pack versions (supersedes "Voice packs" above). VOICE_PACK_URL is `<MEDIA_BASE_URL>voices/` (the r2.dev host). Until
  now a phone kept a pack for good once its `.ok` marker was written. scripts/voice_packs.py now writes, beside `<voice>.zip`,
  `<voice>.<h>.zip` (h = 8 hex of the zip's sha1) and `packs.json` {"packs": {"<voice>": "<h>"}}. VoicePacks (afterdark):
  `download` reads packs.json first and fetches `<voice>.<h>.zip`, keeping h in `coach/<voice>/.version`; `checkForUpdates`
  (CoachHost.open, once a start, unmetered only) fetches packs.json and downloads again every complete pack whose version is
  not the host's (a pack from before has no .version, so it updates once); `install` unzips into `coach/<voice>.part` and swaps
  it in whole (old pack to `.old`, deleted after), so the old pack talks until the new one is in and a bad download changes
  nothing; `recover` puts back a swap cut short. Safe both ways: an app from before 2.36.0 never asks for packs.json and still
  downloads `<voice>.zip`, which the script keeps writing as the newest pack; this app on a host without packs.json (404) falls
  back to `<voice>.zip` and updates nothing. Upload the zips first, packs.json last. Test: VoicePackVersionTest (4).
- Step photos under hashed names when redone (supersedes the "redone photo" note above). A phone keeps a host file by its path
  and never asks again (Media.kt), so step_photos.py names a photo `step-<id>-<i>.<h>.webp` (h = 8 hex of its sha1, as
  cooking/clips does) when its bytes are not the ones its plain name was first published with. scripts/step_photos_hosted.json
  keeps that first hash per plain name: seeded with the 252 on the host (220 hashed from art/steps, their ETags matched; the
  32 redone ones downloaded from the host and hashed), and a photo new to it is entered at its current bytes (it goes up
  under its plain name). So an unchanged photo keeps its name, and any later redo gets a new one with a rerun. The 32 redone
  photos are now hashed names; an old app keeps the plain names and the old bytes there (not overwritten). StepMediaTest
  allows the optional `.<h>`. upload/cooking/steps: 389 files (357 plain new, 32 hashed), none to overwrite.
- Openers for the 30 basics3 lessons, four each (120), in openers.json, to cook-variety's rules (name the dish, no time of day,
  no exclamation, no "first time"); facts checked against each lesson's ingredients and steps. CookOpenersTest again covers
  every bundled and library id (182). Their coach rows (120, cooking_gap.py's clean register) appended to coach_cooking.json.
- scripts/needs_recording_236.json, one render for everything still wanted: 187 rows in the gap-file shape (render by "file",
  else key): the 120 openers, bearnaise's reworded step and its `_s`, the 61 sweet takes skipped at install, and the 4 takes
  that drop or reword a phrase (720947aa79023803, 2447fda14ccc1627, 3b1a13dcdfad7c60, 969a74897869743a; marked "redo").
  scripts/liam_cooking_gap.json: 183 rows (all but the 4 redos, which are recorded).
- Tests: keyless 2,334, only PopPrivateTest fails; afterdark 2,421 (VoicePackVersionTest's 4 new), 2 failed, both allowed:
  PopPrivateTest and CoachRulesTest's "Liam narrates every grown-up line" (the bearnaise step). One opener first read "...
  dinner is halfway done", which the recogniser takes for "done" (CookOpenersTest); reworded before its row was kept.

## 2.36.0 release prep: re-recorded lines, the 236c render, the last basics3 photos (2026-11-22, branch `cook-236`; cook-video fast-forwarded to it; version 2.36.0 (70))
- Re-recorded breathy lines (D:\tts-fix manifest.json entries with source "rerecord", 226, made 2026-11-21 06:44; the earlier
  fixed copies in D:\tts-fix\rerecord\backup) copied over the repo: Claire 14, Sienna 11, Rory 8 (afterdark course), Liam 193
  (run_h08 bundled; 192 hosted: 133 re-records of fixed takes, 59 of the 2.36 new lines). Voice packs rebuilt (voice_packs.py):
  female_us 6bb748da, female_au 1c950b2f, male_irish b9463462 (the build's dc912f1c, e12de359, b0d43053 never went up; dropped).
- Liam's render of needs_recording_236.json (D:\tts-liam\qwen_gap236c, 187 lines, old post processing) through the breath fix:
  D:\tts-fix\scripts choose.py and process.py now take `--new236c` (process.py: only that render); choose.py switched 68 of 187
  takes (fixlib's rule with the veto); process.py ran with `--cpu` (the GPU was in use) into D:\tts-fix\new\qwen_gap236c.
  Installed by the 2.32 rule (scratchpad w/install_236c.py): 132 new (the 120 basics3 openers, bearnaise's reworded step and its
  `_s`, 10 more sweet takes) and the 4 redo takes replaced; 51 sweet takes skipped (unclean, Whisper never heard them exactly).
  `stage_coach_audio.py --sort` (a fresh SpokenGroupsTest export): all 132 hosted; manifest 0e1fdc02 -> 63ebdaab, 19,648 takes,
  380.4 MB, kitchen pack 1,085. cooking_gap.py: 14,476 lines, 0 missing; liam_cooking_gap.json 51 rows (the skipped `_s`).
- Whisper checks: faster-whisper's BatchedInferencePipeline with int8 on the CPU drops opening words of these short clips (it
  heard "with no trace of yolk..." for "A clean bowl with no trace..." in both the old post and the breath-fixed copy of the same
  take). Unbatched float32 heard every one of the 187 outputs whole, the 4 redos and the 4 takes they replace whole too ("tray bake" aside):
  the 2.36 "drops a phrase" flags came from the batched check. Listen candidates (not phrase drops): 582a9ac1147b05cc "Knead" is
  heard as "Can eat"/"Add", 2c9d74637e60fd1b "Nuoc cham", 27f476f6ac86ad7f and c12ffda8b1fbe16f "stock" as "stalk".
- Step photos: step_photos.py rerun, 652 host photos (43 new: bearnaise 3 more, veloute 7 more, brown-sauce 9,
  mushroom-cream-sauce 8, red-wine-reduction 8, brown-beef-stock 8); covers for veloute, brown-sauce, red-wine-reduction,
  mushroom-cream-sauce and bearnaise in res/drawable-nodpi and recipeArt (brown-beef-stock has no cover yet). StepMediaTest 652.
- Upload folder (upload/, checked against the live host 2026-11-22; nothing from 2.36 was up yet): cooking/steps 432 (12.6 MB),
  coach/male_us/course 17,045 takes (323.4 MB) and audio.json, voices 6 zips (334.4 MB) and packs.json; UPLOAD.md has the order,
  RELEASE-NOTES.md the notes.
- Build in cook-video (its own secrets.properties): `assembleDebug`, 99,103,959 bytes, 125 male_us course takes bundled, no other
  voice's course. Tests there: keyless (`-Psharpears.afterdark=false`) 2,334, all pass; afterdark (`-Psharpears.afterdark=true
  --max-workers=6`, SHARP_EARS_MEDIA set) 2,421, all pass (2 skipped each).
- Open: the 51 skipped sweet takes (scratchpad w/install_236c.json), a brown-beef-stock cover, the rest of the basics3 photos.

## 2.36.1: basics3's own step photos and covers (2026-11-22, branch `cook-video` from 2.36.0 3bf1dbf39, versionCode 71)
- All 277 basics3 step photos and all 30 covers accepted in art/steps and art/covers-basics3. step_photos.py rerun: 877
  steps, 855 host photos (652 before; 203 new, every one a basics3 photo; no redone photo, so no new hashed names). The 23
  covers not yet in res copied to res/drawable-nodpi; recipeArt (PantryPicker.kt) now names skill_<id> for all 30 (the 23
  borrowed lines replaced). StepMediaTest 652 -> 855, plus theBasics3LessonsHaveTheirOwnPhotosAndCovers (every step its
  own step-<id>-<i>, a cover file each, 30 distinct recipeArt).
- Upload folder upload-2361/ (not committed, in info/exclude): HEAD and ETag check of all 24,285 hosted files the app needs
  (855 step photos, Liam's 19,648 takes and audio.json, the narrator's voice/ takes and audio.json, the 6 voice zips): the
  whole 2.36.0 set is up and matches; only the 203 new step photos are missing (4.8 MB). r2.dev drops connections above a
  few parallel HEADs: retry what does not answer at 4 threads. UPLOAD.md and RELEASE-NOTES.md there.
- Version 2.36.1 (71); What's new in Extras.WHATS_NEW (one line).
- Tests: keyless (`-Psharpears.afterdark=false`) 2,335, all pass; afterdark (`-Psharpears.afterdark=true --max-workers=6`,
  SHARP_EARS_MEDIA set) 2,422, all pass (2 skipped each). APK `assembleDebug`, 99,731,058 bytes.
- Walk (emulator-5570, swiftshader, walk build with `-Psharpears.mediabaseurl=http://127.0.0.1:8766/`, local host from
  upload-2361, then D:\ai\sharp-ears-media, then live; D:\ai\sharp-ears-walk-2361): What's new 2.36.1; Skills shelves 8 to 12,
  every card on its own cover; Dashi and Fresh egg pasta, steps 1 to 3 (and 4 fetched) from their own photos off the local
  host. No crash.

## cook-lunch: a "lunch" kind of dish (2026-11-23, branch `cook-lunch` from cook-video 2.36.1 f79b500fe; version not bumped)
- Roy asked for 15 lunch recipes; this branch is the app side (the recipes go on the media host's library). `Recipes.CATEGORIES`
  is now `breakfast, lunch, dinner, side, snack, dessert, drink` (the day's meals in order, then the rest): Recipes.parse and
  TrendingManifest.parse accept "lunch"; the order drives Trending's chips, Tonight's kind shelves and the picker's kinds.
- Where it shows: Tonight's kind shelves "Breakfast", "Lunch", "Dinners", "Sides"... (`Kitchen.shelfTitle`); card, recipe page
  and Cookbook label "Lunch" (`categoryLabel`); "What should I eat?" kind "Lunch" (Picker KIND_LABELS), the main-thing question
  asked as for a dinner (only a dessert or a drink skips it), and the time of day suggests (outlined, moved first) breakfast
  before 11:00, lunch 11:00 to 15:59, dinner from 16:00 (`Picker.suggestedKind`; 2.27 suggested none at midday); the finish
  "Lunch's ready" (`dishFinishTitle`). Plan my week offers lunches after the dinners (`Kitchen.plannable`, PLAN_KINDS; a lunch
  row says "Lunch, 20 min"), and Tonight's line says "N meals planned" once a lunch is among them (`Kitchen.planWord`).
- Coach: a lunch is handled as a breakfast or a dessert is (K-09): no DINNER_START opener on its page, the stars line at the
  finish in place of DINNER_DONE, no "Dinner's ready" status row. No new recordings needed. Afterdark cook notes: a note that
  speaks of dinner (16 of 60, among them first-cook and every cook-N) now waits for a dinner after any cook that is not one
  (2.32.0 did this for skill lessons only; `CookNotes.pick(notDinner)`), so a lunch, breakfast or dessert hears the next plain
  note and the milestone stays due.
- Older versions: TrendingManifest.parse reads each entry in its own runCatching and leaves out one whose category it does not
  know; the others stand (TrendingTest). So a "lunch" entry in recipes/library.json (or trending.json) is dropped alone on
  2.36.1 and earlier, never the whole library. Its recipe.json is never asked for (it would fail Recipes.parse alone if it
  were), and TrendingCache.refresh prunes its folder as one not in the manifest. Safe to stage lunch recipes before 2.37.0 ships.

## 2.37.0: Lunch and the library's batches 5 to 8 (2026-11-23, branch `cook-video` from 2.36.1 f79b500fe, versionCode 72; pre-release)
- cook-lunch (378bec6d6) fast-forwarded in (cook-video had no commits past its base).
- Library: the 98 recipes of `Claude Code\recipes\batches.json` lists 5 to 8 (PLAN-b5-b8.md: 15 lunches, 25 drinks, 12 each of
  desserts, sides, snacks and breakfasts, 10 dinners). Their manifest entries (list.json entries 101 to 198, in list order, which
  is batch order) appended to recipes.json (198). `python scripts/stage_library.py` (from cook-video, no -I) staged
  D:\ai\sharp-ears-media: 198 recipes, 198 talk files, 1,097 clips (none for the new 98: no picks yet); library version
  2026-11-23-f7cc824e (7,242 files, 736.4 MB). Photos were still arriving (photos.py accept): at the last run 12 of the 98
  covers were in, so 86 cards show the stand-in below, and 910 of the new recipes' 1,022 steps show a stand-in photo.
- No cover yet (new in stage_library.py): a recipe folder without cover.webp no longer stops the script. Its manifest "photo" and
  every step that would show the cover name `recipes/stand-in.webp`, a copy of res/drawable-nodpi/tile_cooking.webp (the tile
  Tonight draws for a dish with no photo). Never staged as cover.webp: Media.kt keeps a host photo by its path and never asks
  again, so a stand-in under the real name would stick on phones. When the cover lands (photos.py accept), a rerun names
  recipes/<id>/cover.webp, a new path. UPLOAD.md lists the recipes with no cover. LibraryTest takes either photo.
- Coach rows: stage_library.py appended the 992 new step rows; cooking_gap.py (below) appended 4,237 more (the new recipes' chat,
  ask and needs lines and the 392 openers, its clean register): coach_cooking.json 10,451 -> 15,680 rows. Kept; they ship.
- Openers: four per new recipe (392) in openers.json (280 ids, 1,120 lines), drafted by Sonnet agents per batch against each
  recipe.json and cook-variety's rules (a checker on top of CookOpenersTest's: no meal or time-of-day word, no command word such
  as next/done/again/help, ASCII, no digits), then read through and one line reworded. CookOpenersTest covers every bundled and
  library id again (280); test/resources/library/library.json is the staged 198-entry manifest (LibraryTest: 198 entries, 15
  lunches).
- Recording list: CookingVoiceTest.exportTheLines (COOK_RECIPES = the library and trending/2026-W45) and cooking_gap.py: 19,705
  lines and notes, 14,425 voiced. scripts/liam_cooking_gap.json 51 -> 6,272 rows (the 51 old skipped `_s` takes kept).
  scripts/needs_recording_237.json: the 6,221 rows the new content needs, gap-file shape (render by "file", else key), every
  one from a batch 5 to 8 recipe: 992 steps and their 992 `_s` takes, 3,046 chat, 582 ask, 217 needs (the "This serves..."
  lines), 392 openers. Until Liam's render lands, these lines are shown, not said, with the coach on.
- Version 2.37.0 (72); What's new in Extras.WHATS_NEW (two lines).
- Tests: keyless (`-Psharpears.afterdark=false`) 2,338, all pass; afterdark (`-Psharpears.afterdark=true --max-workers=6`,
  SHARP_EARS_MEDIA set: 198 staged recipes read, every photo there) 2,426, all pass (2 skipped each). APK `assembleDebug`,
  100,049,606 bytes; pre-release (Liam's lines and most photos to come). Not pushed, not uploaded.
- Open: Liam's render of needs_recording_237.json (and the 51 old `_s`), then stage_library.py and stage_coach_audio.py --sort;
  the new recipes' photos (accept, rerun stage_library.py, upload what changed) and step clips; the upload of
  D:\ai\sharp-ears-media.

## cook-safety: the QA audit's content fixes (2026-11-25, branch `cook-safety` from 2.37.0; not released, nothing recorded or uploaded)
- Source: sharp-ears-audit content.md and lines.md. Every spoken line that changed is a row of sharp-ears-audit/rerecord.jsonl (recipe, where,
  kind, old, new, spoken words, key, why; `replaces_existing_take` = same key, the coach's added words changed, so the old take must be
  overwritten; `spelling only` = same sound, copy the take to the new key). Display-only changes (allergens, minutes, timers, ingredient
  amounts) are in sharp-ears-audit/content-changes.md. The library's 198 recipes were edited in `Claude Code\recipes` (not a git repo);
  `stage_library.py` rebuilds the media host from them.
- A changed plain line is a new key (`SpokenCatalog.key`): its coach row replaced the old one in coach_cooking.json (and the library recipe's
  coach.json) and a row for it went into scripts/liam_cooking_gap.json, so CookingVoiceTest (afterdark) still lists what is unrecorded.
  A coach-words-only change (chuckle tag off a safety line, "Slow hips") keeps the key: its take is recorded, so it is not in the gap list.
- Content: raw poultry and mince dinners say 74 C / 165 F (71 C / 160 F for beef and pork mince) with a no-thermometer fallback in chat and a
  wash-hands-and-board step; smash burgers by time (a minute and a half a side) plus a probe reading, not colour; allergens on the 12
  dinners; alcohol on wine, ale and mirin dishes, caffeine on masala-chai, "most of the alcohol" not "cooks off"; one third full and never
  leave hot oil alone in the text of every deep-fry; cooling and use-within lines for rice and lunchbox food; one runny-egg line in 13 dishes.
- Code: `engine/cooking/SpokenAmounts.kt`. `needs()` gave the voice `spokenTheory(caption)`, which turns "1/2" into "1 2" (the music rule for
  "4/4"): 39 what-you-need lines said "1 2 teaspoon" or "1 1 2 tablespoons" (7 of them the latter). `Scene.say` of a what-you-need scene is now `spokenAmounts` (words:
  "one and a half", "half a teaspoon", "a quarter of an onion") and `spokenMinutes` (2 hours and up in hours); the caption keeps the digits.
  SpokenAmountsTest pins it for every bundled recipe. This changes 73 what-you-need scene lines (68 of the 280 recipes + 5 of Trending W45) and 17 whole-step what-you-need texts that changed with an ingredient list.
- Tests: packs-spoken-keys.txt regenerated (bundled step and what-you-need keys changed, the only legitimate cause); deep-frying step 6 is now 360 s so
  its checkIn is 120 (CourseContentTest, BasicsTest).
- Afterdark tests (`-Psharpears.afterdark=true`, targeted Cook/Coach/Heat/Notes/Spoken/Packs/Course/Basics, 334): all pass except
  CoachRulesTest.theCourseFilesAreTheCatalogsGrownUpLines and CookAudioTest.everyHostedLineIsAskedForByALessonARecipeOrAPack, which fail on
  purpose until the old takes of the replaced lines are deleted (the `old_key` of every rerecord.jsonl row; about 195 hosted takes and the
  note's): they are the takes of lines that no longer exist. heat.json re-keyed for the two bag lines whose words changed (the tease-company
  reaction, the "You smell like dinner now" note). Keyless: 2,343 tests, 1 failed (PopPrivateTest, which fails on any keyless checkout by design).

## 2.38.0 cook-238: cook-step (with cook-audit), cook-safety, cook-find and cook-hello merged (2026-11-25, branch `cook-238` from cook-step 3aba87879, versionCode 73; not pushed, not released)
- Merges, in order, real merge commits: cook-safety (98a04b284), cook-find (b35d6ebe3), cook-hello (b4e4f4ba0, the Liam offer ab8c60cac kept). No
  textual conflicts: Extras.kt in both doors and Tonight.kt merged hunk by hunk (speakerName and phonesOnly beside helloShown and KitchenHello; the
  hello row above Tonight's plan, search, filters and pick). Git followed cook-hello's rename of coach_cooking.json to app/src/afterdark/coach/, so
  the file there holds cook-safety's edited rows.
- Fix f8a82b6cf: cook-safety left lemon-garlic-chicken-beans (no allergen) without an "allergens" field, which cook-find reads as unlabelled
  (hidden by every allergen filter, "Allergens not listed" on its page). It carries `"allergens": []` now; DishFiltersTest's "the bundled dishes
  carry no label today" half pins the merged truth (all 12 dinners labelled, none unknown under a filter).
- Version 2.38.0 (73); What's new in Extras.WHATS_NEW (three lines: finding a dish, during a cook, safer recipes).
- Tests: default 2,456, 1 failed (PopPrivateTest, by design); afterdark 2,551, 3 failed (PopPrivateTest, and cook-safety's
  CoachRulesTest.theCourseFilesAreTheCatalogsGrownUpLines and CookAudioTest.everyHostedLineIsAskedForByALessonARecipeOrAPack, red until the
  old takes of the replaced lines are deleted). APK assembleDebug: default 88,927,897 bytes, afterdark 97,274,183 bytes; neither holds
  assets/cooking/coach_cooking.json, both hold assets/cooking/swaps/substitutions.json. Release notes draft: sharp-ears-audit/NOTES-2.38.0.md.
- Public build (walk-238): `scripts/build-public.ps1` builds the release-style APK (assembleDebug, `-Psharpears.afterdark=true`,
  `-Psharpears.mediabaseurl=https://pub-7518ad1cba3b4747815b445b25704d47.r2.dev/`, `-Psharpears.posthog=false`) with no keys. It refuses to
  run while secrets.properties is in the worktree root (`-AllowSecrets` overrides, for a private build only), then counts key-shaped strings
  in classes*.dex (sk-or-v1-, xkeysib-, phc_: all must be 0), checks the media URL is in the dex, prints versionName/versionCode (aapt2) and
  copies the APK to build/public/sharp-ears-<versionName>.apk (or `-Out`). The mediabaseurl property sits in defaultConfig, so it holds for
  every build type ("debug builds only" in build.gradle.kts is about plain-http localhost hosts); VOICE_PACK_URL falls back to <host>voices/.

## 2.39.0 voice-flow: Liam says the feedback, no robot fill-in, steady reactions (2026-11-27, branch `voice-flow` from cook-238 2.38.3 a1afea4b1, versionCode 77; not pushed, not released)
- Roy (grown-up, coach Liam on): the in-lesson feedback ("you were 151 ms behind") came in a robot voice, not Liam's, and his tone jumped
  between scenes. A separate GPU job re-records Liam's lesson narration with a steady tone; this branch is the code side.
- 1. Finite spoken feedback. engine/Feedback.kt `feedbackLine` decides a `Verdict` once; `FeedbackWords` writes it twice: the screen keeps
  the numbers ("73 percent, and you need 80. A little late: you were 151 ms behind on average. Play it again."), the voice says a fixed
  sentence ("Not quite there yet. A little late: you were behind the beat. Play it again."). Timing is "ahead of"/"behind the beat", a
  note missed twice or more is "You keep missing middle C." (spokenFeedbackNote, 17 names), a pass with a percent "Passed.", retries
  "one note"/"a few notes needed a second try". The MIDI steps (`FeedbackWords.midiStep`: "Watch the pedal changes." / "Watch how loud
  each note is."), chess (`ChessWords.puzzlesLine`/`reachLine`: "All solved. A few wrong moves on the way.") and the rhythm game
  (engine/ear/RhythmGame.kt `RhythmWords`: "Good. Note three came late.", "You tend to tap a little early."; the spot-on line as before)
  say no live number either. `SpokenCatalog.feedback()` lists every such sentence (FeedbackWords.spokenLines + ChessWords.spokenLines +
  RhythmWords.spokenLines) and `all()` includes it, so coach_bank.py keeps their takes; SpokenGroupsTest.exportTheGroups names them
  "feedback" (stage_audio.py files that group under pack:common). PerformTiming's lines and the song recap are shown, never said, so
  they keep their numbers; Sight-read's "Done: N seconds" (not a lesson) still has one.
- Render list: build-notes/feedback_lines.json, [{key, text}], 235 sentences Liam has not recorded (CoachRulesTest
  theFeedbackLinesLiamHasNotRecordedAreInTheRenderList; rewrite it with FEEDBACK_LINES_OUT=<file>). The pup's (Kokoro) takes of them
  wait for the next render_voice.py run: SpokenCatalogTest lets only these lines go without one (`pupPending`); until then a grown-up
  without the coach hears them from the on-phone model, as before.
- 2. No robot fill-in. 2.27.2's kitchen rule now covers every lesson and theory lesson: `Voice.narrateOnly(lines)` (was the
  `narratedOnly` flag) takes what is open: LessonScreen hands `SpokenGroups.probes(lesson)` (its first 3 own lines; a dish still
  COOK_ALONG), TheoryScreen the theory lesson's (Watch, Quiz, Done). World.narratedOnly is true when the coach has one of them recorded
  for this grown-up (Extras.narration), so a voice whose pack lacks a subject leaves it to the normal voice as before. Then any line he
  has not recorded is shown, not said ("voice: shown, not said (no coach narration)"). A dropped line never sets `speaking`, so the
  waits (autoStart, Quiz, the coach's turn) go on; Explainer gives a silent scene its reading time (Voice.silent). Kids: unchanged.
- 3. Steady reactions. afterdark CoachRules.kt `CoachMoments.IN_FLOW` (step_passed, mistake, nudge, hard, steady, recovery, the run
  banks) draw only the soft lines: `steady()` leaves out the 2.25.0 tone takes (`toneTake`: "<moment>_tNN"), keeps the "_hNN" heat
  takes for the dial, and never empties a pool. start, finish, stars2/3, streak, halfway, hard_passed, comeback, goodnight and focus keep
  the livelier ones. Same bag keys, so the shuffle rounds and history carry on.
- Tests: FeedbackTest (+2: no-number pass/fail/slip lines; 20,000 random runs all land in spokenLines), RhythmTest (+1 random taps, the
  ms assertion now the fixed sentence), PuzzlesTest (+1), VoicePolicyTest (+2: a lesson the coach narrates; the wiring), SpokenGroupsTest
  (+1: feedback in the catalog, no live numbers), CoachRulesTest (+2: in-flow moments keep to the soft lines; the render list). The
  packs-spoken-keys.txt snapshot gains the 235 keys (no line removed). Afterdark 2,577, 3 failed, all as at 2.38.0: PopPrivateTest (by
  design), CoachRulesTest.theCourseFilesAreTheCatalogsGrownUpLines (stops at an old orphan take, 0003796a3f8a39fb; past it, it will
  also name the 235 feedback lines until Liam's takes land), CookAudioTest.everyHostedLineIsAskedForByALessonARecipeOrAPack (195 hosted
  lines nothing asks for). Default 2,480, 1 failed (PopPrivateTest). NarrationQueueTest's timing test failed once under the full run's
  load and passed alone. Not built, not walked on an emulator or a phone, not pushed.
- Open: a lesson step whose instruction is shown, not said, starts by itself after 700 ms (PlayerScreen autoStart), as with the voice
  off. Ear training, chord games, sight-reading and Practice today are not under the rule (they still fall back to the pup / phone).
