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
 * The ukulele course (2.20.0): 20 lessons in five levels, in the notation and shape of engine/Course.kt. Standard tuning,
 * G4 C4 E4 A4 from the fourth string to the first (re-entrant: the G is above the C). Range C4 to A5, nothing outside it.
 * Everything is the strumming hand's, so every exercise is Practice.RIGHT. Chords are written as the strings that ring,
 * in string order, with a note that two strings sound at once written once (see the chord constants).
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

// The four chords. Strings in order from the fourth to the first (G C E A). Where two strings sound the same note (the open
// first string and the second fret of the fourth string are both A; the third fret of the second string and the open fourth
// string are both G) the note is written once: the microphone hears one pitch, and a chord token never repeats a key.
// ponytail: unisons written once, so only C is a four-note token and chordSlack never applies to the other three; the shape
// card can expand them if it wants the four strings drawn.
private const val CMAJ = "G4+C4+E4+C5"   // 0003
private const val AMIN = "A4+C4+E4"      // 2000
private const val FMAJ = "A4+C4+F4"      // 2010
private const val GMAJ = "G4+D4+B4"      // 0232

private val HOLDING = CourseLevel("uke-holding", "Holding it", "How to hold the ukulele, what its four strings are called, and how to tune them.", listOf(
    run {
        val e = ex("A4:1 r:1 A4:1 r:1 A4:1 r:1 A4:2", 60.0, lines = true)
        lesson("uke-hold", "Hold it comfortably", "Resting against your chest, with a loose right arm.",
            read(
                say("Sit up tall and rest the ukulele against your chest, with the neck pointing a little up.", "Sit tall", "Against your chest", "Neck a little up", mood = Mood.POINT),
                say("Your right forearm holds the body to you, and your hand hangs loose over the sound hole.", "Forearm holds it", "Hand over the hole", "Loose wrist"),
                say("Your left hand cups the neck, with the thumb behind it and the fingers curved over the strings. Your body carries the weight, not your hand.",
                    "Thumb behind", "Fingers curved", "Body carries the weight", mood = Mood.POINT),
                say("Nothing should hurt or strain. If your shoulders creep up, let them drop and take a breath.", "Shoulders down", "Breathe", mood = Mood.CHEER)),
            listen("Listen to the open A string, the one nearest the floor, four times.", e),
            play("Pluck the open A string with your right thumb and let it ring. Nothing is pressed with your left hand yet.", e),
            perform("Pluck on every other beat and keep your hand loose. Two bars of clicks count you in. $PASS", e))
    },
    run {
        val e = ex("G4:1 C4:1 E4:1 A4:1 G4:1 C4:1 E4:1 A4:2", 60.0)
        lesson("uke-tune", "Tune the four strings", "Match each string to its note: G, C, E, A.",
            read(
                say("A ukulele has four strings. From the one nearest your face to the one nearest the floor, they are G, C, E and A.", "G", "C", "E", "A",
                    notes = listOf("G4", "C4", "E4", "A4"), small = "Fourth string to first", mood = Mood.POINT),
                say("Say my dog has fleas to remember them. My is G, dog is C, has is E, and fleas is A.", "My", "Dog", "Has", "Fleas",
                    notes = listOf("G4", "C4", "E4", "A4"), mood = Mood.PLAY),
                say("Listen to the G, then the C beside it. The G is higher. That is correct, and it gives the ukulele its bright, close sound.", "G", "C",
                    notes = listOf("G4", "C4"), small = "Higher, then lower", ms = 1100, mood = Mood.LISTEN),
                say("To tune, pluck a string and turn its peg a very little. Tighter goes higher and looser goes lower. Stop when it matches the note you hear.",
                    "Tighter, higher", "Looser, lower", ms = 1200, mood = Mood.POINT)),
            listen("Listen to the four strings in order, G, C, E, A. Hear how the G comes back up.", e),
            play("Pluck each string and compare it with the note you heard. Tune any that sound different. A new ukulele slips out of tune often, so do not worry.", e))
    },
    run {
        val e = ex("A4:1 E4:1 C4:1 G4:1 A4:1 E4:1 C4:1 G4:2", 60.0, lines = true)
        lesson("uke-strings", "The open strings", "Pluck each string and say its name.",
            read(
                say("Strings are counted from the floor. The A string is the first string, then E, then C, and the G string is the fourth.",
                    "First: A", "Second: E", "Third: C", "Fourth: G", notes = listOf("A4", "E4", "C4", "G4"), mood = Mood.POINT),
                say("Open means nothing is pressed down. An open string rings its own note. Pluck it with the pad of your thumb, moving down across the string.",
                    "Open string", "Pad of the thumb", "Down across"),
                scene("Count out loud and pluck once on every beat. Your hand stays loose and the beat stays steady.", rhythm(4, "0:1 1:1 2:1 3:1", bpm = 60), Mood.LISTEN)),
            listen("Listen to the strings from the first to the fourth: A, E, C, G.", e),
            play("Pluck them in that order. Say each name out loud as you play it.", e),
            perform("Now in time, one string on every beat, A, E, C, G, twice. $PASS", e))
    },
))

