package com.bigpapituna.sharpears.engine.strings

import com.bigpapituna.sharpears.engine.CourseLesson
import com.bigpapituna.sharpears.engine.CourseLevel
import com.bigpapituna.sharpears.engine.Exercise
import com.bigpapituna.sharpears.engine.Practice
import com.bigpapituna.sharpears.engine.Step
import com.bigpapituna.sharpears.engine.StepKind
import com.bigpapituna.sharpears.engine.pop
import com.bigpapituna.sharpears.engine.rhythm
import com.bigpapituna.sharpears.engine.scene
import com.bigpapituna.sharpears.engine.theory.Mood
import com.bigpapituna.sharpears.engine.theory.FretFrame
import com.bigpapituna.sharpears.engine.theory.Scene
import com.bigpapituna.sharpears.engine.theory.Strum

/*
 * The guitar course (2.20.0): 24 lessons in five levels, in the notation and shape of engine/Course.kt. Standard tuning,
 * E2 A2 D3 G3 B3 E4 from the sixth string to the first. Range E2 to G5, nothing outside it. Everything is the strumming
 * hand's, so every exercise is Practice.RIGHT. Chords are written as the strings that ring, low to high; a string that is
 * not strummed is left out ("x" in a chord chart), so a chord's first note is the string the strum starts on.
 */

private fun lesson(id: String, title: String, summary: String, vararg steps: Step) = CourseLesson(id, title, summary, steps.toList())
private fun read(vararg scenes: Scene) = Step(StepKind.READ, scenes.joinToString(" ") { it.caption }, scenes = scenes.toList())
private fun listen(text: String, ex: Exercise) = Step(StepKind.LISTEN, text, ex)
private fun play(text: String, ex: Exercise) = Step(StepKind.PLAY, text, ex)
private fun memory(text: String, ex: Exercise) = Step(StepKind.FROM_MEMORY, text, ex)
private fun perform(text: String, ex: Exercise) = Step(StepKind.PERFORM, text, ex)

/** An exercise for the strumming hand; [lines] turns the beat lines on for rhythm-first lessons. */
private fun ex(right: String, bpm: Double, beats: Int = 4, lines: Boolean = false) =
    Exercise(right = right, bpm = bpm, practice = Practice.RIGHT, beats = beats, beatLines = lines)

/** [n] strums of [chord], each [len] beats. */
private fun strum(chord: String, n: Int, len: String = "1") = List(n) { "$chord:$len" }.joinToString(" ")

/** A caption over words that pop in one by one, each with the notes it sounds (an empty string is silent). */
private fun say(caption: String, vararg items: String, notes: List<String> = emptyList(), small: String? = null, ms: Int = 700, mood: Mood = Mood.EXPLAIN) =
    scene(caption, pop(*items, notes = notes, stepMs = ms, small = small), mood)

private const val LISTEN_FIRST = "Listen first. Watch the notes fall and hear how it sounds."
private const val YOUR_TURN = "Your turn. The notes wait for you, and each one shows its string and fret."
private const val FROM_MEMORY = "Once more, from memory. The names are hidden now."
private const val PASS = "Score 80 percent to pass."

// packs-visuals: the scenes' pictures, on the guitar's neck (Neck.kt counts strings from the floor, "1:3" the thin e string's third fret).
private val NECK = Neck(Instrument.GUITAR)
private val D = Strum.DOWN
private val U = Strum.UP
private val NO = Strum.NONE
private fun at(spec: String, label: String? = null, strum: Strum = Strum.NONE) = NECK.at(spec, label, strum)
private fun ch(name: String, label: String? = null, strum: Strum = Strum.DOWN) = NECK.chord(name, label, strum)
private fun chords(vararg names: String) = NECK.chords(*names)
private fun neck(vararg frames: FretFrame, ms: Int = 1100) = NECK.board(*frames, ms = ms)

// The chords, as the strings that ring from the lowest string to the highest (frets in the comments, x = not strummed).
// ponytail: the easy open voicings only; barre chords (F, B7) come with a later level.
private const val EMIN = "E2+B2+E3+G3+B3+E4"   // 022000
private const val AMIN = "A2+E3+A3+C4+E4"      // x02210
private const val DMAJ = "D3+A3+D4+F#4"         // xx0232 (D major)
private const val GMAJ = "G2+B2+D3+G3+B3+G4"    // 320003 (G major)
private const val CMAJ = "C3+E3+G3+C4+E4"       // x32010 (C major)
private const val E5 = "E2+B2+E3"             // 022xxx
private const val A5 = "A2+E3+A3"             // x022xx

private val HOLDING = CourseLevel("gtr-holding", "Holding it", "How to hold the guitar, what its six strings are called, and how to tune them.", listOf(
    run {
        val e = ex("E4:1 r:1 E4:1 r:1 E4:1 r:1 E4:2", 60.0, lines = true)
        lesson("gtr-hold", "Hold it comfortably", "Sitting tall, with the guitar resting on your leg.",
            read(
                say("Sit near the front of a chair with your feet flat, and rest the waist of the guitar on your right thigh. The neck points a little up.",
                    "Front of the chair", "Guitar on your thigh", "Neck a little up", mood = Mood.POINT),
                scene("Your right forearm rests over the top edge of the body, and your hand floats over the sound hole.", neck(at("6:0 5:0 4:0 3:0 2:0 1:0", "Hand over the sound hole", D), at("6:0 5:0 4:0 3:0 2:0 1:0", "Forearm on the edge", D), ms = 1400), Mood.EXPLAIN),
                say("Your left thumb sits behind the neck, about halfway across, and your fingers curve over the strings like a claw.", "Thumb behind", "Fingers curved", mood = Mood.POINT),
                say("Nothing should hurt or strain. If your shoulders creep up, let them drop and take a breath.", "Shoulders down", "Breathe", mood = Mood.CHEER)),
            listen("Listen to the open first string, the thinnest one, four times.", e),
            play("Pluck the open first string with your thumb or a pick and let it ring. Nothing is pressed with your left hand yet.", e),
            perform("Pluck on every other beat and keep your hand loose. Two bars of clicks count you in. $PASS", e))
    },
    run {
        val e = ex("E2:1 A2:1 D3:1 G3:1 B3:1 E4:3", 60.0)
        lesson("gtr-tune", "Tune the six strings", "Match each string to its note: E, A, D, G, B, E.",
            read(
                scene("A guitar has six strings. From the thickest, nearest your face, to the thinnest, they are E, A, D, G, B and E.", neck(at("6:0", "E"), at("5:0", "A"), at("4:0", "D"), at("3:0", "G"), at("2:0", "B"), at("1:0", "E"), ms = 750), Mood.POINT),
                scene("Say Eddie ate dynamite, good bye Eddie to remember them.", neck(at("6:0", "Eddie"), at("5:0", "Ate"), at("4:0", "Dynamite"), at("3:0", "Good"), at("2:0", "Bye"), at("1:0", "Eddie"), ms = 750), Mood.PLAY),
                scene("Strings are numbered from the thinnest. The thin E is the first string, and the thick E is the sixth.", neck(at("1:0", "First: E"), at("2:0", "Second: B"), at("3:0", "Third: G"), at("4:0", "Fourth: D"), at("5:0", "Fifth: A"), at("6:0", "Sixth: E"), ms = 750), Mood.EXPLAIN),
                scene("To tune, pluck a string and turn its peg a very little. Tighter goes higher and looser goes lower. Stop when it matches the note you hear.", neck(at("6:0", "Pluck and listen"), at("6:0", "Tighter, higher"), at("6:0", "Looser, lower"), ms = 1300), Mood.POINT)),
            listen("Listen to the six strings from the thickest to the thinnest.", e),
            play("Pluck each string and compare it with the note you heard. Tune any that sound different. A new guitar slips out of tune often, so do not worry.", e))
    },
    run {
        val e = ex("E4:1 B3:1 G3:1 D3:1 A2:1 E2:1 A2:1 D3:1 G3:1 B3:1 E4:2", 60.0, lines = true)
        lesson("gtr-strings", "The open strings", "Pluck all six, up and back, in time.",
            read(
                say("Pluck with the pad of your thumb or with a pick. To hold a pick, pinch it between your thumb and the side of your index finger, with only the tip showing.",
                    "Pinch the pick", "Tip showing", mood = Mood.POINT),
                scene("Open means nothing is pressed. Every open string rings its own note, so you can already play six different notes.", neck(at("1:0", "E"), at("2:0", "B"), at("3:0", "G"), at("4:0", "D"), at("5:0", "A"), at("6:0", "E"), ms = 700), Mood.EXPLAIN),
                scene("Count out loud and pluck once on every beat, from the first string down to the sixth and back. Keep the beat steady.", rhythm(4, "0:1 1:1 2:1 3:1", bpm = 60), Mood.LISTEN)),
            listen("Listen to the strings from the first to the sixth, and back up.", e),
            play("Pluck them in that order. Say each name out loud as you play it.", e),
            perform("Now in time, one string on every beat, down to the sixth and back. $PASS", e))
    },
))

