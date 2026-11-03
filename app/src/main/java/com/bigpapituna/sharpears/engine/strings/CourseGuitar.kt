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
import com.bigpapituna.sharpears.engine.theory.Scene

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
                say("Your right forearm rests over the top edge of the body, and your hand floats over the sound hole.", "Forearm on the edge", "Hand over the hole"),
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
                say("A guitar has six strings. From the thickest, nearest your face, to the thinnest, they are E, A, D, G, B and E.", "E", "A", "D", "G", "B", "E",
                    notes = listOf("E2", "A2", "D3", "G3", "B3", "E4"), small = "Sixth string to first", ms = 650, mood = Mood.POINT),
                say("Say Eddie ate dynamite, good bye Eddie to remember them.", "Eddie", "Ate", "Dynamite", "Good", "Bye", "Eddie",
                    notes = listOf("E2", "A2", "D3", "G3", "B3", "E4"), ms = 650, mood = Mood.PLAY),
                say("Strings are numbered from the thinnest. The thin E is the first string, and the thick E is the sixth.", "First: E", "Second: B", "Third: G", "Fourth: D", "Fifth: A", "Sixth: E",
                    notes = listOf("E4", "B3", "G3", "D3", "A2", "E2"), ms = 650),
                say("To tune, pluck a string and turn its peg a very little. Tighter goes higher and looser goes lower. Stop when it matches the note you hear.",
                    "Tighter, higher", "Looser, lower", ms = 1200, mood = Mood.POINT)),
            listen("Listen to the six strings from the thickest to the thinnest.", e),
            play("Pluck each string and compare it with the note you heard. Tune any that sound different. A new guitar slips out of tune often, so do not worry.", e))
    },
    run {
        val e = ex("E4:1 B3:1 G3:1 D3:1 A2:1 E2:1 A2:1 D3:1 G3:1 B3:1 E4:2", 60.0, lines = true)
        lesson("gtr-strings", "The open strings", "Pluck all six, up and back, in time.",
            read(
                say("Pluck with the pad of your thumb or with a pick. To hold a pick, pinch it between your thumb and the side of your index finger, with only the tip showing.",
                    "Pinch the pick", "Tip showing", mood = Mood.POINT),
                say("Open means nothing is pressed. Every open string rings its own note, so you can already play six different notes.", "E", "B", "G", "D", "A", "E",
                    notes = listOf("E4", "B3", "G3", "D3", "A2", "E2"), small = "Six strings, six notes", ms = 600),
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
                say("Frets are the metal bars across the neck. Press a string behind one and the note sounds higher than the open string.",
                    "Open", "First fret", "Second fret", "Third fret", notes = listOf("E4", "F4", "F#4", "G4"), small = "First string", mood = Mood.POINT),
                say("Press with the tip of a curved finger, just behind the bar and not on top of it. Press until the buzz goes away, and no harder.",
                    "Fingertip", "Just behind the bar", "Curved finger", mood = Mood.POINT),
                say("Fingers are numbered from the index finger: 1 is index, 2 is middle, 3 is ring and 4 is little.", "1 index", "2 middle", "3 ring", "4 little"),
                say("On the first string, the first fret is F and the third fret is G. Use your index finger for F and your ring finger for G.",
                    "E, open", "F, first fret", "G, third fret", notes = listOf("E4", "F4", "G4"), small = "First string", mood = Mood.LISTEN)),
            listen("Listen to E, F and G, then back down.", e),
            play("Play E, F, G and back down. Press the first fret for F and the third fret for G, and let go for E.", e),
            perform("The same notes in time, one on every beat. $PASS", ex("E4:1 F4:1 G4:1 F4:1 E4:1 F4:1 G4:1 F4:1 E4:2", 66.0, lines = true)))
    },
    run {
        val e = ex("B3:1 C4:1 D4:1 C4:1 B3:2", 60.0)
        lesson("gtr-second-string", "The B string", "B, C and D on the second string.",
            read(
                say("The second string is B when it is open. Press the first fret with your index finger and you get C.", "B, open", "C, first fret",
                    notes = listOf("B3", "C4"), small = "Second string", ms = 900, mood = Mood.POINT),
                say("Press the third fret with your ring finger and you get D.", "D, third fret", notes = listOf("D4"), ms = 900),
                say("Keep a curved fingertip right behind the bar, and let the other fingers hover near the string, ready for the next note.", "Curved tip", "Fingers hover", mood = Mood.THINK)),
            listen("Listen to B, C and D, then back down.", e),
            play("Play B, C, D and back down. $YOUR_TURN", e),
            perform("In time, one note on every beat. $PASS", ex("B3:1 C4:1 D4:1 C4:1 B3:1 C4:1 D4:1 C4:1 B3:2", 66.0, lines = true)))
    },
    run {
        val scale = ex("G3:1 A3:1 B3:1 A3:1 G3:2", 60.0)
        val tune = ex("B3:1 A3:1 G3:2 B3:1 A3:1 G3:2 G3:0.5 G3:0.5 G3:0.5 G3:0.5 A3:0.5 A3:0.5 A3:0.5 A3:0.5 B3:1 A3:1 G3:2", 72.0)
        lesson("gtr-third-string", "The G string, and a first tune", "G and A, then across to B for Hot Cross Buns.",
            read(
                say("The third string is G when it is open. Press the second fret with your middle finger and you get A.", "G, open", "A, second fret",
                    notes = listOf("G3", "A3"), small = "Third string", ms = 900, mood = Mood.POINT),
                say("Step across to the open second string for B. Now you have three notes in a row: G, A and B.", "G, open third string", "A, second fret", "B, open second string",
                    notes = listOf("G3", "A3", "B3"), ms = 900),
                say("Played backwards, B, A, G, they start Hot Cross Buns. You can already play the whole tune.", "Hot", "cross", "buns", notes = listOf("B3", "A3", "G3"), ms = 800, mood = Mood.CHEER)),
            listen("Listen to G, A and B, then back down.", scale),
            play("Play G, A, B and back down. The B is the open second string. $YOUR_TURN", scale),
            perform("Now Hot Cross Buns. Keep the quick notes in bar three light and even. $PASS", tune))
    },
    run {
        val e = ex("D3:1 E3:1 F3:1 E3:1 D3:2", 60.0)
        lesson("gtr-fourth-string", "The D string", "D, E and F, a little lower.",
            read(
                say("The fourth string is D when it is open. Press the second fret with your middle finger and you get E.", "D, open", "E, second fret",
                    notes = listOf("D3", "E3"), small = "Fourth string", ms = 900, mood = Mood.POINT),
                say("Press the third fret with your ring finger and you get F.", "F, third fret", notes = listOf("F3"), ms = 900),
                say("These notes are lower and rounder than the ones on the thin strings, and they ring for longer. Let each one finish before the next.", "Lower", "Rounder", mood = Mood.LISTEN)),
            listen("Listen to D, E and F, then back down.", e),
            play("Play D, E, F and back down. $YOUR_TURN", e),
            perform("In time, one note on every beat. $PASS", ex("D3:1 E3:1 F3:1 E3:1 D3:1 E3:1 F3:1 E3:1 D3:2", 66.0, lines = true)))
    },
    run {
        val e = ex("A2:1 B2:1 C3:1 B2:1 A2:2", 60.0)
        lesson("gtr-fifth-string", "The A string", "A, B and C, the string many chords grow from.",
            read(
                say("The fifth string is A when it is open. Press the second fret with your middle finger and you get B.", "A, open", "B, second fret",
                    notes = listOf("A2", "B2"), small = "Fifth string", ms = 900, mood = Mood.POINT),
                say("Press the third fret with your ring finger and you get C.", "C, third fret", notes = listOf("C3"), ms = 900),
                say("Many chords grow from this string, so it is worth knowing it well. You will meet these frets again soon.", "Chords grow from here", mood = Mood.THINK)),
            listen("Listen to A, B and C, then back down.", e),
            play("Play A, B, C and back down. $YOUR_TURN", e),
            perform("In time, one note on every beat. $PASS", ex("A2:1 B2:1 C3:1 B2:1 A2:1 B2:1 C3:1 B2:1 A2:2", 66.0, lines = true)))
    },
    run {
        val e = ex("E2:1 F2:1 G2:1 F2:1 E2:2", 60.0)
        val both = ex("E2:1 F2:1 G2:1 F2:1 E2:2 r:2 E4:1 F4:1 G4:1 F4:1 E4:4", 60.0, lines = true)
        lesson("gtr-sixth-string", "The low E string", "The lowest notes on the guitar, with names you already know.",
            read(
                say("The sixth string is the thickest, and its open note is the lowest on the guitar: E.", "E, open", notes = listOf("E2"), small = "Sixth string", ms = 1200, mood = Mood.POINT),
                say("It has the same shape as the first string. F is the first fret and G is the third fret, only much lower.", "F, first fret", "G, third fret",
                    notes = listOf("F2", "G2"), ms = 900),
                say("Play the low E and the high E one after the other, and hear the same names a long way apart.", "E", "E", notes = listOf("E2", "E4"), ms = 1200, mood = Mood.LISTEN)),
            listen("Listen to E, F and G on the sixth string, then back down.", e),
            play("Play E, F, G and back down on the sixth string. $YOUR_TURN", e),
            perform("Low E, F and G, then the same notes on the first string. $PASS", both))
    },
))