private val NOTES = CourseLevel("uke-notes", "First notes", "Press a string behind a fret and it sounds higher. A few notes on each string, then a tune.", listOf(
    run {
        val e = ex("A4:1 B4:1 C5:1 B4:1 A4:2", 60.0)
        lesson("uke-a-string", "Frets, and the A string", "Your first fretted notes: A, B and C.",
            read(
                say("Frets are the metal bars across the neck. Press a string behind one and the note sounds higher than the open string.",
                    "Open", "First fret", "Second fret", "Third fret", notes = listOf("A4", "A#4", "B4", "C5"), small = "First string", mood = Mood.POINT),
                say("Press with the tip of a curved finger, just behind the bar and not on top of it. Press until the buzz goes away, and no harder.",
                    "Fingertip", "Just behind the bar", "Curved finger", mood = Mood.POINT),
                say("Fingers are numbered from the index finger: 1 is index, 2 is middle, 3 is ring and 4 is little.", "1 index", "2 middle", "3 ring", "4 little"),
                say("On the first string, the second fret is B and the third fret is C. Use your middle finger for B and your ring finger for C.",
                    "A, open", "B, second fret", "C, third fret", notes = listOf("A4", "B4", "C5"), small = "First string", mood = Mood.LISTEN)),
            listen("Listen to A, B and C, then back down.", e),
            play("Play A, B, C and back down. Press the second fret for B and the third fret for C, and let go for A.", e),
            perform("The same notes in time, one on every beat. $PASS", ex("A4:1 B4:1 C5:1 B4:1 A4:1 B4:1 C5:1 B4:1 A4:2", 66.0, lines = true)))
    },
    run {
        val e = ex("E4:1 F4:1 G4:1 F4:1 E4:2", 60.0)
        lesson("uke-e-string", "The E string", "E, F and G on the second string.",
            read(
                say("The second string is E when it is open. Press the first fret with your index finger and you get F, one step up.",
                    "E, open", "F, first fret", notes = listOf("E4", "F4"), small = "Second string", ms = 900, mood = Mood.POINT),
                say("Press the third fret with your ring finger and you get G. That is the same G as the open fourth string, so this note lives in two places.",
                    "G, third fret", "G, open fourth string", notes = listOf("G4", "G4"), ms = 1100, mood = Mood.THINK),
                say("Play whichever G is easier for you. The app listens for the note, not the string.", "Either G is right", mood = Mood.CHEER)),
            listen("Listen to E, F and G, then back down.", e),
            play("Play E, F, G and back down. $YOUR_TURN", e),
            perform("In time, one note on every beat. $PASS", ex("E4:1 F4:1 G4:1 F4:1 E4:1 F4:1 G4:1 F4:1 E4:2", 66.0, lines = true)))
    },
    run {
        val e = ex("C4:1 D4:1 E4:1 D4:1 C4:2", 60.0)
        lesson("uke-c-string", "The C string", "C, D and E, starting on the lowest note of the ukulele.",
            read(
                say("The third string is C when it is open. Press the second fret with your middle finger and you get D.",
                    "C, open", "D, second fret", notes = listOf("C4", "D4"), small = "Third string", ms = 900, mood = Mood.POINT),
                say("The next note up is E. You could stretch to the fourth fret, but the open second string is also E, so use that one.",
                    "E, fourth fret", "E, open second string", notes = listOf("E4", "E4"), ms = 1100, mood = Mood.THINK),
                say("This open C is the lowest note on the ukulele. It is the same as middle C on a piano.", "C", notes = listOf("C4"), small = "The lowest note", ms = 1200, mood = Mood.CHEER)),
            listen("Listen to C, D and E, then back down.", e),
            play("Play C, D, E and back down. Take E from the open second string. $YOUR_TURN", e),
            perform("In time, one note on every beat. $PASS", ex("C4:1 D4:1 E4:1 D4:1 C4:1 D4:1 E4:1 D4:1 C4:2", 66.0, lines = true)))
    },
    run {
        val e = ex("G4:1 A4:1 B4:1 A4:1 G4:2", 60.0)
        lesson("uke-g-string", "The G string and its twins", "The fourth string, and notes you can find in two places.",
            read(
                say("The fourth string is G when it is open. It is a high G, not a low one, because the ukulele skips the low notes.",
                    "G, open", notes = listOf("G4"), small = "Fourth string", ms = 1200, mood = Mood.POINT),
                say("Press the second fret and you get A, the same note as the open first string.",
                    "A, second fret", "A, open first string", notes = listOf("A4", "A4"), ms = 1100, mood = Mood.THINK),
                say("Press the fourth fret for B, the same as the second fret of the first string. When a note lives in two places, use the one that feels easiest.",
                    "B, fourth fret", "B, first string, second fret", notes = listOf("B4", "B4"), ms = 1200, mood = Mood.CHEER)),
            listen("Listen to G, A and B, then back down.", e),
            play("Play G, A, B and back down. Use whichever string is comfortable for A and B. $YOUR_TURN", e),
            perform("In time, one note on every beat. $PASS", ex("G4:1 A4:1 B4:1 A4:1 G4:1 A4:1 B4:1 A4:1 G4:2", 66.0, lines = true)))
    },
    run {
        val tune = "E4:1 D4:1 C4:2 E4:1 D4:1 C4:2 C4:0.5 C4:0.5 C4:0.5 C4:0.5 D4:0.5 D4:0.5 D4:0.5 D4:0.5 E4:1 D4:1 C4:2"
        lesson("uke-hot-cross-buns", "Hot Cross Buns", "A whole tune from three notes: E, D and C.",
            read(
                say("You already know C, D and E. That is enough for a whole tune: Hot Cross Buns.", "Hot", "cross", "buns", notes = listOf("E4", "D4", "C4"), ms = 800, mood = Mood.CHEER),
                scene("Bar three has eight quick notes, each half a beat. Count one and two and three and four and.",
                    rhythm(4, "0:0.5 0.5:0.5 1:0.5 1.5:0.5 2:0.5 2.5:0.5 3:0.5 3.5:0.5", sub = 2, bpm = 80), Mood.LISTEN)),
            listen("Listen to the tune once through.", ex(tune, 72.0)),
            play("Now play it. The E is the open second string, the D is the second fret of the third string, and the C is the open third string.", ex(tune, 72.0)),
            perform("In time. Keep the quick notes light and even. $PASS", ex(tune, 72.0, lines = true)))
    },
))