private val NOTES = CourseLevel("gtr-notes", "First notes", "Press a string behind a fret and it sounds higher. A few notes on each string, and a first tune.", listOf(
    run {
        val e = ex("E4:1 F4:1 G4:1 F4:1 E4:2", 60.0)
        lesson("gtr-first-string", "Frets, and the first string", "Your first fretted notes: E, F and G.",
            read(
                scene("Frets are the metal bars across the neck. Press a string behind one and the note sounds higher than the open string.", neck(at("1:0", "Open"), at("1:1", "First fret"), at("1:2", "Second fret"), at("1:3", "Third fret"), ms = 1000), Mood.POINT),
                scene("Press with the tip of a curved finger, just behind the bar and not on top of it. Press until the buzz goes away, and no harder.", neck(at("1:1", "Fingertip"), at("1:1", "Just behind the bar"), ms = 1500), Mood.POINT),
                scene("Fingers are numbered from the index finger: 1 is index, 2 is middle, 3 is ring and 4 is little.", neck(at("1:1", "1 index"), at("1:2", "2 middle"), at("1:3", "3 ring"), at("1:4", "4 little"), ms = 1000), Mood.EXPLAIN),
                scene("On the first string, the first fret is F and the third fret is G. Use your index finger for F and your ring finger for G.", neck(at("1:0", "E, open"), at("1:1", "F, first fret"), at("1:3", "G, third fret"), ms = 1200), Mood.LISTEN)),
            listen("Listen to E, F and G, then back down.", e),
            play("Play E, F, G and back down. Press the first fret for F and the third fret for G, and let go for E.", e),
            perform("The same notes in time, one on every beat. $PASS", ex("E4:1 F4:1 G4:1 F4:1 E4:1 F4:1 G4:1 F4:1 E4:2", 66.0, lines = true)))
    },
    run {
        val e = ex("B3:1 C4:1 D4:1 C4:1 B3:2", 60.0)
        lesson("gtr-second-string", "The B string", "B, C and D on the second string.",
            read(
                scene("The second string is B when it is open. Press the first fret with your index finger and you get C.", neck(at("2:0", "B, open"), at("2:1", "C, first fret"), ms = 1300), Mood.POINT),
                scene("Press the third fret with your ring finger and you get D.", neck(at("2:3", "D, third fret"), ms = 1600), Mood.EXPLAIN),
                scene("Keep a curved fingertip right behind the bar, and let the other fingers hover near the string, ready for the next note.", neck(at("2:1", "Curved tip"), at("2:3", "Fingers hover, ready"), ms = 1500), Mood.THINK)),
            listen("Listen to B, C and D, then back down.", e),
            play("Play B, C, D and back down. $YOUR_TURN", e),
            perform("In time, one note on every beat. $PASS", ex("B3:1 C4:1 D4:1 C4:1 B3:1 C4:1 D4:1 C4:1 B3:2", 66.0, lines = true)))
    },
    run {
        val scale = ex("G3:1 A3:1 B3:1 A3:1 G3:2", 60.0)
        val tune = ex("B3:1 A3:1 G3:2 B3:1 A3:1 G3:2 G3:0.5 G3:0.5 G3:0.5 G3:0.5 A3:0.5 A3:0.5 A3:0.5 A3:0.5 B3:1 A3:1 G3:2", 72.0)
        lesson("gtr-third-string", "The G string, and a first tune", "G and A, then across to B for Hot Cross Buns.",
            read(
                scene("The third string is G when it is open. Press the second fret with your middle finger and you get A.", neck(at("3:0", "G, open"), at("3:2", "A, second fret"), ms = 1300), Mood.POINT),
                scene("Step across to the open second string for B. Now you have three notes in a row: G, A and B.", neck(at("3:0", "G, open third string"), at("3:2", "A, second fret"), at("2:0", "B, open second string"), ms = 1200), Mood.EXPLAIN),
                scene("Played backwards, B, A, G, they start Hot Cross Buns. You can already play the whole tune.", neck(at("2:0", "Hot"), at("3:2", "cross"), at("3:0", "buns"), ms = 900), Mood.CHEER)),
            listen("Listen to G, A and B, then back down.", scale),
            play("Play G, A, B and back down. The B is the open second string. $YOUR_TURN", scale),
            perform("Now Hot Cross Buns. Keep the quick notes in bar three light and even. $PASS", tune))
    },
    run {
        val e = ex("D3:1 E3:1 F3:1 E3:1 D3:2", 60.0)
        lesson("gtr-fourth-string", "The D string", "D, E and F, a little lower.",
            read(
                scene("The fourth string is D when it is open. Press the second fret with your middle finger and you get E.", neck(at("4:0", "D, open"), at("4:2", "E, second fret"), ms = 1300), Mood.POINT),
                scene("Press the third fret with your ring finger and you get F.", neck(at("4:3", "F, third fret"), ms = 1600), Mood.EXPLAIN),
                scene("These notes are lower and rounder than the ones on the thin strings, and they ring for longer. Let each one finish before the next.", neck(at("4:0", "Lower"), at("4:2", "Rounder"), at("4:3", "Let it ring"), ms = 1400), Mood.LISTEN)),
            listen("Listen to D, E and F, then back down.", e),
            play("Play D, E, F and back down. $YOUR_TURN", e),
            perform("In time, one note on every beat. $PASS", ex("D3:1 E3:1 F3:1 E3:1 D3:1 E3:1 F3:1 E3:1 D3:2", 66.0, lines = true)))
    },
    run {
        val e = ex("A2:1 B2:1 C3:1 B2:1 A2:2", 60.0)
        lesson("gtr-fifth-string", "The A string", "A, B and C, the string many chords grow from.",
            read(
                scene("The fifth string is A when it is open. Press the second fret with your middle finger and you get B.", neck(at("5:0", "A, open"), at("5:2", "B, second fret"), ms = 1300), Mood.POINT),
                scene("Press the third fret with your ring finger and you get C.", neck(at("5:3", "C, third fret"), ms = 1600), Mood.EXPLAIN),
                scene("Many chords grow from this string, so it is worth knowing it well. You will meet these frets again soon.", neck(at("5:0", "The A string"), ch("Am", "Am grows from it"), ch("C", "So does C"), ms = 1500), Mood.THINK)),
            listen("Listen to A, B and C, then back down.", e),
            play("Play A, B, C and back down. $YOUR_TURN", e),
            perform("In time, one note on every beat. $PASS", ex("A2:1 B2:1 C3:1 B2:1 A2:1 B2:1 C3:1 B2:1 A2:2", 66.0, lines = true)))
    },
    run {
        val e = ex("E2:1 F2:1 G2:1 F2:1 E2:2", 60.0)
        val both = ex("E2:1 F2:1 G2:1 F2:1 E2:2 r:2 E4:1 F4:1 G4:1 F4:1 E4:4", 60.0, lines = true)
        lesson("gtr-sixth-string", "The low E string", "The lowest notes on the guitar, with names you already know.",
            read(
                scene("The sixth string is the thickest, and its open note is the lowest on the guitar: E.", neck(at("6:0", "E, the lowest note"), ms = 1800), Mood.POINT),
                scene("It has the same shape as the first string. F is the first fret and G is the third fret, only much lower.", neck(at("6:1", "F, first fret"), at("6:3", "G, third fret"), ms = 1300), Mood.EXPLAIN),
                scene("Play the low E and the high E one after the other, and hear the same names a long way apart.", neck(at("6:0", "Low E"), at("1:0", "High E"), ms = 1400), Mood.LISTEN)),
            listen("Listen to E, F and G on the sixth string, then back down.", e),
            play("Play E, F, G and back down on the sixth string. $YOUR_TURN", e),
            perform("Low E, F and G, then the same notes on the first string. $PASS", both))
    },
))