private val CHORDS = CourseLevel("gtr-chords", "First chords", "The open shapes behind most first songs: E minor, A minor, D, G and C, then power chords.", listOf(
    run {
        lesson("gtr-chord-em", "Your first chord: E minor", "Two fingers, all six strings.",
            read(
                say("E minor, written Em, takes two fingers. Put your middle finger on the second fret of the fifth string, and your ring finger on the second fret of the fourth string.",
                    "Middle finger", "Second fret, fifth string", "Ring finger", "Second fret, fourth string", ms = 900, mood = Mood.POINT),
                say("Strum all six strings, from the thickest down to the thinnest. E minor sounds dark and open at the same time.", "Em", notes = listOf(EMIN), small = "All six strings", ms = 1500, mood = Mood.LISTEN),
                say("Pluck the strings one at a time first. If one sounds dull, curve your fingertips more so they do not touch the strings beside them.",
                    "Pluck one by one", "Curve the fingers", mood = Mood.THINK)),
            listen("Listen to the E minor chord, strummed and left to ring.", ex("$EMIN:2 r:2 $EMIN:4", 60.0)),
            play("Strum E minor once on every beat. Brush down from the sixth string to the first.", ex(strum(EMIN, 8), 60.0)),
            perform("Four bars of E minor, in time. $PASS", ex(strum(EMIN, 12) + " $EMIN:4", 66.0, lines = true)))
    },
    run {
        lesson("gtr-chord-am", "A minor", "The E minor shape, moved over one string.",
            read(
                say("A minor, written Am, takes three fingers. Index on the first fret of the second string, middle on the second fret of the fourth string, ring on the second fret of the third string.",
                    "Index: second string, first fret", "Middle: fourth string, second fret", "Ring: third string, second fret", ms = 1100, mood = Mood.POINT),
                say("Start the strum on the fifth string and leave the thickest one alone. The open fifth string is the lowest note of this chord.", "Start on the fifth", "Skip the sixth",
                    notes = listOf(AMIN, ""), ms = 1300, mood = Mood.LISTEN),
                say("Look at your E minor shape: two fingers side by side. The same two fingers have moved one string toward the floor, with the index finger added.",
                    "Em", "Am", notes = listOf(EMIN, AMIN), ms = 1500, mood = Mood.THINK)),
            listen("Listen to the A minor chord, strummed and left to ring.", ex("$AMIN:2 r:2 $AMIN:4", 60.0)),
            play("Strum A minor once on every beat, starting on the fifth string.", ex(strum(AMIN, 8), 60.0)),
            perform("Four bars of A minor, in time. $PASS", ex(strum(AMIN, 12) + " $AMIN:4", 66.0, lines = true)))
    },
    run {
        lesson("gtr-chord-d", "D", "A small triangle on the thin strings.",
            read(
                say("D takes three fingers in a small triangle: index on the second fret of the third string, middle on the second fret of the first string, ring on the third fret of the second string.",
                    "Index: third string, second fret", "Middle: first string, second fret", "Ring: second string, third fret", ms = 1100, mood = Mood.POINT),
                say("Start the strum on the fourth string, the open D, and leave the two thickest strings alone.", "Start on the fourth", "Skip the fifth and sixth",
                    notes = listOf(DMAJ, ""), ms = 1300, mood = Mood.LISTEN),
                say("The triangle feels crowded at first. Keep your wrist low, your elbow in, and every finger standing on its tip.", "Low wrist", "Fingers on tips", mood = Mood.THINK)),
            listen("Listen to the D chord, strummed and left to ring.", ex("$DMAJ:2 r:2 $DMAJ:4", 60.0)),
            play("Strum D once on every beat, starting on the fourth string.", ex(strum(DMAJ, 8), 60.0)),
            perform("D, in time, with a bar of rest to relax your hand. $PASS", ex(strum(DMAJ, 4) + " r:4 " + strum(DMAJ, 4) + " " + "$DMAJ:4", 60.0, lines = true)))
    },
    run {
        lesson("gtr-chord-g", "G", "A wide shape that rings all six strings.",
            read(
                say("G takes three fingers, spread wide. Middle finger on the third fret of the sixth string, index on the second fret of the fifth string, ring on the third fret of the first string.",
                    "Middle: sixth string, third fret", "Index: fifth string, second fret", "Ring: first string, third fret", ms = 1100, mood = Mood.POINT),
                say("Strum all six strings. G sounds bright and full, with three open strings ringing in the middle.", "G", notes = listOf(GMAJ), small = "All six strings", ms = 1500, mood = Mood.LISTEN),
                say("Pluck one string at a time to check each rings. If the open ones sound muffled, a finger is leaning on them, so stand it more upright.",
                    "Pluck to check", "Fingers upright", mood = Mood.THINK)),
            listen("Listen to the G chord, strummed and left to ring.", ex("$GMAJ:2 r:2 $GMAJ:4", 60.0)),
            play("Strum G once on every beat. Check that every string rings before you speed up.", ex(strum(GMAJ, 8), 60.0)),
            perform("G, in time, with a bar of rest to relax your hand. $PASS", ex(strum(GMAJ, 4) + " r:4 " + strum(GMAJ, 4) + " " + "$GMAJ:4", 60.0, lines = true)))
    },
    run {
        lesson("gtr-chord-c", "C", "A staircase of three fingers.",
            read(
                say("C takes three fingers in a staircase. Ring finger on the third fret of the fifth string, middle on the second fret of the fourth string, index on the first fret of the second string.",
                    "Ring: fifth string, third fret", "Middle: fourth string, second fret", "Index: second string, first fret", ms = 1100, mood = Mood.POINT),
                say("Start the strum on the fifth string and leave the sixth alone. The open third and first strings ring along.", "Start on the fifth", "Skip the sixth",
                    notes = listOf(CMAJ, ""), ms = 1300, mood = Mood.LISTEN),
                say("Curve each finger so the open strings stay clear. The index finger leans most, so watch the first string.", "Curve the fingers", "Watch the first string", mood = Mood.THINK)),
            listen("Listen to the C chord, strummed and left to ring.", ex("$CMAJ:2 r:2 $CMAJ:4", 60.0)),
            play("Strum C once on every beat, starting on the fifth string.", ex(strum(CMAJ, 8), 60.0)),
            perform("C, in time, with a bar of rest to relax your hand. $PASS", ex(strum(CMAJ, 4) + " r:4 " + strum(CMAJ, 4) + " " + "$CMAJ:4", 60.0, lines = true)))
    },
    run {
        lesson("gtr-chord-power", "Power chords: E5 and A5", "Two or three strings, and a strong sound.",
            read(
                say("Power chords use only two or three notes, which keeps them clean and strong. They are the heart of rock guitar.", "Two or three notes", notes = listOf(E5), ms = 1500, mood = Mood.CHEER),
                say("For E5, play the open sixth string, with your index finger on the second fret of the fifth string and your ring finger on the second fret of the fourth. Strum only those three strings.",
                    "Open sixth", "Fifth string, second fret", "Fourth string, second fret", notes = listOf("E2", "B2", "E3"), ms = 900, mood = Mood.POINT),
                say("A5 is the same shape, one string over: the open fifth string, then the second fret of the fourth and third strings. Strum only those three.",
                    "Open fifth", "Fourth string, second fret", "Third string, second fret", notes = listOf("A2", "E3", "A3"), ms = 900, mood = Mood.LISTEN)),
            listen("Listen to E5 and then A5.", ex("$E5:2 $E5:2 $A5:2 $A5:2", 66.0)),
            play("Strum E5 four times and then A5 four times, one on every beat.", ex(strum(E5, 4) + " " + strum(A5, 4), 66.0)),
            perform("E5 and A5, two bars each, in time. Hold the shape and slide it over. $PASS", ex(strum(E5, 8) + " " + strum(A5, 8), 72.0, lines = true)))
    },
))