private val CHORDS = CourseLevel("uke-chords", "First chords", "Four shapes that open up hundreds of songs: C, A minor, F and G.", listOf(
    run {
        lesson("uke-chord-c", "Your first chord: C", "One ring finger, and you are playing a chord.",
            read(
                say("C is the easiest chord on the ukulele, and it takes one finger. Put your ring finger on the third fret of the first string, the one nearest the floor.",
                    "Ring finger", "Third fret", "First string", mood = Mood.POINT),
                say("Every other string stays open. Strum down across all four and you hear C.", "C", notes = listOf(CMAJ), small = "Strum all four strings", ms = 1400, mood = Mood.LISTEN),
                say("Pluck the strings one at a time first. If one sounds dull or buzzes, move your fingertip closer to the bar and curve it so it does not touch the next string.",
                    "Pluck one by one", "Closer to the bar", "Curve the finger", mood = Mood.THINK)),
            listen("Listen to the C chord, strummed and left to ring.", ex("$CMAJ:2 r:2 $CMAJ:4", 60.0)),
            play("Strum the C chord once on every beat. Brush down with your index finger, from the fourth string to the first.", ex(strum(CMAJ, 8), 60.0)),
            perform("Four bars of C, in time. $PASS", ex(strum(CMAJ, 12) + " $CMAJ:4", 66.0, lines = true)))
    },
    run {
        lesson("uke-chord-am", "A minor", "Another one finger chord, and a softer sound.",
            read(
                say("A minor, written Am, also takes one finger. Put your middle finger on the second fret of the fourth string, the one nearest your face.",
                    "Middle finger", "Second fret", "Fourth string", mood = Mood.POINT),
                say("Strum all four strings. Compare it with C: minor chords sound softer and a little sad.", "C", "Am", notes = listOf(CMAJ, AMIN), ms = 1500, mood = Mood.LISTEN),
                say("That is all it needs. Keep the rest of your hand relaxed, and press just hard enough to stop the buzz.", "One finger", "Relaxed hand", mood = Mood.CHEER)),
            listen("Listen to the A minor chord, strummed and left to ring.", ex("$AMIN:2 r:2 $AMIN:4", 60.0)),
            play("Strum A minor once on every beat. Brush down from the fourth string to the first.", ex(strum(AMIN, 8), 60.0)),
            perform("Four bars of A minor, strummed with a little bounce. $PASS", ex("$AMIN:2 $AMIN:1 $AMIN:1 $AMIN:2 $AMIN:1 $AMIN:1 $AMIN:2 $AMIN:1 $AMIN:1 $AMIN:4", 66.0, lines = true)))
    },
    run {
        lesson("uke-chord-f", "F, with two fingers", "Your A minor, plus one finger.",
            read(
                say("F takes two fingers. Put your middle finger on the second fret of the fourth string, and your index finger on the first fret of the second string.",
                    "Middle finger", "Second fret, fourth string", "Index finger", "First fret, second string", ms = 900, mood = Mood.POINT),
                say("Notice that it is the A minor shape plus one finger. Start from Am, then add the index finger.", "Am", "Add one finger", "F",
                    notes = listOf(AMIN, "", FMAJ), ms = 1200, mood = Mood.THINK),
                say("Pluck each string to check, then strum. This is the first chord that takes patience, so go slowly.", "Pluck, then strum", "Patience", mood = Mood.CHEER)),
            listen("Listen to the F chord, strummed and left to ring.", ex("$FMAJ:2 r:2 $FMAJ:4", 60.0)),
            play("Strum F once on every beat. Take your time getting the shape down first.", ex(strum(FMAJ, 8), 60.0)),
            perform("F, in time, with a bar of rest between to relax your hand. $PASS", ex(strum(FMAJ, 4) + " r:4 " + strum(FMAJ, 4) + " r:4 " + strum(FMAJ, 4), 60.0, lines = true)))
    },
    run {
        lesson("uke-chord-g", "G, with three fingers", "A small triangle of fingers, and the fullest chord so far.",
            read(
                say("G takes three fingers in a small triangle: index on the second fret of the third string, middle on the second fret of the first string, ring on the third fret of the second string.",
                    "Index: third string, second fret", "Middle: first string, second fret", "Ring: second string, third fret", ms = 1100, mood = Mood.POINT),
                say("Strum all four strings. G sounds bright and full.", "G", notes = listOf(GMAJ), small = "Strum all four strings", ms = 1400, mood = Mood.LISTEN),
                say("Keep your wrist low and your elbow in, and curve every finger so it stands on its tip. Pluck one string at a time if anything sounds muffled.",
                    "Low wrist", "Curved fingers", mood = Mood.THINK)),
            listen("Listen to the G chord, strummed and left to ring.", ex("$GMAJ:2 r:2 $GMAJ:4", 60.0)),
            play("Strum G once on every beat. Check that every string rings before you speed up.", ex(strum(GMAJ, 8), 60.0)),
            perform("G, in time, with a bar of rest to relax your hand. $PASS", ex(strum(GMAJ, 4) + " r:4 " + strum(GMAJ, 4) + " " + "$GMAJ:4", 60.0, lines = true)))
    },
))