private val CHORDS = CourseLevel("gtr-chords", "First chords", "The open shapes behind most first songs: E minor, A minor, D, G and C, then power chords.", listOf(
    run {
        lesson("gtr-chord-em", "Your first chord: E minor", "Two fingers, all six strings.",
            read(
                scene("E minor, written Em, takes two fingers. Put your middle finger on the second fret of the fifth string, and your ring finger on the second fret of the fourth string.", neck(at("5:2", "Middle: 5th string, 2nd fret"), at("5:2 4:2", "Ring: 4th string, 2nd fret"), ch("Em", null, NO), ms = 1400), Mood.POINT),
                scene("Strum all six strings, from the thickest down to the thinnest. E minor sounds dark and open at the same time.", neck(ch("Em", "All six strings"), ms = 1800), Mood.LISTEN),
                scene("Pluck the strings one at a time first. If one sounds dull, curve your fingertips more so they do not touch the strings beside them.", neck(at("6:0", "Pluck one by one"), at("5:2", "Pluck one by one"), at("4:2", "Pluck one by one"), at("3:0", "Pluck one by one"), at("2:0", "Pluck one by one"), at("1:0", "Curve the fingers"), ms = 650), Mood.THINK)),
            listen("Listen to the E minor chord, strummed and left to ring.", ex("$EMIN:2 r:2 $EMIN:4", 60.0)),
            play("Strum E minor once on every beat. Brush down from the sixth string to the first.", ex(strum(EMIN, 8), 60.0)),
            perform("Four bars of E minor, in time. $PASS", ex(strum(EMIN, 12) + " $EMIN:4", 66.0, lines = true)))
    },
    run {
        lesson("gtr-chord-am", "A minor", "The E minor shape, moved over one string.",
            read(
                scene("A minor, written Am, takes three fingers. Index on the first fret of the second string, middle on the second fret of the fourth string, ring on the second fret of the third string.", neck(at("2:1", "Index: 2nd string, 1st fret"), at("2:1 4:2", "Middle: 4th string, 2nd fret"), at("2:1 4:2 3:2", "Ring: 3rd string, 2nd fret"), ms = 1500), Mood.POINT),
                scene("Start the strum on the fifth string and leave the thickest one alone. The open fifth string is the lowest note of this chord.", neck(at("5:0", "Start on the fifth"), ch("Am", "Skip the sixth"), ms = 1400), Mood.LISTEN),
                scene("Look at your E minor shape: two fingers side by side. The same two fingers have moved one string toward the floor, with the index finger added.", neck(ch("Em"), ch("Am"), ms = 1700), Mood.THINK)),
            listen("Listen to the A minor chord, strummed and left to ring.", ex("$AMIN:2 r:2 $AMIN:4", 60.0)),
            play("Strum A minor once on every beat, starting on the fifth string.", ex(strum(AMIN, 8), 60.0)),
            perform("Four bars of A minor, in time. $PASS", ex(strum(AMIN, 12) + " $AMIN:4", 66.0, lines = true)))
    },
    run {
        lesson("gtr-chord-d", "D", "A small triangle on the thin strings.",
            read(
                scene("D takes three fingers in a small triangle: index on the second fret of the third string, middle on the second fret of the first string, ring on the third fret of the second string.", neck(at("3:2", "Index: 3rd string, 2nd fret"), at("3:2 1:2", "Middle: 1st string, 2nd fret"), at("3:2 1:2 2:3", "Ring: 2nd string, 3rd fret"), ms = 1500), Mood.POINT),
                scene("Start the strum on the fourth string, the open D, and leave the two thickest strings alone.", neck(at("4:0", "Start on the fourth"), ch("D", "Skip the fifth and sixth"), ms = 1400), Mood.LISTEN),
                scene("The triangle feels crowded at first. Keep your wrist low, your elbow in, and every finger standing on its tip.", neck(ch("D", "Low wrist", NO), ch("D", "Fingers on their tips"), ms = 1500), Mood.THINK)),
            listen("Listen to the D chord, strummed and left to ring.", ex("$DMAJ:2 r:2 $DMAJ:4", 60.0)),
            play("Strum D once on every beat, starting on the fourth string.", ex(strum(DMAJ, 8), 60.0)),
            perform("D, in time, with a bar of rest to relax your hand. $PASS", ex(strum(DMAJ, 4) + " r:4 " + strum(DMAJ, 4) + " " + "$DMAJ:4", 60.0, lines = true)))
    },
    run {
        lesson("gtr-chord-g", "G", "A wide shape that rings all six strings.",
            read(
                scene("G takes three fingers, spread wide. Middle finger on the third fret of the sixth string, index on the second fret of the fifth string, ring on the third fret of the first string.", neck(at("6:3", "Middle: 6th string, 3rd fret"), at("6:3 5:2", "Index: 5th string, 2nd fret"), at("6:3 5:2 1:3", "Ring: 1st string, 3rd fret"), ms = 1500), Mood.POINT),
                scene("Strum all six strings. G sounds bright and full, with three open strings ringing in the middle.", neck(ch("G", "Bright and full"), ms = 1800), Mood.LISTEN),
                scene("Pluck one string at a time to check each rings. If the open ones sound muffled, a finger is leaning on them, so stand it more upright.", neck(at("4:0", "Pluck to check"), at("3:0", "Pluck to check"), at("2:0", "Pluck to check"), ch("G", "Fingers upright"), ms = 1000), Mood.THINK)),
            listen("Listen to the G chord, strummed and left to ring.", ex("$GMAJ:2 r:2 $GMAJ:4", 60.0)),
            play("Strum G once on every beat. Check that every string rings before you speed up.", ex(strum(GMAJ, 8), 60.0)),
            perform("G, in time, with a bar of rest to relax your hand. $PASS", ex(strum(GMAJ, 4) + " r:4 " + strum(GMAJ, 4) + " " + "$GMAJ:4", 60.0, lines = true)))
    },
    run {
        lesson("gtr-chord-c", "C", "A staircase of three fingers.",
            read(
                scene("C takes three fingers in a staircase. Ring finger on the third fret of the fifth string, middle on the second fret of the fourth string, index on the first fret of the second string.", neck(at("5:3", "Ring: 5th string, 3rd fret"), at("5:3 4:2", "Middle: 4th string, 2nd fret"), at("5:3 4:2 2:1", "Index: 2nd string, 1st fret"), ms = 1500), Mood.POINT),
                scene("Start the strum on the fifth string and leave the sixth alone. The open third and first strings ring along.", neck(at("5:3", "Start on the fifth"), ch("C", "Skip the sixth"), ms = 1400), Mood.LISTEN),
                scene("Curve each finger so the open strings stay clear. The index finger leans most, so watch the first string.", neck(ch("C", "Curve the fingers", NO), at("1:0", "Watch the first string"), ms = 1500), Mood.THINK)),
            listen("Listen to the C chord, strummed and left to ring.", ex("$CMAJ:2 r:2 $CMAJ:4", 60.0)),
            play("Strum C once on every beat, starting on the fifth string.", ex(strum(CMAJ, 8), 60.0)),
            perform("C, in time, with a bar of rest to relax your hand. $PASS", ex(strum(CMAJ, 4) + " r:4 " + strum(CMAJ, 4) + " " + "$CMAJ:4", 60.0, lines = true)))
    },
    run {
        lesson("gtr-chord-power", "Power chords: E5 and A5", "Two or three strings, and a strong sound.",
            read(
                scene("Power chords use only two or three notes, which keeps them clean and strong. They are the heart of rock guitar.", neck(ch("E5", "Two or three notes"), ch("A5", "Clean and strong"), ms = 1500), Mood.CHEER),
                scene("For E5, play the open sixth string, with your index finger on the second fret of the fifth string and your ring finger on the second fret of the fourth. Strum only those three strings.", neck(at("6:0", "Open sixth"), at("6:0 5:2", "Fifth string, second fret"), at("6:0 5:2 4:2", "Fourth string, second fret"), ch("E5"), ms = 1200), Mood.POINT),
                scene("A5 is the same shape, one string over: the open fifth string, then the second fret of the fourth and third strings. Strum only those three.", neck(at("5:0", "Open fifth"), at("5:0 4:2", "Fourth string, second fret"), at("5:0 4:2 3:2", "Third string, second fret"), ch("A5"), ms = 1200), Mood.LISTEN)),
            listen("Listen to E5 and then A5.", ex("$E5:2 $E5:2 $A5:2 $A5:2", 66.0)),
            play("Strum E5 four times and then A5 four times, one on every beat.", ex(strum(E5, 4) + " " + strum(A5, 4), 66.0)),
            perform("E5 and A5, two bars each, in time. Hold the shape and slide it over. $PASS", ex(strum(E5, 8) + " " + strum(A5, 8), 72.0, lines = true)))
    },
))