private val STRUMS = CourseLevel("gtr-strums", "Strums", "Down strums, down and up, and changing between chords without stopping the beat.", listOf(
    run {
        lesson("gtr-strum-down", "Steady down strums", "Brush down on every beat and keep it even.",
            read(
                say("Hold the pick lightly, or use your thumb, and brush down across the strings. The movement comes from the wrist, not the elbow.",
                    "Loose wrist", "Light grip", "Brush down", mood = Mood.POINT),
                scene("Count one, two, three, four and strum down on each number.", rhythm(4, "0:1 1:1 2:1 3:1", bpm = 66), Mood.LISTEN),
                say("Hold E minor and strum along. Aim for the same loudness on every strum.", "Hold Em", "Same loudness", notes = listOf(EMIN, ""), mood = Mood.CHEER)),
            listen("Listen to steady down strums on E minor, one on every beat.", ex(strum(EMIN, 8), 66.0, lines = true)),
            play("Strum E minor on every beat. The strums wait for you, so find the rhythm in your wrist. $YOUR_TURN", ex(strum(EMIN, 8), 66.0, lines = true)),
            perform("Four bars of down strums on E minor, in time. Count out loud. $PASS", ex(strum(EMIN, 16), 70.0, lines = true)))
    },
    run {
        val pattern = "$EMIN:1 $EMIN:0.5 $EMIN:0.5 $EMIN:1 $EMIN:0.5 $EMIN:0.5"
        lesson("gtr-strum-downup", "Down and up", "The arm swings like a pendulum: down on the beat, up on the and.",
            read(
                say("Strumming down and up is one swinging arm. Down on the number, up on the and, and the hand never stops moving.",
                    "Down", "Up", "Down", "Up", ms = 600, mood = Mood.POINT),
                scene("Count one and two and three and four and. Down is the number, up is the and.",
                    rhythm(4, "0:0.5 0.5:0.5 1:0.5 1.5:0.5 2:0.5 2.5:0.5 3:0.5 3.5:0.5", sub = 2, bpm = 60), Mood.LISTEN),
                say("The up strum is lighter and only brushes the thin strings. Do not try to hit all six.", "Light up", "Thin strings", mood = Mood.THINK),
                say("The pattern to play is down, then down up. Say it as you go: down, down up, down, down up.",
                    "Down", "Down up", "Down", "Down up", ms = 700, mood = Mood.CHEER)),
            listen("Listen to the pattern: down, down up, down, down up.", ex("$pattern $pattern", 60.0, lines = true)),
            play("First, only down and up on every beat. Slow and even. $YOUR_TURN", ex(strum(EMIN, 16, "0.5"), 60.0, lines = true)),
            perform("Now the pattern, down, down up, over four bars. Keep the arm swinging. $PASS", ex("$pattern $pattern $pattern $pattern", 60.0, lines = true)))
    },
    run {
        val gap = "${strum(EMIN, 3)} r:1 ${strum(AMIN, 3)} r:1 ${strum(EMIN, 3)} r:1 ${strum(AMIN, 4)}"
        val nogap = "${strum(EMIN, 4)} ${strum(AMIN, 4)} ${strum(EMIN, 4)} ${strum(AMIN, 4)}"
        lesson("gtr-change-em-am", "Changing chords: Em and Am", "Keep the strumming hand going while the left hand moves.",
            read(
                say("Changing chords is the hardest part of the first months, and everybody finds it hard. Go slowly and keep the strumming hand moving.",
                    "Slow", "Keep the beat", mood = Mood.THINK),
                say("E minor and A minor are cousins. Slide the same two fingers over one string toward the floor, and add your index finger on the second string.",
                    "Em", "Slide over", "Am", notes = listOf(EMIN, "", AMIN), ms = 1100, mood = Mood.POINT),
                say("Change on the one. Strum three beats, spend the fourth beat moving, and land on the next one.",
                    "Em", "Em", "Em", "Move", "Am", "Am", "Am", "Move", notes = listOf(EMIN, EMIN, EMIN, "", AMIN, AMIN, AMIN, ""), ms = 650, mood = Mood.LISTEN)),
            listen("Listen to E minor and A minor with a beat of rest between each bar.", ex(gap, 60.0, lines = true)),
            play("E minor and A minor, one bar each. Take your time on each change, because the strums wait for you.", ex(nogap, 60.0)),
            perform("With a spare beat to move, in time. Three strums, one beat to change. $PASS", ex(gap, 60.0, lines = true)),
            perform("Now with no spare beat: four strums on each chord, and the change happens on the one. $PASS", ex(nogap, 60.0, lines = true)))
    },
    run {
        val loop = "${strum(GMAJ, 4)} ${strum(CMAJ, 4)} ${strum(DMAJ, 4)} ${strum(GMAJ, 4)}"
        lesson("gtr-change-gcd", "G, C and D", "The three chords that fit together in the key of G.",
            read(
                say("G, C and D are the three main chords of the key of G. A great many songs use little else.", "G", "C", "D", notes = listOf(GMAJ, CMAJ, DMAJ), ms = 1000, mood = Mood.CHEER),
                say("From D to G, your ring finger stays at the third fret and only moves over one string. That helps to find the shape.", "D", "Ring stays at the third fret", "G",
                    notes = listOf(DMAJ, "", GMAJ), ms = 1100, mood = Mood.POINT),
                say("From G to C, every finger moves, so think of the C staircase and bring its three fingers down together. Practise that change on its own.",
                    "G", "C", notes = listOf(GMAJ, CMAJ), ms = 1500, mood = Mood.THINK)),
            listen("Listen to the chords: G, C, D, G, a bar of each.", ex(loop, 60.0, lines = true)),
            play("Play the four bars once. The strums wait for you.", ex(loop, 60.0)),
            perform("The four bars twice through, in time. If you miss a change, keep strumming and catch the next one. $PASS", ex("$loop $loop", 60.0, lines = true)),
            perform("Once more, a little quicker. $PASS", ex("$loop $loop", 72.0, lines = true)))
    },
    run {
        val loop = "${strum(GMAJ, 4)} ${strum(EMIN, 4)} ${strum(CMAJ, 4)} ${strum(DMAJ, 4)}"
        lesson("gtr-change-four", "Four chords in a loop", "G, Em, C and D, round and round.",
            read(
                say("G, Em, C and D in a loop sits under a great many songs. Learn it once and you can play along with a lot of music.",
                    "G", "Em", "C", "D", notes = listOf(GMAJ, EMIN, CMAJ, DMAJ), ms = 1000, mood = Mood.CHEER),
                say("G to Em is a small move. Both chords have a finger on the second fret of the fifth string, so play E minor with your index and middle fingers, and the index finger can stay put.",
                    "G", "Index stays", "Em", notes = listOf(GMAJ, "", EMIN), ms = 1100, mood = Mood.POINT),
                say("C to D is the one to practise. Both shapes sit in the middle of the neck, so keep your hand close to the strings and move as one piece.",
                    "C", "D", notes = listOf(CMAJ, DMAJ), ms = 1500, mood = Mood.THINK)),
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
                say("Twinkle, Twinkle, Little Star needs only three chords: G, C and D.", "G", "C", "D", notes = listOf(GMAJ, CMAJ, DMAJ), ms = 900, mood = Mood.POINT),
                say("Bar one stays on G. After that every bar changes in the middle: C then G, C then G, and D then G.",
                    "G", "C", "G", "C", "G", "D", "G", notes = listOf(GMAJ, CMAJ, GMAJ, CMAJ, GMAJ, DMAJ, GMAJ), small = "One strum on every beat", ms = 700, mood = Mood.LISTEN),
                say("Sing it as you go: twinkle, twinkle, little star, how I wonder what you are.", "Twinkle, twinkle,", "little star,", "how I wonder", "what you are", ms = 900, mood = Mood.CHEER)),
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
                say("Line one is a bar of G and a bar of D. Line two is a bar of D and a bar of G.", "G", "D", "D", "G", notes = listOf(GMAJ, DMAJ, DMAJ, GMAJ), ms = 1000, mood = Mood.POINT),
                say("Line three is a bar of G and a bar of C. Line four is a bar of C and a bar of G.", "G", "C", "C", "G", notes = listOf(GMAJ, CMAJ, CMAJ, GMAJ), ms = 1000, mood = Mood.THINK)),
            listen(LISTEN_FIRST, ex(whole, 72.0, beats = 3, lines = true)),
            play("The first two lines. $YOUR_TURN", ex(first, 72.0, beats = 3)),
            memory(FROM_MEMORY, ex(first, 72.0, beats = 3)),
            perform("All four lines, in time. Lean a little on the first strum of every bar. $PASS", ex(whole, 72.0, beats = 3, lines = true)))
    },
    run {
        val first = "${strum(GMAJ, 4)} ${strum(GMAJ, 2)} ${strum(DMAJ, 2)} ${strum(GMAJ, 4)} ${strum(DMAJ, 2)} ${strum(GMAJ, 2)}"
        lesson("gtr-song-susanna", "Oh Susanna", "A bouncy old tune on G and D.",
            read(
                say("Oh Susanna bounces along. Keep your strums steady and let the chords change in the middle of the bar.", "Bouncy", "Steady", mood = Mood.CHEER),
                say("I come from Alabama stays on G. With my banjo on my knee starts on G and turns to D for the last two beats.", "G", "G", "G", "D",
                    notes = listOf(GMAJ, GMAJ, GMAJ, DMAJ), ms = 900, mood = Mood.POINT),
                say("I'm going to Louisiana stays on G. My true love for to see goes D, then home to G.", "G", "G", "D", "G", notes = listOf(GMAJ, GMAJ, DMAJ, GMAJ), ms = 900, mood = Mood.LISTEN)),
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
                say("Line one is two bars of G, then a bar of C and a bar of G.", "G", "G", "C", "G", notes = listOf(GMAJ, GMAJ, CMAJ, GMAJ), ms = 1000, mood = Mood.POINT),
                say("Line two is two bars of G, then a bar of D and home to G. The D pulls the tune toward the end.", "G", "G", "D", "G", notes = listOf(GMAJ, GMAJ, DMAJ, GMAJ), ms = 1000, mood = Mood.THINK)),
            listen(LISTEN_FIRST, ex(whole, 66.0, beats = 3, lines = true)),
            play("The first line. $YOUR_TURN", ex(first, 66.0, beats = 3)),
            memory(FROM_MEMORY, ex(first, 66.0, beats = 3)),
            perform("Both lines, slowly and in time. Let the last chord ring. $PASS", ex("$whole $GMAJ:3", 66.0, beats = 3, lines = true)))
    },
))

/** The guitar course: 24 lessons. The integrator registers it in Courses.of. */
val COURSE_GUITAR: List<CourseLevel> = listOf(HOLDING, NOTES, CHORDS, STRUMS, SONGS)