private val STRUMS = CourseLevel("uke-strums", "Strums", "Down strums, down and up, and changing between chords without stopping the beat.", listOf(
    run {
        lesson("uke-strum-down", "Steady down strums", "Brush down on every beat and keep it even.",
            read(
                say("Let your right hand hang loose and brush down across all four strings with your index finger. The movement comes from the wrist, not the elbow.",
                    "Loose wrist", "Brush, not pluck", "Index finger", mood = Mood.POINT),
                scene("Count one, two, three, four and strum down on each number.", rhythm(4, "0:1 1:1 2:1 3:1", bpm = 66), Mood.LISTEN),
                say("Hold a C chord with your ring finger and strum along. Aim for the same loudness on every strum.", "Hold C", "Same loudness", notes = listOf(CMAJ, ""), mood = Mood.CHEER)),
            listen("Listen to steady down strums on C, one on every beat.", ex(strum(CMAJ, 8), 66.0, lines = true)),
            play("Strum C on every beat. The strums wait for you, so find the rhythm in your wrist. $YOUR_TURN", ex(strum(CMAJ, 8), 66.0, lines = true)),
            perform("Four bars of down strums on C, in time. Count out loud. $PASS", ex(strum(CMAJ, 16), 70.0, lines = true)))
    },
    run {
        val pattern = "$CMAJ:1 $CMAJ:0.5 $CMAJ:0.5 $CMAJ:1 $CMAJ:0.5 $CMAJ:0.5"
        lesson("uke-strum-downup", "Down and up", "The arm swings like a pendulum: down on the beat, up on the and.",
            read(
                say("Strumming down and up is one swinging arm. Down on the number, up on the and, and the hand never stops moving.",
                    "Down", "Up", "Down", "Up", ms = 600, mood = Mood.POINT),
                scene("Count one and two and three and four and. Down is the number, up is the and.",
                    rhythm(4, "0:0.5 0.5:0.5 1:0.5 1.5:0.5 2:0.5 2.5:0.5 3:0.5 3.5:0.5", sub = 2, bpm = 60), Mood.LISTEN),
                say("The up strum is lighter and only brushes the top strings. Do not try to hit all four.", "Light up", "Top strings", mood = Mood.THINK),
                say("The pattern to play is down, then down up. Say it as you go: down, down up, down, down up.",
                    "Down", "Down up", "Down", "Down up", ms = 700, mood = Mood.CHEER)),
            listen("Listen to the pattern: down, down up, down, down up.", ex("$pattern $pattern", 60.0, lines = true)),
            play("First, only down and up on every beat. Slow and even. $YOUR_TURN", ex(strum(CMAJ, 16, "0.5"), 60.0, lines = true)),
            perform("Now the pattern, down, down up, over four bars. Keep the arm swinging. $PASS", ex("$pattern $pattern $pattern $pattern", 60.0, lines = true)))
    },
    run {
        val gap = "${strum(CMAJ, 3)} r:1 ${strum(AMIN, 3)} r:1 ${strum(CMAJ, 3)} r:1 ${strum(AMIN, 4)}"
        lesson("uke-change-c-am", "Changing chords: C and Am", "Keep the right hand going while the left hand moves.",
            read(
                say("Changing chords is the hardest part of the first months, and everybody finds it hard. Go slowly and keep the strumming hand moving.",
                    "Slow", "Keep the beat", mood = Mood.THINK),
                say("From C to Am, lift the ring finger off the first string and put the middle finger down on the second fret of the fourth string. Move both at once.",
                    "Lift the ring finger", "Place the middle finger", ms = 1200, mood = Mood.POINT),
                say("Change on the one. Strum three beats, spend the fourth beat moving, and land on the next one.",
                    "C", "C", "C", "Move", "Am", "Am", "Am", "Move", notes = listOf(CMAJ, CMAJ, CMAJ, "", AMIN, AMIN, AMIN, ""), ms = 650, mood = Mood.LISTEN)),
            listen("Listen to C and A minor with a beat of rest in between each bar.", ex(gap, 60.0, lines = true)),
            play("C and A minor, one bar each. Take your time on each change, because the strums wait for you.", ex("${strum(CMAJ, 4)} ${strum(AMIN, 4)} ${strum(CMAJ, 4)} ${strum(AMIN, 4)}", 60.0)),
            perform("With a spare beat to move, in time. Three strums, one beat to change. $PASS", ex(gap, 60.0, lines = true)),
            perform("Now with no spare beat: four strums on each chord, and the change happens on the one. $PASS",
                ex("${strum(CMAJ, 4)} ${strum(AMIN, 4)} ${strum(CMAJ, 4)} ${strum(AMIN, 4)}", 60.0, lines = true)))
    },
    run {
        val loop = "${strum(CMAJ, 4)} ${strum(AMIN, 4)} ${strum(FMAJ, 4)} ${strum(GMAJ, 4)}"
        lesson("uke-change-loop", "Four chords in a loop", "C, Am, F and G, round and round.",
            read(
                say("C, Am, F and G in a loop sits under a great many songs. Learn it once and you can play along with a lot of music.",
                    "C", "Am", "F", "G", notes = listOf(CMAJ, AMIN, FMAJ, GMAJ), ms = 1000, mood = Mood.CHEER),
                say("Going from Am to F is easy, because the middle finger stays where it is and the index finger joins it.", "Am", "Middle stays", "F",
                    notes = listOf(AMIN, "", FMAJ), ms = 1000, mood = Mood.POINT),
                say("F to G is the one to practise. Three fingers come down together, so work on that change by itself until it feels calm.",
                    "F", "G", notes = listOf(FMAJ, GMAJ), ms = 1500, mood = Mood.THINK)),
            listen("Listen to the loop: C, Am, F, G, a bar of each.", ex(loop, 60.0, lines = true)),
            play("Play the loop once. The strums wait for you.", ex(loop, 60.0)),
            perform("The loop twice through, in time. If you miss a change, keep strumming and catch the next one. $PASS", ex("$loop $loop", 60.0, lines = true)),
            perform("Once more, a little quicker. $PASS", ex("$loop $loop", 72.0, lines = true)))
    },
))