private val STRUMS = CourseLevel("gtr-strums", "Strums", "Down strums, down and up, and changing between chords without stopping the beat.", listOf(
    run {
        lesson("gtr-strum-down", "Steady down strums", "Brush down on every beat and keep it even.",
            read(
                scene("Hold the pick lightly, or use your thumb, and brush down across the strings. The movement comes from the wrist, not the elbow.", neck(at("6:0 5:0 4:0 3:0 2:0 1:0", "Light grip", D), at("6:0 5:0 4:0 3:0 2:0 1:0", "Brush down", D), at("6:0 5:0 4:0 3:0 2:0 1:0", "From the wrist", D), ms = 1100), Mood.POINT),
                scene("Count one, two, three, four and strum down on each number.", rhythm(4, "0:1 1:1 2:1 3:1", bpm = 66), Mood.LISTEN),
                scene("Hold E minor and strum along. Aim for the same loudness on every strum.", neck(ch("Em", "Hold Em"), ch("Em", "Same loudness"), ch("Em", "Same loudness"), ch("Em", "Same loudness"), ms = 900), Mood.CHEER)),
            listen("Listen to steady down strums on E minor, one on every beat.", ex(strum(EMIN, 8), 66.0, lines = true)),
            play("Strum E minor on every beat. The strums wait for you, so find the rhythm in your wrist. $YOUR_TURN", ex(strum(EMIN, 8), 66.0, lines = true)),
            perform("Four bars of down strums on E minor, in time. Count out loud. $PASS", ex(strum(EMIN, 16), 70.0, lines = true)))
    },
    run {
        val pattern = "$EMIN:1 $EMIN:0.5 $EMIN:0.5 $EMIN:1 $EMIN:0.5 $EMIN:0.5"
        lesson("gtr-strum-downup", "Down and up", "The arm swings like a pendulum: down on the beat, up on the and.",
            read(
                scene("Strumming down and up is one swinging arm. Down on the number, up on the and, and the hand never stops moving.", neck(ch("Em", "Down"), ch("Em", "Up", U), ch("Em", "Down"), ch("Em", "Up", U), ms = 650), Mood.POINT),
                scene("Count one and two and three and four and. Down is the number, up is the and.",
                    rhythm(4, "0:0.5 0.5:0.5 1:0.5 1.5:0.5 2:0.5 2.5:0.5 3:0.5 3.5:0.5", sub = 2, bpm = 60), Mood.LISTEN),
                scene("The up strum is lighter and only brushes the thin strings. Do not try to hit all six.", neck(ch("Em", "Down"), at("1:0 2:0 3:0", "Light up, thin strings", U), ms = 1200), Mood.THINK),
                scene("The pattern to play is down, then down up. Say it as you go: down, down up, down, down up.", neck(ch("Em", "Down"), ch("Em", "Down"), at("1:0 2:0 3:0", "up", U), ch("Em", "Down"), ch("Em", "Down"), at("1:0 2:0 3:0", "up", U), ms = 600), Mood.CHEER)),
            listen("Listen to the pattern: down, down up, down, down up.", ex("$pattern $pattern", 60.0, lines = true)),
            play("First, only down and up on every beat. Slow and even. $YOUR_TURN", ex(strum(EMIN, 16, "0.5"), 60.0, lines = true)),
            perform("Now the pattern, down, down up, over four bars. Keep the arm swinging. $PASS", ex("$pattern $pattern $pattern $pattern", 60.0, lines = true)))
    },
    run {
        val gap = "${strum(EMIN, 3)} r:1 ${strum(AMIN, 3)} r:1 ${strum(EMIN, 3)} r:1 ${strum(AMIN, 4)}"
        val nogap = "${strum(EMIN, 4)} ${strum(AMIN, 4)} ${strum(EMIN, 4)} ${strum(AMIN, 4)}"
        lesson("gtr-change-em-am", "Changing chords: Em and Am", "Keep the strumming hand going while the left hand moves.",
            read(
                scene("Changing chords is the hardest part of the first months, and everybody finds it hard. Go slowly and keep the strumming hand moving.", neck(ch("Em", "Slow"), ch("Am", "Keep the beat"), ms = 1500), Mood.THINK),
                scene("E minor and A minor are cousins. Slide the same two fingers over one string toward the floor, and add your index finger on the second string.", neck(ch("Em", null, NO), at("4:2 3:2", "Slide over one string"), ch("Am", "Add the index finger"), ms = 1400), Mood.POINT),
                scene("Change on the one. Strum three beats, spend the fourth beat moving, and land on the next one.", neck(ch("Em", "Em"), ch("Em", "Em"), ch("Em", "Em"), at("", "Move"), ch("Am", "Am"), ch("Am", "Am"), ch("Am", "Am"), at("", "Move"), ms = 650), Mood.LISTEN)),
            listen("Listen to E minor and A minor with a beat of rest between each bar.", ex(gap, 60.0, lines = true)),
            play("E minor and A minor, one bar each. Take your time on each change, because the strums wait for you.", ex(nogap, 60.0)),
            perform("With a spare beat to move, in time. Three strums, one beat to change. $PASS", ex(gap, 60.0, lines = true)),
            perform("Now with no spare beat: four strums on each chord, and the change happens on the one. $PASS", ex(nogap, 60.0, lines = true)))
    },
    run {
        val loop = "${strum(GMAJ, 4)} ${strum(CMAJ, 4)} ${strum(DMAJ, 4)} ${strum(GMAJ, 4)}"
        lesson("gtr-change-gcd", "G, C and D", "The three chords that fit together in the key of G.",
            read(
                scene("G, C and D are the three main chords of the key of G. A great many songs use little else.", neck(*chords("G", "C", "D"), ms = 1100), Mood.CHEER),
                scene("From D to G, your ring finger stays at the third fret and only moves over one string. That helps to find the shape.", neck(ch("D"), at("2:3", "Ring at the third fret"), at("1:3", "Over one string"), ch("G"), ms = 1200), Mood.POINT),
                scene("From G to C, every finger moves, so think of the C staircase and bring its three fingers down together. Practise that change on its own.", neck(ch("G"), ch("C"), ms = 1600), Mood.THINK)),
            listen("Listen to the chords: G, C, D, G, a bar of each.", ex(loop, 60.0, lines = true)),
            play("Play the four bars once. The strums wait for you.", ex(loop, 60.0)),
            perform("The four bars twice through, in time. If you miss a change, keep strumming and catch the next one. $PASS", ex("$loop $loop", 60.0, lines = true)),
            perform("Once more, a little quicker. $PASS", ex("$loop $loop", 72.0, lines = true)))
    },
    run {
        val loop = "${strum(GMAJ, 4)} ${strum(EMIN, 4)} ${strum(CMAJ, 4)} ${strum(DMAJ, 4)}"
        lesson("gtr-change-four", "Four chords in a loop", "G, Em, C and D, round and round.",
            read(
                scene("G, Em, C and D in a loop sits under a great many songs. Learn it once and you can play along with a lot of music.", neck(*chords("G", "Em", "C", "D"), ms = 1100), Mood.CHEER),
                scene("G to Em is a small move. Both chords have a finger on the second fret of the fifth string, so play E minor with your index and middle fingers, and the index finger can stay put.", neck(ch("G"), at("5:2", "Index stays"), ch("Em"), ms = 1300), Mood.POINT),
                scene("C to D is the one to practise. Both shapes sit in the middle of the neck, so keep your hand close to the strings and move as one piece.", neck(ch("C"), ch("D"), ms = 1600), Mood.THINK)),
            listen("Listen to the loop: G, Em, C, D, a bar of each.", ex(loop, 60.0, lines = true)),
            play("Play the loop once. The strums wait for you.", ex(loop, 60.0)),
            perform("The loop twice through, in time. If you miss a change, keep strumming and catch the next one. $PASS", ex("$loop $loop", 60.0, lines = true)),
            perform("Once more, a little quicker. $PASS", ex("$loop $loop", 72.0, lines = true)))
    },
))