private val SONGS = CourseLevel("uke-songs", "First songs", "Four songs everyone knows, played as chord strums.", listOf(
    run {
        val tune = "${strum(CMAJ, 4)} ${strum(FMAJ, 2)} ${strum(CMAJ, 2)} ${strum(FMAJ, 2)} ${strum(CMAJ, 2)} ${strum(GMAJ, 2)} ${strum(CMAJ, 2)}"
        lesson("uke-song-twinkle", "Twinkle, Twinkle, Little Star", "The first verse on C, F and G.",
            read(
                say("Twinkle, Twinkle, Little Star needs only three chords: C, F and G.", "C", "F", "G", notes = listOf(CMAJ, FMAJ, GMAJ), ms = 900, mood = Mood.POINT),
                say("Bar one stays on C. After that every bar changes in the middle: F then C, F then C, and G then C.",
                    "C", "F", "C", "F", "C", "G", "C", notes = listOf(CMAJ, FMAJ, CMAJ, FMAJ, CMAJ, GMAJ, CMAJ), small = "One strum on every beat", ms = 700, mood = Mood.LISTEN),
                say("Sing it as you go: twinkle, twinkle, little star, how I wonder what you are.", "Twinkle, twinkle,", "little star,", "how I wonder", "what you are", ms = 900, mood = Mood.CHEER)),
            listen(LISTEN_FIRST, ex(tune, 72.0, lines = true)),
            play(YOUR_TURN, ex(tune, 72.0)),
            memory(FROM_MEMORY, ex(tune, 72.0)),
            perform("Now in time, with a strum on every beat. Sing in your head to keep your place. $PASS", ex(tune, 72.0, lines = true)))
    },
    run {
        val first = "${strum(CMAJ, 3)} ${strum(GMAJ, 3)} ${strum(GMAJ, 3)} ${strum(CMAJ, 3)}"
        val whole = "$first ${strum(CMAJ, 3)} ${strum(FMAJ, 3)} ${strum(FMAJ, 3)} ${strum(CMAJ, 3)}"
        lesson("uke-song-birthday", "Happy Birthday", "Three beats to a bar, with C, G and F.",
            read(
                scene("Happy Birthday is in three beats to a bar. Count one, two, three and strum down on each.", rhythm(3, "0:1 1:1 2:1", bpm = 72), Mood.LISTEN),
                say("Line one is a bar of C and a bar of G. Line two is a bar of G and a bar of C.", "C", "G", "G", "C", notes = listOf(CMAJ, GMAJ, GMAJ, CMAJ), ms = 1000, mood = Mood.POINT),
                say("Line three is a bar of C and a bar of F. Line four is a bar of F and a bar of C. Take the F slowly.", "C", "F", "F", "C", notes = listOf(CMAJ, FMAJ, FMAJ, CMAJ), ms = 1000, mood = Mood.THINK)),
            listen(LISTEN_FIRST, ex(whole, 72.0, beats = 3, lines = true)),
            play("The first two lines. $YOUR_TURN", ex(first, 72.0, beats = 3)),
            memory(FROM_MEMORY, ex(first, 72.0, beats = 3)),
            perform("All four lines, in time. Lean a little on the first strum of every bar. $PASS", ex(whole, 72.0, beats = 3, lines = true)))
    },
    run {
        val first = "${strum(CMAJ, 4)} ${strum(CMAJ, 2)} ${strum(GMAJ, 2)} ${strum(CMAJ, 4)} ${strum(GMAJ, 2)} ${strum(CMAJ, 2)}"
        lesson("uke-song-susanna", "Oh Susanna", "A bouncy old tune on C and G.",
            read(
                say("Oh Susanna bounces along. Keep your strums steady and let the chords change in the middle of the bar.", "Bouncy", "Steady", mood = Mood.CHEER),
                say("I come from Alabama stays on C. With my banjo on my knee starts on C and turns to G for the last two beats.", "C", "C", "C", "G",
                    notes = listOf(CMAJ, CMAJ, CMAJ, GMAJ), ms = 900, mood = Mood.POINT),
                say("I'm going to Louisiana stays on C. My true love for to see goes G, then home to C.", "C", "C", "G", "C", notes = listOf(CMAJ, CMAJ, GMAJ, CMAJ), ms = 900, mood = Mood.LISTEN)),
            listen(LISTEN_FIRST, ex(first, 80.0, lines = true)),
            play(YOUR_TURN, ex(first, 80.0)),
            memory(FROM_MEMORY, ex(first, 80.0)),
            perform("In time, with a strum on every beat. $PASS", ex(first, 80.0, lines = true)))
    },
    run {
        val first = "${strum(CMAJ, 6)} ${strum(FMAJ, 3)} ${strum(CMAJ, 3)}"
        val whole = "$first ${strum(CMAJ, 6)} ${strum(GMAJ, 3)} ${strum(CMAJ, 3)}"
        lesson("uke-song-grace", "Amazing Grace", "A slow waltz that lets every chord ring.",
            read(
                scene("Amazing Grace is a slow waltz, three beats to a bar. Take your time and let each chord ring.", rhythm(3, "0:1 1:1 2:1", bpm = 66), Mood.LISTEN),
                say("Line one is two bars of C, then a bar of F and a bar of C.", "C", "C", "F", "C", notes = listOf(CMAJ, CMAJ, FMAJ, CMAJ), ms = 1000, mood = Mood.POINT),
                say("Line two is two bars of C, then a bar of G and home to C. The G pulls the tune toward the end.", "C", "C", "G", "C", notes = listOf(CMAJ, CMAJ, GMAJ, CMAJ), ms = 1000, mood = Mood.THINK)),
            listen(LISTEN_FIRST, ex(whole, 66.0, beats = 3, lines = true)),
            play("The first line. $YOUR_TURN", ex(first, 66.0, beats = 3)),
            memory(FROM_MEMORY, ex(first, 66.0, beats = 3)),
            perform("Both lines, slowly and in time. Let the last chord ring. $PASS", ex("$whole $CMAJ:3", 66.0, beats = 3, lines = true)))
    },
))

/** The ukulele course: 20 lessons. The integrator registers it in Courses.of. */
val COURSE_UKULELE: List<CourseLevel> = listOf(HOLDING, NOTES, CHORDS, STRUMS, SONGS)