private val SONGS = CourseLevel("gtr-songs", "First songs", "Four songs everyone knows, played as chord strums.", listOf(
    run {
        val tune = "${strum(GMAJ, 4)} ${strum(CMAJ, 2)} ${strum(GMAJ, 2)} ${strum(CMAJ, 2)} ${strum(GMAJ, 2)} ${strum(DMAJ, 2)} ${strum(GMAJ, 2)}"
        lesson("gtr-song-twinkle", "Twinkle, Twinkle, Little Star", "The first verse on G, C and D.",
            read(
                scene("Twinkle, Twinkle, Little Star needs only three chords: G, C and D.", neck(*chords("G", "C", "D"), ms = 1000), Mood.POINT),
                scene("Bar one stays on G. After that every bar changes in the middle: C then G, C then G, and D then G.", neck(*chords("G", "C", "G", "C", "G", "D", "G"), ms = 750), Mood.LISTEN),
                scene("Sing it as you go: twinkle, twinkle, little star, how I wonder what you are.", neck(ch("G", "Twinkle, twinkle,"), ch("C", "little"), ch("G", "star,"), ch("C", "how I"), ch("G", "wonder"), ch("D", "what you"), ch("G", "are"), ms = 850), Mood.CHEER)),
            listen(LISTEN_FIRST, ex(tune, 72.0, lines = true)),
            play(YOUR_TURN, ex(tune, 72.0)),
            memory(FROM_MEMORY, ex(tune, 72.0)),
            perform("Now in time, with a strum on every beat. Sing in your head to keep your place. $PASS", ex(tune, 72.0, lines = true)))
    },
    run {
        val first = "${strum(GMAJ, 3)} ${strum(DMAJ, 3)} ${strum(DMAJ, 3)} ${strum(GMAJ, 3)}"
        val whole = "$first ${strum(GMAJ, 3)} ${strum(CMAJ, 3)} ${strum(CMAJ, 3)} ${strum(GMAJ, 3)}"
        lesson("gtr-song-birthday", "Happy Birthday", "Three beats to a bar, with G, D and C.",
            read(
                scene("Happy Birthday is in three beats to a bar. Count one, two, three and strum down on each.", rhythm(3, "0:1 1:1 2:1", bpm = 72), Mood.LISTEN),
                scene("Line one is a bar of G and a bar of D. Line two is a bar of D and a bar of G.", neck(*chords("G", "D", "D", "G"), ms = 1100), Mood.POINT),
                scene("Line three is a bar of G and a bar of C. Line four is a bar of C and a bar of G.", neck(*chords("G", "C", "C", "G"), ms = 1100), Mood.THINK)),
            listen(LISTEN_FIRST, ex(whole, 72.0, beats = 3, lines = true)),
            play("The first two lines. $YOUR_TURN", ex(first, 72.0, beats = 3)),
            memory(FROM_MEMORY, ex(first, 72.0, beats = 3)),
            perform("All four lines, in time. Lean a little on the first strum of every bar. $PASS", ex(whole, 72.0, beats = 3, lines = true)))
    },
    run {
        val first = "${strum(GMAJ, 4)} ${strum(GMAJ, 2)} ${strum(DMAJ, 2)} ${strum(GMAJ, 4)} ${strum(DMAJ, 2)} ${strum(GMAJ, 2)}"
        lesson("gtr-song-susanna", "Oh Susanna", "A bouncy old tune on G and D.",
            read(
                scene("Oh Susanna bounces along. Keep your strums steady and let the chords change in the middle of the bar.", neck(ch("G", "Bouncy"), ch("G", "Steady"), ch("D", "Steady"), ch("G", "Steady"), ms = 800), Mood.CHEER),
                scene("I come from Alabama stays on G. With my banjo on my knee starts on G and turns to D for the last two beats.", neck(ch("G", "I come from Alabama"), ch("G", "with my banjo"), ch("G", "on my"), ch("D", "knee"), ms = 1000), Mood.POINT),
                scene("I'm going to Louisiana stays on G. My true love for to see goes D, then home to G.", neck(ch("G", "I'm going to Louisiana"), ch("G", "my true love"), ch("D", "for to"), ch("G", "see"), ms = 1000), Mood.LISTEN)),
            listen(LISTEN_FIRST, ex(first, 80.0, lines = true)),
            play(YOUR_TURN, ex(first, 80.0)),
            memory(FROM_MEMORY, ex(first, 80.0)),
            perform("In time, with a strum on every beat. $PASS", ex(first, 80.0, lines = true)))
    },
    run {
        val first = "${strum(GMAJ, 6)} ${strum(CMAJ, 3)} ${strum(GMAJ, 3)}"
        val whole = "$first ${strum(GMAJ, 6)} ${strum(DMAJ, 3)} ${strum(GMAJ, 3)}"
        lesson("gtr-song-grace", "Amazing Grace", "A slow waltz that lets every chord ring.",
            read(
                scene("Amazing Grace is a slow waltz, three beats to a bar. Take your time and let each chord ring.", rhythm(3, "0:1 1:1 2:1", bpm = 66), Mood.LISTEN),
                scene("Line one is two bars of G, then a bar of C and a bar of G.", neck(*chords("G", "G", "C", "G"), ms = 1100), Mood.POINT),
                scene("Line two is two bars of G, then a bar of D and home to G. The D pulls the tune toward the end.", neck(*chords("G", "G", "D", "G"), ms = 1100), Mood.THINK)),
            listen(LISTEN_FIRST, ex(whole, 66.0, beats = 3, lines = true)),
            play("The first line. $YOUR_TURN", ex(first, 66.0, beats = 3)),
            memory(FROM_MEMORY, ex(first, 66.0, beats = 3)),
            perform("Both lines, slowly and in time. Let the last chord ring. $PASS", ex("$whole $GMAJ:3", 66.0, beats = 3, lines = true)))
    },
))

// ---- Riffs (packs-riffs): one memorable pattern a lesson, built the way the piano course builds a song -------------------------
// Read it, hear all of it, play the first half, play the second half, play it whole, then perform it in time. The riffs are
// either our own, written in a plain style, or an old public domain tune. Every note sits in the first four frets, no note
// repeats within 400 ms at the lesson's tempo (the microphone misses a low note struck again that fast), nothing leans on
// G2 against G3, and the lane puts a note on its lowest fret, so the pictures name exactly the places the lane lights.

/** A riff's exercise: [flats] spells the black keys as flats (the lick's blue note). */
private fun rex(right: String, bpm: Double, beats: Int = 4, lines: Boolean = false, flats: Boolean = false) =
    Exercise(right = right, bpm = bpm, practice = Practice.RIGHT, beats = beats, beatLines = lines, flats = flats)

/** A riff lesson: read, hear it whole, play each half, play it whole, perform [performance] (usually twice through). */
private fun riff(id: String, title: String, summary: String, read: Step, first: String, second: String, performance: String, bpm: Double,
                 hear: String, playFirst: String, playSecond: String, playWhole: String, performText: String,
                 beats: Int = 4, flats: Boolean = false) =
    lesson(id, title, summary, read,
        listen(hear, rex("$first $second", bpm, beats, true, flats)),
        play(playFirst, rex(first, bpm, beats, false, flats)),
        play(playSecond, rex(second, bpm, beats, false, flats)),
        play(playWhole, rex("$first $second", bpm, beats, false, flats)),
        perform(performText, rex(performance, bpm, beats, true, flats)))

/** One bar of the fingerpicked pattern: bass, high, bass, high, twice. */
private fun travis(bass: String, high: String, bass2: String, high2: String) =
    "$bass:0.5 $high:0.5 $bass2:0.5 $high2:0.5 $bass:0.5 $high:0.5 $bass2:0.5 $high2:0.5"

/** One bar of the minor roll in three beats: the bass, up through three strings, and back down two. */
private fun roll(bass: String, a: String, b: String, c: String) = "$bass:0.5 $a:0.5 $b:0.5 $c:0.5 $b:0.5 $a:0.5"

private val RIFFS = CourseLevel("gtr-riffs", "Riffs", "Eight patterns and tunes to play for the joy of it: a rock riff, a boogie, a lick, a hook, a pick, a walk, an old tune and a roll.", listOf(
    run {
        val first = "$E5:1.5 $E5:1.5 $A5:1 $A5:1.5 $E5:1.5 B2:0.5 A2:0.5"
        val second = "$E5:1.5 $E5:1.5 $A5:1 $A5:1.5 $E5:2.5"
        riff("gtr-riff-power", "A power chord riff", "A tough rock riff on E5 and A5, with a long, long, short beat.",
            read(
                scene("Power chords use just three strings, so they sound thick and tough. This riff needs only two of them: E5 and A5.",
                    neck(ch("E5", "E5"), ch("A5", "A5"), ms = 1300), Mood.CHEER),
                scene("For E5, strum the open sixth string and the second fret of the fifth and fourth strings. A5 is the same shape one string over: open fifth, then the second fret of the fourth and third strings.",
                    neck(at("6:0 5:2 4:2", "E5", D), at("5:0 4:2 3:2", "A5", D), ms = 1500), Mood.POINT),
                scene("Count in eighths and group them three, three, two. Hit E5 on one, E5 on four, and A5 on seven. That gives the riff its push.",
                    neck(ch("E5", "1", D), at("", "2"), at("", "3"), ch("E5", "4", D), at("", "5"), at("", "6"), ch("A5", "7", D), at("", "8"), ms = 420), Mood.LISTEN),
                scene("Two small notes fill bar two: B, the second fret of the fifth string, then the open A. If you like, rest the edge of your picking hand on the strings by the bridge to keep the hits tight.",
                    neck(at("5:2", "B: fifth string, second fret"), at("5:0", "A: open fifth string"), ms = 1200), Mood.THINK)),
            first, second, "$first $second $first $second", 80.0,
            hear = "Listen to the whole riff, four bars, and feel the long, long, short beat.",
            playFirst = "The first half, bars one and two. The chords wait for you, so find the shapes first.",
            playSecond = "The second half, bars three and four. Slide the shape over one string for A5.",
            playWhole = "Both halves together. The chords still wait for you.",
            performText = "Twice through, in time. Count one and two and three and four and, and hit firmly on the beats you play. $PASS")
    },
    run {
        val e = "E2:0.5 B2:0.5 C#3:0.5 B2:0.5 E2:0.5 B2:0.5 C#3:0.5 B2:0.5"
        val a = "A2:0.5 E3:0.5 F#3:0.5 E3:0.5 A2:0.5 E3:0.5 F#3:0.5 E3:0.5"
        val first = "$e $a"
        val second = "E2:0.5 B2:0.5 C#3:0.5 B2:0.5 E2:0.5 B2:0.5 C#3:1 B2:1 A2:1 E2:2"
        riff("gtr-riff-boogie", "Blues boogie in E", "A bouncing bass line on the sixth and fifth strings.",
            read(
                scene("A boogie bass bounces up and back like a small hill. On E it is the open sixth string, then the fifth string at the second fret, then at the fourth fret, then back to the second.",
                    neck(at("6:0", "E"), at("5:2", "B"), at("5:4", "C sharp"), at("5:2", "B"), ms = 700), Mood.POINT),
                scene("For A it is the same hill, one string over: the open fifth string, then the fourth string at the second fret, then at the fourth fret, then back to the second.",
                    neck(at("5:0", "A"), at("4:2", "E"), at("4:4", "F sharp"), at("4:2", "E"), ms = 700), Mood.EXPLAIN),
                scene("Play eight even notes in every bar. Count one and two and three and four and, with a pluck on each count.",
                    neck(at("6:0", "One"), at("5:2", "and"), at("5:4", "Two"), at("5:2", "and"), at("6:0", "Three"), at("5:2", "and"), at("5:4", "Four"), at("5:2", "and"), ms = 420), Mood.LISTEN),
                scene("The riff goes E, A, E, then a turn: B, A and home to low E. Those are the fifth string at the second fret, the open fifth string, and the open sixth string.",
                    neck(at("5:2", "B"), at("5:0", "A"), at("6:0", "E, home"), ms = 1000), Mood.CHEER)),
            first, second, "$first $second $first $second", 72.0,
            hear = "Listen to the whole riff, four bars, and hear how it rolls.",
            playFirst = "The first half, E and A. Each bar is the same hill played twice.",
            playSecond = "The second half, E again, then the turn down to low E. Hold the last C sharp of the E bar for a whole beat.",
            playWhole = "Both halves together. Keep the hill smooth and even.",
            performText = "Twice through, in time. Let the low notes ring and keep your plucks even. $PASS")
    },
    run {
        val first = "E4:0.5 G4:0.5 E4:1 D4:0.5 B3:0.5 D4:1 B3:0.5 A3:0.5 G3:1 A3:0.5 Bb3:0.5 B3:1"
        val second = "E4:0.5 G4:0.5 E4:0.5 D4:0.5 B3:2 A3:0.5 Bb3:0.5 B3:0.5 G3:0.5 E3:2"
        riff("gtr-riff-lick", "A pentatonic lick in E minor", "A bluesy call and answer on the thin strings.",
            read(
                scene("A pentatonic scale has only five notes, so it is hard to play a wrong one. In E minor they are E, G, A, B and D. This lick adds one blue note, B flat.",
                    neck(at("1:0", "E"), at("1:3", "G"), at("3:2", "A"), at("2:0", "B"), at("2:3", "D"), at("3:3", "B flat: the blue note"), ms = 700), Mood.POINT),
                scene("Bar one plays the open first string, then its third fret, then the open string again. Then it dips to the second string: third fret, open, third fret.",
                    neck(at("1:0", "E"), at("1:3", "G"), at("1:0", "E"), at("2:3", "D"), at("2:0", "B"), at("2:3", "D"), ms = 520), Mood.LISTEN),
                scene("Bar two starts on the open second string and walks down the third string, second fret then open. Then it climbs back: second fret, the blue note at the third fret, and the open second string.",
                    neck(at("2:0", "B"), at("3:2", "A"), at("3:0", "G"), at("3:2", "A"), at("3:3", "B flat"), at("2:0", "B"), ms = 520), Mood.EXPLAIN),
                scene("Bar three is the start of bar one with a long B. Bar four climbs A, B flat, B, drops to the open third string, and lands on the fourth string at the second fret: E.",
                    neck(at("3:2", "A"), at("3:3", "B flat"), at("2:0", "B"), at("3:0", "G"), at("4:2", "E: home"), ms = 520), Mood.CHEER)),
            first, second, "$first $second $first $second", 80.0, flats = true,
            hear = "Listen to the whole lick, four bars, like a question and an answer.",
            playFirst = "The first half, the question. The notes wait for you.",
            playSecond = "The second half, the answer, ending low on E.",
            playWhole = "Both halves together. Let the long notes be long.",
            performText = "Twice through, in time. Make it sing, with the long notes long and the short ones light. $PASS")
    },
    run {
        val b1 = "E2:1 D3:0.5 E3:0.5 G3:1 B3:1"
        val b2 = "C3:1 D3:0.5 E3:0.5 G3:1 C4:1"
        val b3 = "B2:1 G3:0.5 A3:0.5 B3:1 D4:1"
        val first = "$b1 $b2"
        val second = "$b3 $b1 $EMIN:4"
        riff("gtr-riff-hook", "A campfire hook", "Open strings and hammer-ons that sound like a singalong.",
            read(
                scene("A hammer-on is a note you do not pluck. Pluck the open fourth string, then press its second fret hard with a finger. For now, pluck both notes, so the app can hear each one.",
                    neck(at("4:0", "D: pluck the open string"), at("4:2", "E: press the second fret"), ms = 1400), Mood.POINT),
                scene("Each bar is a low note, the hammer-on pair, then two high notes. In the E minor bar: the open sixth string, the pair, the open third string, the open second string.",
                    neck(at("6:0", "E"), at("4:0", "D"), at("4:2", "E"), at("3:0", "G"), at("2:0", "B"), ms = 700), Mood.EXPLAIN),
                scene("In the C bar the low note is the fifth string at the third fret, and the pair is the same. The high notes are the open third string, then the second string at the first fret.",
                    neck(at("5:3", "C"), at("4:0", "D"), at("4:2", "E"), at("3:0", "G"), at("2:1", "C"), ms = 700), Mood.POINT),
                scene("The G bar starts on the fifth string at the second fret, and its pair moves to the third string. Bar four repeats bar one, and one big E minor strum ends the riff.",
                    neck(at("5:2", "B"), at("3:0", "G"), at("3:2", "A"), at("2:0", "B"), at("2:3", "D"), ch("Em", "Big E minor strum"), ms = 700), Mood.THINK)),
            first, second, "$first $b3 $b1 $first $second", 76.0,
            hear = "Listen to the whole hook, four bars and a big closing strum.",
            playFirst = "The first half, the E minor bar and the C bar. Pluck both notes of each pair.",
            playSecond = "The second half, the G bar, the E minor bar again, then one big strum of E minor.",
            playWhole = "Both halves together. Make the second note of every pair a little softer.",
            performText = "Twice through, in time. Let the pairs lean into each other. $PASS")
    },
    run {
        val c = travis("C3", "E4", "E3", "C4")
        val am = travis("A2", "E4", "E3", "C4")
        val d = travis("D3", "F#4", "A3", "D4")
        val g = travis("B2", "G4", "D3", "B3")
        val first = "$c $am"
        val second = "$d $g G3:4"
        riff("gtr-riff-travis", "Thumb and fingers", "Alternating bass notes with a tune above, the heart of fingerpicking.",
            read(
                scene("Travis-style picking keeps a steady thumb on the low strings while the fingers play above. The thumb alternates between two strings.",
                    neck(at("5:3", "Thumb"), at("4:2", "Thumb"), at("1:0", "Fingers"), at("2:1", "Fingers"), ms = 800), Mood.POINT),
                scene("Hold C. Thumb on the fifth string, third fret. Finger on the open first string. Thumb on the fourth string, second fret. Finger on the second string, first fret.",
                    neck(at("5:3", "Thumb"), at("1:0", "Finger"), at("4:2", "Thumb"), at("2:1", "Finger"), ms = 700), Mood.LISTEN),
                scene("A minor changes only the first note. The thumb plays the open fifth string, and everything else stays the same.",
                    neck(at("5:0", "Thumb: open fifth"), at("1:0", "Finger"), at("4:2", "Thumb"), at("2:1", "Finger"), ms = 700), Mood.EXPLAIN),
                scene("D and G follow the same idea. In D the thumb takes the open fourth string and the third string, second fret. In G it takes the fifth string, second fret, and the open fourth. End on the open third.",
                    neck(at("4:0", "Thumb"), at("1:2", "Finger"), at("3:2", "Thumb"), at("2:3", "Finger"), at("5:2", "Thumb"), at("1:3", "Finger"), at("4:0", "Thumb"), at("2:0", "Finger"), at("3:0", "Last note: open third string"), ms = 560), Mood.THINK)),
            first, second, "$first $d $g $first $second", 66.0,
            hear = "Listen to the whole pattern, four bars and a last low note.",
            playFirst = "The first half, C and A minor. Each bar is the pair of pairs twice, and the notes wait for you.",
            playSecond = "The second half, D and G, then one long G on the open third string.",
            playWhole = "Both halves together. Keep the thumb steady and let the notes ring.",
            performText = "Twice through, ending on the long G. Keep your thumb as steady as a clock. $PASS")
    },
    run {
        val b1 = "E2:1 G#2:1 B2:1 C#3:1"
        val b2 = "D3:1 C#3:1 B2:1 G#2:1"
        val b3 = "A2:1 C#3:1 E3:1 F#3:1"
        val b4 = "B2:1 A2:1 G#2:1 B2:1"
        val first = "$b1 $b2"
        val second = "$b3 $b4 E2:4"
        riff("gtr-riff-walk", "A walking bass line", "One steady note on every beat, climbing and falling on the low strings.",
            read(
                scene("A walking bass plays one note on every beat. Bar one climbs: the open sixth string, the sixth string at the fourth fret, then the fifth string at the second and fourth frets.",
                    neck(at("6:0", "E"), at("6:4", "G sharp"), at("5:2", "B"), at("5:4", "C sharp"), ms = 800), Mood.POINT),
                scene("Bar two walks back down: the open fourth string, the fifth string at the fourth fret and then the second fret, and the sixth string at the fourth fret.",
                    neck(at("4:0", "D"), at("5:4", "C sharp"), at("5:2", "B"), at("6:4", "G sharp"), ms = 800), Mood.EXPLAIN),
                scene("Bar three moves up to A: the open fifth string, the fifth string at the fourth fret, then the fourth string at the second fret and the fourth fret.",
                    neck(at("5:0", "A"), at("5:4", "C sharp"), at("4:2", "E"), at("4:4", "F sharp"), ms = 800), Mood.LISTEN),
                scene("Bar four is a turn: B on the fifth string at the second fret, open A, G sharp on the sixth string at the fourth fret, then B again. Then home to the open low E.",
                    neck(at("5:2", "B"), at("5:0", "A"), at("6:4", "G sharp"), at("5:2", "B"), at("6:0", "E, home"), ms = 800), Mood.CHEER)),
            first, second, "$first $b3 $b4 $first $second", 76.0,
            hear = "Listen to the whole line, four bars and a long low E, and hear it stride along.",
            playFirst = "The first half, the climb and the walk back down. The notes wait for you.",
            playSecond = "The second half, up to A, the turn, and the long low E.",
            playWhole = "Both halves together. Make every note the same length, with no gaps.",
            performText = "Twice through, in time. Tap your foot and let each note land on the beat. $PASS")
    },
    run {
        val first = "r:2 E3:1 G3:2 A3:1 B3:1.5 C4:0.5 B3:1 A3:2 F#3:1 D3:1.5 E3:0.5 F#3:1"
        val second = "G3:2 E3:1 E3:1.5 D#3:0.5 E3:1 F#3:2 D#3:1 B2:3"
        riff("gtr-riff-greensleeves", "Greensleeves", "An old English tune in E minor, played on the middle strings.",
            read(
                scene("Greensleeves is an old English tune in E minor, with three beats to a bar. All its notes sit on the second to fifth strings, within four frets.",
                    neck(ch("Em", "E minor"), ms = 1600), Mood.CHEER),
                scene("It starts with a pickup, E on the fourth string at the second fret. Then it climbs: the open third string for G, the second fret for A, the open second string for B, and the first fret for C.",
                    neck(at("4:2", "E: pickup"), at("3:0", "G"), at("3:2", "A"), at("2:0", "B"), at("2:1", "C"), ms = 800), Mood.POINT),
                scene("Then it falls back through B and A to F sharp, the fourth string at the fourth fret, and the open D. It climbs again: E, F sharp, and G.",
                    neck(at("2:0", "B"), at("3:2", "A"), at("4:4", "F sharp"), at("4:0", "D"), at("4:2", "E"), at("4:4", "F sharp"), at("3:0", "G"), ms = 700), Mood.EXPLAIN),
                scene("The second half has the same shape, and the D sharp is the fourth string at the first fret. It ends on B, the fifth string at the second fret, held for three beats.",
                    neck(at("3:0", "G"), at("4:2", "E"), at("4:1", "D sharp"), at("4:2", "E"), at("4:4", "F sharp"), at("4:1", "D sharp"), at("5:2", "B: hold it"), ms = 700), Mood.THINK)),
            first, second, "$first $second $first $second", 72.0, beats = 3,
            hear = "Listen to the whole tune, nine bars, with three beats in every bar.",
            playFirst = "The first half. Wait for two beats, then the pickup, then the tune climbs.",
            playSecond = "The second half, the same shape again, ending on a long low B.",
            playWhole = "Both halves together. Let the first beat of each bar lean a little.",
            performText = "Twice through, slowly and in time. Let the long notes sing. $PASS")
    },
    run {
        val first = "${roll("A2", "A3", "C4", "E4")} ${roll("C3", "G3", "C4", "E4")}"
        val second = "${roll("D3", "A3", "D4", "F#4")} ${roll("F3", "A3", "C4", "F4")} A2:3"
        riff("gtr-riff-roll", "A minor roll", "A six note roll under A minor, C, D and F.",
            read(
                scene("Each bar rolls six notes: a low one, up through three strings, and back down two. In A minor: open fifth string, third string at the second fret, second string at the first fret, open first string.",
                    neck(at("5:0", "A"), at("3:2", "A"), at("2:1", "C"), at("1:0", "E"), at("2:1", "C"), at("3:2", "A"), ms = 520), Mood.POINT),
                scene("Count one and two and three and, so each bar has three beats and six notes. The roll turns once in every bar.",
                    neck(at("5:0", "One"), at("3:2", "and"), at("2:1", "Two"), at("1:0", "and"), at("2:1", "Three"), at("3:2", "and"), ms = 520), Mood.LISTEN),
                scene("C is the same roll with a new bass: the fifth string at the third fret, the open third string, the second string at the first fret, the open first string, and back.",
                    neck(at("5:3", "C"), at("3:0", "G"), at("2:1", "C"), at("1:0", "E"), at("2:1", "C"), at("3:0", "G"), ms = 520), Mood.EXPLAIN),
                scene("D rolls from the open fourth string up to the first string at the second fret. F rolls from the fourth string at the third fret up to the first string at the first fret.",
                    neck(at("4:0", "D"), at("3:2", "A"), at("2:3", "D"), at("1:2", "F sharp"), at("2:3", "D"), at("3:2", "A"),
                        at("4:3", "F"), at("3:2", "A"), at("2:1", "C"), at("1:1", "F"), at("2:1", "C"), at("3:2", "A"), ms = 420), Mood.THINK)),
            first, second, "$first ${roll("D3", "A3", "D4", "F#4")} ${roll("F3", "A3", "C4", "F4")} $first $second", 66.0, beats = 3,
            hear = "Listen to the whole roll, four bars and a low A, and hear the old folk sound.",
            playFirst = "The first half, A minor and C. Six notes a bar, and the notes wait for you.",
            playSecond = "The second half, D and F, then a long low A to finish.",
            playWhole = "Both halves together. Keep the notes flowing, like a slow river.",
            performText = "Twice through, ending on the low A. Count one and two and three and, and keep the roll even. $PASS")
    },
))

/** The guitar course: 32 lessons (2.20.2 added the Riffs level). The integrator registers it in Courses.of. */
val COURSE_GUITAR: List<CourseLevel> = listOf(HOLDING, NOTES, CHORDS, STRUMS, SONGS, RIFFS)
