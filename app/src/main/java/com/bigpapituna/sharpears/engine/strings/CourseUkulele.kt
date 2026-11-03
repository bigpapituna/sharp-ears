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

// packs-visuals: the scenes' pictures, on the ukulele's neck (Neck.kt counts strings from the floor, "1:3" the A string's third fret).
private val NECK = Neck(Instrument.UKULELE)
private val D = Strum.DOWN
private val U = Strum.UP
private val NO = Strum.NONE
private fun at(spec: String, label: String? = null, strum: Strum = Strum.NONE) = NECK.at(spec, label, strum)
private fun ch(name: String, label: String? = null, strum: Strum = Strum.DOWN) = NECK.chord(name, label, strum)
private fun chords(vararg names: String) = NECK.chords(*names)
private fun neck(vararg frames: FretFrame, ms: Int = 1100) = NECK.board(*frames, ms = ms)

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
                scene("Your right forearm holds the body to you, and your hand hangs loose over the sound hole.", neck(at("4:0 3:0 2:0 1:0", "Hand over the sound hole", D), at("4:0 3:0 2:0 1:0", "Loose wrist", D), ms = 1400), Mood.EXPLAIN),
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
                scene("A ukulele has four strings. From the one nearest your face to the one nearest the floor, they are G, C, E and A.", neck(at("4:0", "G"), at("3:0", "C"), at("2:0", "E"), at("1:0", "A"), ms = 900), Mood.POINT),
                scene("Say my dog has fleas to remember them. My is G, dog is C, has is E, and fleas is A.", neck(at("4:0", "My"), at("3:0", "Dog"), at("2:0", "Has"), at("1:0", "Fleas"), ms = 850), Mood.PLAY),
                scene("Listen to the G, then the C beside it. The G is higher. That is correct, and it gives the ukulele its bright, close sound.", neck(at("4:0", "G, higher"), at("3:0", "C, lower"), ms = 1400), Mood.LISTEN),
                scene("To tune, pluck a string and turn its peg a very little. Tighter goes higher and looser goes lower. Stop when it matches the note you hear.", neck(at("1:0", "Pluck and listen"), at("1:0", "Tighter, higher"), at("1:0", "Looser, lower"), ms = 1300), Mood.POINT)),
            listen("Listen to the four strings in order, G, C, E, A. Hear how the G comes back up.", e),
            play("Pluck each string and compare it with the note you heard. Tune any that sound different. A new ukulele slips out of tune often, so do not worry.", e))
    },
    run {
        val e = ex("A4:1 E4:1 C4:1 G4:1 A4:1 E4:1 C4:1 G4:2", 60.0, lines = true)
        lesson("uke-strings", "The open strings", "Pluck each string and say its name.",
            read(
                scene("Strings are counted from the floor. The A string is the first string, then E, then C, and the G string is the fourth.", neck(at("1:0", "First: A"), at("2:0", "Second: E"), at("3:0", "Third: C"), at("4:0", "Fourth: G"), ms = 1000), Mood.POINT),
                scene("Open means nothing is pressed down. An open string rings its own note. Pluck it with the pad of your thumb, moving down across the string.", neck(at("1:0", "Open string"), at("2:0", "Nothing pressed"), at("3:0", "Thumb, down across"), ms = 1200), Mood.EXPLAIN),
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
                scene("Frets are the metal bars across the neck. Press a string behind one and the note sounds higher than the open string.", neck(at("1:0", "Open"), at("1:1", "First fret"), at("1:2", "Second fret"), at("1:3", "Third fret"), ms = 1000), Mood.POINT),
                scene("Press with the tip of a curved finger, just behind the bar and not on top of it. Press until the buzz goes away, and no harder.", neck(at("1:2", "Fingertip"), at("1:2", "Just behind the bar"), ms = 1500), Mood.POINT),
                scene("Fingers are numbered from the index finger: 1 is index, 2 is middle, 3 is ring and 4 is little.", neck(at("1:1", "1 index"), at("1:2", "2 middle"), at("1:3", "3 ring"), at("1:4", "4 little"), ms = 1000), Mood.EXPLAIN),
                scene("On the first string, the second fret is B and the third fret is C. Use your middle finger for B and your ring finger for C.", neck(at("1:0", "A, open"), at("1:2", "B, second fret"), at("1:3", "C, third fret"), ms = 1200), Mood.LISTEN)),
            listen("Listen to A, B and C, then back down.", e),
            play("Play A, B, C and back down. Press the second fret for B and the third fret for C, and let go for A.", e),
            perform("The same notes in time, one on every beat. $PASS", ex("A4:1 B4:1 C5:1 B4:1 A4:1 B4:1 C5:1 B4:1 A4:2", 66.0, lines = true)))
    },
    run {
        val e = ex("E4:1 F4:1 G4:1 F4:1 E4:2", 60.0)
        lesson("uke-e-string", "The E string", "E, F and G on the second string.",
            read(
                scene("The second string is E when it is open. Press the first fret with your index finger and you get F, one step up.", neck(at("2:0", "E, open"), at("2:1", "F, first fret"), ms = 1300), Mood.POINT),
                scene("Press the third fret with your ring finger and you get G. That is the same G as the open fourth string, so this note lives in two places.", neck(at("2:3", "G, third fret"), at("4:0", "G, open fourth string"), ms = 1400), Mood.THINK),
                scene("Play whichever G is easier for you. The app listens for the note, not the string.", neck(at("2:3 4:0", "Either G is right"), ms = 1600), Mood.CHEER)),
            listen("Listen to E, F and G, then back down.", e),
            play("Play E, F, G and back down. $YOUR_TURN", e),
            perform("In time, one note on every beat. $PASS", ex("E4:1 F4:1 G4:1 F4:1 E4:1 F4:1 G4:1 F4:1 E4:2", 66.0, lines = true)))
    },
    run {
        val e = ex("C4:1 D4:1 E4:1 D4:1 C4:2", 60.0)
        lesson("uke-c-string", "The C string", "C, D and E, starting on the lowest note of the ukulele.",
            read(
                scene("The third string is C when it is open. Press the second fret with your middle finger and you get D.", neck(at("3:0", "C, open"), at("3:2", "D, second fret"), ms = 1300), Mood.POINT),
                scene("The next note up is E. You could stretch to the fourth fret, but the open second string is also E, so use that one.", neck(at("3:4", "E, fourth fret"), at("2:0", "E, open second string"), ms = 1400), Mood.THINK),
                scene("This open C is the lowest note on the ukulele. It is the same as middle C on a piano.", neck(at("3:0", "C, the lowest note"), ms = 1800), Mood.CHEER)),
            listen("Listen to C, D and E, then back down.", e),
            play("Play C, D, E and back down. Take E from the open second string. $YOUR_TURN", e),
            perform("In time, one note on every beat. $PASS", ex("C4:1 D4:1 E4:1 D4:1 C4:1 D4:1 E4:1 D4:1 C4:2", 66.0, lines = true)))
    },
    run {
        val e = ex("G4:1 A4:1 B4:1 A4:1 G4:2", 60.0)
        lesson("uke-g-string", "The G string and its twins", "The fourth string, and notes you can find in two places.",
            read(
                scene("The fourth string is G when it is open. It is a high G, not a low one, because the ukulele skips the low notes.", neck(at("4:0", "G, open"), ms = 1800), Mood.POINT),
                scene("Press the second fret and you get A, the same note as the open first string.", neck(at("4:2", "A, second fret"), at("1:0", "A, open first string"), ms = 1400), Mood.THINK),
                scene("Press the fourth fret for B, the same as the second fret of the first string. When a note lives in two places, use the one that feels easiest.", neck(at("4:4", "B, fourth fret"), at("1:2", "B, first string, second fret"), ms = 1500), Mood.CHEER)),
            listen("Listen to G, A and B, then back down.", e),
            play("Play G, A, B and back down. Use whichever string is comfortable for A and B. $YOUR_TURN", e),
            perform("In time, one note on every beat. $PASS", ex("G4:1 A4:1 B4:1 A4:1 G4:1 A4:1 B4:1 A4:1 G4:2", 66.0, lines = true)))
    },
    run {
        val tune = "E4:1 D4:1 C4:2 E4:1 D4:1 C4:2 C4:0.5 C4:0.5 C4:0.5 C4:0.5 D4:0.5 D4:0.5 D4:0.5 D4:0.5 E4:1 D4:1 C4:2"
        lesson("uke-hot-cross-buns", "Hot Cross Buns", "A whole tune from three notes: E, D and C.",
            read(
                scene("You already know C, D and E. That is enough for a whole tune: Hot Cross Buns.", neck(at("2:0", "Hot"), at("3:2", "cross"), at("3:0", "buns"), ms = 900), Mood.CHEER),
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
                scene("C is the easiest chord on the ukulele, and it takes one finger. Put your ring finger on the third fret of the first string, the one nearest the floor.", neck(at("1:3", "Ring finger, third fret"), ch("C", "First string", NO), ms = 1600), Mood.POINT),
                scene("Every other string stays open. Strum down across all four and you hear C.", neck(ch("C", "Strum all four strings"), ms = 1800), Mood.LISTEN),
                scene("Pluck the strings one at a time first. If one sounds dull or buzzes, move your fingertip closer to the bar and curve it so it does not touch the next string.", neck(at("4:0", "Pluck one by one"), at("3:0", "Pluck one by one"), at("2:0", "Pluck one by one"), at("1:3", "Closer to the bar"), ms = 900), Mood.THINK)),
            listen("Listen to the C chord, strummed and left to ring.", ex("$CMAJ:2 r:2 $CMAJ:4", 60.0)),
            play("Strum the C chord once on every beat. Brush down with your index finger, from the fourth string to the first.", ex(strum(CMAJ, 8), 60.0)),
            perform("Four bars of C, in time. $PASS", ex(strum(CMAJ, 12) + " $CMAJ:4", 66.0, lines = true)))
    },
    run {
        lesson("uke-chord-am", "A minor", "Another one finger chord, and a softer sound.",
            read(
                scene("A minor, written Am, also takes one finger. Put your middle finger on the second fret of the fourth string, the one nearest your face.", neck(at("4:2", "Middle finger, second fret"), ch("Am", "Fourth string", NO), ms = 1600), Mood.POINT),
                scene("Strum all four strings. Compare it with C: minor chords sound softer and a little sad.", neck(ch("C"), ch("Am", "Softer"), ms = 1700), Mood.LISTEN),
                scene("That is all it needs. Keep the rest of your hand relaxed, and press just hard enough to stop the buzz.", neck(ch("Am", "One finger"), ms = 1800), Mood.CHEER)),
            listen("Listen to the A minor chord, strummed and left to ring.", ex("$AMIN:2 r:2 $AMIN:4", 60.0)),
            play("Strum A minor once on every beat. Brush down from the fourth string to the first.", ex(strum(AMIN, 8), 60.0)),
            perform("Four bars of A minor, strummed with a little bounce. $PASS", ex("$AMIN:2 $AMIN:1 $AMIN:1 $AMIN:2 $AMIN:1 $AMIN:1 $AMIN:2 $AMIN:1 $AMIN:1 $AMIN:4", 66.0, lines = true)))
    },
    run {
        lesson("uke-chord-f", "F, with two fingers", "Your A minor, plus one finger.",
            read(
                scene("F takes two fingers. Put your middle finger on the second fret of the fourth string, and your index finger on the first fret of the second string.", neck(at("4:2", "Middle: 4th string, 2nd fret"), at("4:2 2:1", "Index: 2nd string, 1st fret"), ch("F", null, NO), ms = 1400), Mood.POINT),
                scene("Notice that it is the A minor shape plus one finger. Start from Am, then add the index finger.", neck(ch("Am"), at("4:2 2:1", "Add one finger"), ch("F"), ms = 1300), Mood.THINK),
                scene("Pluck each string to check, then strum. This is the first chord that takes patience, so go slowly.", neck(at("4:2", "Pluck"), at("3:0", "Pluck"), at("2:1", "Pluck"), at("1:0", "Pluck"), ch("F", "Then strum"), ms = 900), Mood.CHEER)),
            listen("Listen to the F chord, strummed and left to ring.", ex("$FMAJ:2 r:2 $FMAJ:4", 60.0)),
            play("Strum F once on every beat. Take your time getting the shape down first.", ex(strum(FMAJ, 8), 60.0)),
            perform("F, in time, with a bar of rest between to relax your hand. $PASS", ex(strum(FMAJ, 4) + " r:4 " + strum(FMAJ, 4) + " r:4 " + strum(FMAJ, 4), 60.0, lines = true)))
    },
    run {
        lesson("uke-chord-g", "G, with three fingers", "A small triangle of fingers, and the fullest chord so far.",
            read(
                scene("G takes three fingers in a small triangle: index on the second fret of the third string, middle on the second fret of the first string, ring on the third fret of the second string.", neck(at("3:2", "Index: 3rd string, 2nd fret"), at("3:2 1:2", "Middle: 1st string, 2nd fret"), at("3:2 1:2 2:3", "Ring: 2nd string, 3rd fret"), ms = 1500), Mood.POINT),
                scene("Strum all four strings. G sounds bright and full.", neck(ch("G", "Bright and full"), ms = 1800), Mood.LISTEN),
                scene("Keep your wrist low and your elbow in, and curve every finger so it stands on its tip. Pluck one string at a time if anything sounds muffled.", neck(ch("G", "Curved fingers", NO), at("4:0", "Pluck to check"), at("3:2", "Pluck to check"), at("2:3", "Pluck to check"), at("1:2", "Pluck to check"), ms = 900), Mood.THINK)),
            listen("Listen to the G chord, strummed and left to ring.", ex("$GMAJ:2 r:2 $GMAJ:4", 60.0)),
            play("Strum G once on every beat. Check that every string rings before you speed up.", ex(strum(GMAJ, 8), 60.0)),
            perform("G, in time, with a bar of rest to relax your hand. $PASS", ex(strum(GMAJ, 4) + " r:4 " + strum(GMAJ, 4) + " " + "$GMAJ:4", 60.0, lines = true)))
    },
))

private val STRUMS = CourseLevel("uke-strums", "Strums", "Down strums, down and up, and changing between chords without stopping the beat.", listOf(
    run {
        lesson("uke-strum-down", "Steady down strums", "Brush down on every beat and keep it even.",
            read(
                scene("Let your right hand hang loose and brush down across all four strings with your index finger. The movement comes from the wrist, not the elbow.", neck(at("4:0 3:0 2:0 1:0", "Brush down", D), at("4:0 3:0 2:0 1:0", "From the wrist", D), at("4:0 3:0 2:0 1:0", "Index finger", D), ms = 1100), Mood.POINT),
                scene("Count one, two, three, four and strum down on each number.", rhythm(4, "0:1 1:1 2:1 3:1", bpm = 66), Mood.LISTEN),
                scene("Hold a C chord with your ring finger and strum along. Aim for the same loudness on every strum.", neck(ch("C", "Hold C"), ch("C", "Same loudness"), ch("C", "Same loudness"), ch("C", "Same loudness"), ms = 900), Mood.CHEER)),
            listen("Listen to steady down strums on C, one on every beat.", ex(strum(CMAJ, 8), 66.0, lines = true)),
            play("Strum C on every beat. The strums wait for you, so find the rhythm in your wrist. $YOUR_TURN", ex(strum(CMAJ, 8), 66.0, lines = true)),
            perform("Four bars of down strums on C, in time. Count out loud. $PASS", ex(strum(CMAJ, 16), 70.0, lines = true)))
    },
    run {
        val pattern = "$CMAJ:1 $CMAJ:0.5 $CMAJ:0.5 $CMAJ:1 $CMAJ:0.5 $CMAJ:0.5"
        lesson("uke-strum-downup", "Down and up", "The arm swings like a pendulum: down on the beat, up on the and.",
            read(
                scene("Strumming down and up is one swinging arm. Down on the number, up on the and, and the hand never stops moving.", neck(ch("C", "Down"), ch("C", "Up", U), ch("C", "Down"), ch("C", "Up", U), ms = 650), Mood.POINT),
                scene("Count one and two and three and four and. Down is the number, up is the and.",
                    rhythm(4, "0:0.5 0.5:0.5 1:0.5 1.5:0.5 2:0.5 2.5:0.5 3:0.5 3.5:0.5", sub = 2, bpm = 60), Mood.LISTEN),
                scene("The up strum is lighter and only brushes the top strings. Do not try to hit all four.", neck(ch("C", "Down"), at("1:3 2:0", "Light up, top strings", U), ms = 1200), Mood.THINK),
                scene("The pattern to play is down, then down up. Say it as you go: down, down up, down, down up.", neck(ch("C", "Down"), ch("C", "Down"), at("1:3 2:0", "up", U), ch("C", "Down"), ch("C", "Down"), at("1:3 2:0", "up", U), ms = 600), Mood.CHEER)),
            listen("Listen to the pattern: down, down up, down, down up.", ex("$pattern $pattern", 60.0, lines = true)),
            play("First, only down and up on every beat. Slow and even. $YOUR_TURN", ex(strum(CMAJ, 16, "0.5"), 60.0, lines = true)),
            perform("Now the pattern, down, down up, over four bars. Keep the arm swinging. $PASS", ex("$pattern $pattern $pattern $pattern", 60.0, lines = true)))
    },
    run {
        val gap = "${strum(CMAJ, 3)} r:1 ${strum(AMIN, 3)} r:1 ${strum(CMAJ, 3)} r:1 ${strum(AMIN, 4)}"
        lesson("uke-change-c-am", "Changing chords: C and Am", "Keep the right hand going while the left hand moves.",
            read(
                scene("Changing chords is the hardest part of the first months, and everybody finds it hard. Go slowly and keep the strumming hand moving.", neck(ch("C", "Slow"), ch("Am", "Keep the beat"), ms = 1500), Mood.THINK),
                scene("From C to Am, lift the ring finger off the first string and put the middle finger down on the second fret of the fourth string. Move both at once.", neck(ch("C", "Lift the ring finger", NO), ch("Am", "Place the middle finger", NO), ch("Am", "Both at once"), ms = 1400), Mood.POINT),
                scene("Change on the one. Strum three beats, spend the fourth beat moving, and land on the next one.", neck(ch("C", "C"), ch("C", "C"), ch("C", "C"), at("", "Move"), ch("Am", "Am"), ch("Am", "Am"), ch("Am", "Am"), at("", "Move"), ms = 650), Mood.LISTEN)),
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
                scene("C, Am, F and G in a loop sits under a great many songs. Learn it once and you can play along with a lot of music.", neck(*chords("C", "Am", "F", "G"), ms = 1100), Mood.CHEER),
                scene("Going from Am to F is easy, because the middle finger stays where it is and the index finger joins it.", neck(ch("Am"), at("4:2", "Middle stays"), ch("F"), ms = 1200), Mood.POINT),
                scene("F to G is the one to practise. Three fingers come down together, so work on that change by itself until it feels calm.", neck(ch("F"), ch("G"), ms = 1600), Mood.THINK)),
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
                scene("Twinkle, Twinkle, Little Star needs only three chords: C, F and G.", neck(*chords("C", "F", "G"), ms = 1000), Mood.POINT),
                scene("Bar one stays on C. After that every bar changes in the middle: F then C, F then C, and G then C.", neck(*chords("C", "F", "C", "F", "C", "G", "C"), ms = 750), Mood.LISTEN),
                scene("Sing it as you go: twinkle, twinkle, little star, how I wonder what you are.", neck(ch("C", "Twinkle, twinkle,"), ch("F", "little"), ch("C", "star,"), ch("F", "how I"), ch("C", "wonder"), ch("G", "what you"), ch("C", "are"), ms = 850), Mood.CHEER)),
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
                scene("Line one is a bar of C and a bar of G. Line two is a bar of G and a bar of C.", neck(*chords("C", "G", "G", "C"), ms = 1100), Mood.POINT),
                scene("Line three is a bar of C and a bar of F. Line four is a bar of F and a bar of C. Take the F slowly.", neck(*chords("C", "F", "F", "C"), ms = 1100), Mood.THINK)),
            listen(LISTEN_FIRST, ex(whole, 72.0, beats = 3, lines = true)),
            play("The first two lines. $YOUR_TURN", ex(first, 72.0, beats = 3)),
            memory(FROM_MEMORY, ex(first, 72.0, beats = 3)),
            perform("All four lines, in time. Lean a little on the first strum of every bar. $PASS", ex(whole, 72.0, beats = 3, lines = true)))
    },
    run {
        val first = "${strum(CMAJ, 4)} ${strum(CMAJ, 2)} ${strum(GMAJ, 2)} ${strum(CMAJ, 4)} ${strum(GMAJ, 2)} ${strum(CMAJ, 2)}"
        lesson("uke-song-susanna", "Oh Susanna", "A bouncy old tune on C and G.",
            read(
                scene("Oh Susanna bounces along. Keep your strums steady and let the chords change in the middle of the bar.", neck(ch("C", "Bouncy"), ch("C", "Steady"), ch("G", "Steady"), ch("C", "Steady"), ms = 800), Mood.CHEER),
                scene("I come from Alabama stays on C. With my banjo on my knee starts on C and turns to G for the last two beats.", neck(ch("C", "I come from Alabama"), ch("C", "with my banjo"), ch("C", "on my"), ch("G", "knee"), ms = 1000), Mood.POINT),
                scene("I'm going to Louisiana stays on C. My true love for to see goes G, then home to C.", neck(ch("C", "I'm going to Louisiana"), ch("C", "my true love"), ch("G", "for to"), ch("C", "see"), ms = 1000), Mood.LISTEN)),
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
                scene("Line one is two bars of C, then a bar of F and a bar of C.", neck(*chords("C", "C", "F", "C"), ms = 1100), Mood.POINT),
                scene("Line two is two bars of C, then a bar of G and home to C. The G pulls the tune toward the end.", neck(*chords("C", "C", "G", "C"), ms = 1100), Mood.THINK)),
            listen(LISTEN_FIRST, ex(whole, 66.0, beats = 3, lines = true)),
            play("The first line. $YOUR_TURN", ex(first, 66.0, beats = 3)),
            memory(FROM_MEMORY, ex(first, 66.0, beats = 3)),
            perform("Both lines, slowly and in time. Let the last chord ring. $PASS", ex("$whole $CMAJ:3", 66.0, beats = 3, lines = true)))
    },
))

// ---- Riffs (packs-riffs): one memorable pattern a lesson, built the way the piano course builds a song -------------------------
// Read it, hear all of it, play the first half, play the second half, play it whole, then perform it in time. The riffs are
// either our own, written in a plain style, or old public domain tunes. Every note sits in the first three frets, no note
// repeats within 400 ms at the lesson's tempo (the microphone misses a low note struck again that fast), and the lane puts a
// note on its lowest fret, so the pictures name exactly the places the lane lights.

/** A riff's exercise: [flats] spells the black keys as flats (the blues lick). */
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

/** One bar of the reggae chop: a short chord on each and. */
private fun chop(c: String) = "r:0.5 $c:0.5 r:0.5 $c:0.5 r:0.5 $c:0.5 r:0.5 $c:0.5"

/** One bar of the island strum: beats 1, 2, the and of 2, the and of 3, 4 and the and of 4. */
private fun island(c: String) = "$c:1 $c:0.5 $c:1 $c:0.5 $c:0.5 $c:0.5"

/** Half a bar of the rolling pick: thumb, index, middle, index. */
private fun roll(thumb: String, index: String, middle: String) = "$thumb:0.5 $index:0.5 $middle:0.5 $index:0.5"

/** A bar of the rolling pick: the roll twice. */
private fun rollBar(thumb: String, index: String, middle: String) = "${roll(thumb, index, middle)} ${roll(thumb, index, middle)}"

/** The Saints' cell: three quick notes and a long one. */
private fun cell(a: String, b: String, c: String, d: String) = "$a:0.5 $b:0.5 $c:0.5 $d:2.5"

private val RIFFS = CourseLevel("uke-riffs", "Riffs", "Six short patterns worth knowing by heart: a chop, a strum, a fingerpick, a tune, a hook and a lick.", listOf(
    run {
        val first = "${chop(CMAJ)} ${chop(FMAJ)}"
        val second = "${chop(CMAJ)} ${chop(GMAJ)}"
        riff("uke-riff-chop", "The off-beat chop", "A reggae strum that skips the beat and hits the and.",
            read(
                scene("Reggae leaves the beat empty and plays on the and. Count one and two and three and four and, and strum only on the ands.",
                    neck(at("", "One"), ch("C", "and"), at("", "Two"), ch("C", "and"), at("", "Three"), ch("C", "and"), at("", "Four"), ch("C", "and"), ms = 520), Mood.LISTEN),
                scene("Hold C with your ring finger on the third fret of the first string. Strum down quickly, then ease off the pressure at once, so the chord stops short.",
                    neck(at("1:3", "Ring finger: first string, third fret"), ch("C", "Strum, then ease off"), ms = 1500), Mood.POINT),
                scene("The riff is four bars of four chops each: C, then F, then C, then G.", neck(*chords("C", "F", "C", "G"), ms = 1000), Mood.POINT),
                scene("Beat one of every bar is empty, and that is your time to change chord. Lift, move, and land ready for the first chop.",
                    neck(ch("C", "Last chop"), at("", "Empty beat: change"), ch("F", "First chop"), ms = 1100), Mood.THINK)),
            first, second, "$first $second $first $second r:1 $CMAJ:3", 72.0,
            hear = "Listen to the whole riff, four bars, and hear how the empty beats make it bounce.",
            playFirst = "The first half, C then F. The chords wait for you, so find the chop slowly.",
            playSecond = "The second half, C then G. Use the empty beat to change your fingers.",
            playWhole = "Both halves together, four bars. Keep every chop short and light.",
            performText = "Twice through, ending on one full C strum that rings. Count one and two and three and four and out loud. $PASS")
    },
    run {
        val first = "${island(CMAJ)} ${island(AMIN)}"
        val second = "${island(FMAJ)} ${island(GMAJ)} $CMAJ:4"
        riff("uke-riff-island", "The island strum", "A bouncy calypso strum with a gap on the third beat.",
            read(
                scene("Count one and two and three and four and. You strum on one, on two, on the and after two, on the and after three, on four, and on the and after four.",
                    neck(ch("C", "One", D), at("", "and"), ch("C", "Two", D), ch("C", "and", U), at("", "Three"), ch("C", "and", U), ch("C", "Four", D), ch("C", "and", U), ms = 480), Mood.LISTEN),
                scene("Keep your arm swinging down and up the whole time, like a pendulum. It touches the strings only where the pattern says, and swings past them on the rest.",
                    neck(ch("C", "Down", D), at("", "Up, miss"), ch("C", "Down", D), ch("C", "Up", U), at("", "Down, miss"), ch("C", "Up", U), ch("C", "Down", D), ch("C", "Up", U), ms = 480), Mood.POINT),
                scene("The riff plays this strum on C, then A minor, F and G, and finishes with one long C.", neck(*chords("C", "Am", "F", "G", "C"), ms = 1000), Mood.CHEER)),
            first, second, "$first ${island(FMAJ)} ${island(GMAJ)} $first $second", 72.0,
            hear = "Listen to the whole riff, five bars, and hear the gap on every third beat.",
            playFirst = "The first half, C then A minor. The strums wait for you, so take it slowly.",
            playSecond = "The second half, F, G and the closing C. Land on the one of each bar.",
            playWhole = "Both halves together. Keep the arm swinging, even in the gap.",
            performText = "Twice through, ending on a long C. Keep your arm swinging through every gap. $PASS")
    },
    run {
        val first = "${rollBar("C4", "E4", "C5")} ${rollBar("C4", "E4", "A4")}"
        val second = "${rollBar("C4", "F4", "A4")} ${rollBar("D4", "G4", "B4")} $CMAJ:4"
        riff("uke-riff-roll", "A rolling fingerpick", "Thumb, index, middle, index: a pattern that rolls under four chords.",
            read(
                scene("Fingerpicking plays the strings one at a time. Rest your thumb on the third string, your index finger on the second string and your middle finger on the first string.",
                    neck(at("3:0", "Thumb: third string"), at("2:0", "Index: second string"), at("1:0", "Middle: first string"), ms = 1000), Mood.POINT),
                scene("The pattern is thumb, index, middle, index. On a C chord that is the open third string, the open second string, the first string at the third fret, and the open second string again.",
                    neck(at("3:0", "Thumb"), at("2:0", "Index"), at("1:3", "Middle: third fret"), at("2:0", "Index"), ms = 650), Mood.LISTEN),
                scene("Play the pattern twice in every bar. Then only your left hand changes: A minor, F and G, and one strum of C to finish.",
                    neck(*chords("C", "Am", "F", "G", "C"), ms = 900), Mood.EXPLAIN),
                scene("The G bar is a little different. Pluck the third string at the second fret, then the open fourth string, then the first string at the second fret, then the open fourth string again.",
                    neck(at("3:2", "Thumb: third string, second fret"), at("4:0", "Thumb: open fourth string"), at("1:2", "Middle: first string, second fret"), at("4:0", "Thumb again"), ms = 800), Mood.THINK)),
            first, second, "$first ${rollBar("C4", "F4", "A4")} ${rollBar("D4", "G4", "B4")} $first $second", 66.0,
            hear = "Listen to the whole pattern, four bars of rolling notes and a final strum.",
            playFirst = "The first half, C and A minor. Each bar is the pattern twice, and the notes wait for you.",
            playSecond = "The second half, F and G, then one strum of C. Take the change between bars slowly.",
            playWhole = "Both halves together. Let every note ring into the next.",
            performText = "Twice through, then the closing strum. Keep the notes even, like drops of water. $PASS")
    },
    run {
        val first = "${cell("C4", "E4", "F4", "G4")} ${cell("C4", "E4", "F4", "G4")} ${cell("C4", "E4", "F4", "G4")} ${cell("E4", "C4", "E4", "D4")}"
        val second = "${cell("C4", "E4", "F4", "G4")} ${cell("E4", "C4", "D4", "C4")}"
        riff("uke-riff-saints", "When the Saints", "A marching tune everyone knows, played on five notes.",
            read(
                scene("This tune needs only five notes. The open third string is C, the second fret of the third string is D, and the open second string is E.",
                    neck(at("3:0", "C"), at("3:2", "D"), at("2:0", "E"), ms = 1000), Mood.POINT),
                scene("The first fret of the second string is F, and the open fourth string is G. That is every note you need.",
                    neck(at("2:1", "F"), at("4:0", "G"), ms = 1200), Mood.EXPLAIN),
                scene("The tune begins with three quick notes and a long one: C, E, F, then a long G. You will play that shape again and again.",
                    neck(at("3:0", "C"), at("2:0", "E"), at("2:1", "F"), at("4:0", "G, hold it"), ms = 800), Mood.LISTEN),
                scene("The last line comes home: E, C, D and a long C. D is the second fret of the third string, and C is the open third string.",
                    neck(at("2:0", "E"), at("3:0", "C"), at("3:2", "D"), at("3:0", "C, hold it"), ms = 800), Mood.CHEER)),
            first, second, "$first $second $first $second", 80.0,
            hear = "Listen to the whole tune, six bars, and sing along in your head.",
            playFirst = "The first half, four bars. Three quick notes and a long one, again and again, with a small change in bar four.",
            playSecond = "The second half, two bars. The same opening, then the way home.",
            playWhole = "The whole tune, with both halves joined. The notes wait for you.",
            performText = "Twice through, in time. Keep the three quick notes light and let each long note ring. $PASS")
    },
    run {
        val first = "C4:0.5 D4:0.5 E4:1 A4:0.5 C5:0.5 A4:1 C4:0.5 D4:0.5 E4:1 A4:0.5 B4:0.5 A4:1"
        val body = "E4:0.5 F4:0.5 A4:1 C5:0.5 A4:0.5 F4:1 C4:0.5 D4:0.5 G4:1 B4:0.5 A4:0.5 G4:1"
        val second = "$body $CMAJ:4"
        riff("uke-riff-hook", "A campfire hook", "A hammer-on figure that comes round again on every chord.",
            read(
                scene("A hammer-on is a note you do not pluck. Pluck the open third string, then press its second fret hard with a finger. For now, pluck both notes, so the app can hear each one.",
                    neck(at("3:0", "C: pluck the open string"), at("3:2", "D: press the second fret"), ms = 1400), Mood.POINT),
                scene("The hook starts with that move and lands on the open second string: C, D, E. Bars one, two and four all open with the C and D.",
                    neck(at("3:0", "C"), at("3:2", "D"), at("2:0", "E"), ms = 800), Mood.EXPLAIN),
                scene("Then the first string answers. Open for A, the third fret for C, and back to open. In the A minor bar the second fret gives B instead of C.",
                    neck(at("1:0", "A"), at("1:3", "C: third fret"), at("1:0", "A"), at("1:2", "B: second fret"), ms = 800), Mood.LISTEN),
                scene("The F bar starts on the second string, open then the first fret, E and F. The G bar steps down to finish: B, A, then the open fourth string, G.",
                    neck(at("2:0", "E"), at("2:1", "F: first fret"), at("1:2", "B: first string, second fret"), at("1:0", "A: open"), at("4:0", "G: open fourth string"), ms = 800), Mood.THINK)),
            first, second, "$first $body $first $second", 72.0,
            hear = "Listen to the whole hook, four bars and a closing strum.",
            playFirst = "The first half, the C bar and the A minor bar. The notes wait for you.",
            playSecond = "The second half, the F bar and the G bar, then one strum of C.",
            playWhole = "Both halves together. Make the second note of every pair a little softer.",
            performText = "Twice through, in time. Let the pairs lean into each other. $PASS")
    },
    run {
        val first = "G4:0.5 Bb4:0.5 C5:1 Bb4:0.5 G4:0.5 F4:1 C4:1 Eb4:0.5 F4:0.5 Gb4:0.5 G4:1.5"
        val second = "C5:1 Bb4:0.5 G4:0.5 F4:0.5 Eb4:0.5 C4:1 Eb4:0.5 F4:0.5 Gb4:0.5 F4:0.5 C4:2"
        riff("uke-riff-blues", "A blues lick in C", "A bluesy call and answer from the blues scale, all in the first three frets.",
            read(
                scene("The blues scale gives this lick its sound. C is the open third string, E flat is the third fret of the third string, F is the first fret of the second string, and G flat the second fret.",
                    neck(at("3:0", "C"), at("3:3", "E flat: third fret"), at("2:1", "F: first fret"), at("2:2", "G flat: second fret"), ms = 900), Mood.POINT),
                scene("G is the open fourth string. B flat is the first fret of the first string, and the high C is the third fret of the first string.",
                    neck(at("4:0", "G"), at("1:1", "B flat: first fret"), at("1:3", "High C: third fret"), ms = 1000), Mood.EXPLAIN),
                scene("Bar one climbs G, B flat, C, then falls to F. Bar two starts on C and walks up step by step: E flat, F, G flat, G. The G flat is the blue note.",
                    neck(at("4:0", "G"), at("1:1", "B flat"), at("1:3", "C"), at("1:1", "B flat"), at("4:0", "G"), at("2:1", "F"), at("3:0", "C"), at("3:3", "E flat"), at("2:1", "F"), at("2:2", "G flat: the blue note"), at("4:0", "G"), ms = 450), Mood.LISTEN),
                scene("Bar three comes back down from the high C to the low C. Bar four climbs E flat, F, G flat, drops to F, and settles on a long low C.",
                    neck(at("1:3", "C"), at("1:1", "B flat"), at("4:0", "G"), at("2:1", "F"), at("3:3", "E flat"), at("3:0", "C"), at("3:3", "E flat"), at("2:1", "F"), at("2:2", "G flat"), at("2:1", "F"), at("3:0", "C: hold it"), ms = 450), Mood.CHEER)),
            first, second, "$first $second $first $second", 76.0, flats = true,
            hear = "Listen to the whole lick, four bars, and hear the blue note in bars two and four.",
            playFirst = "The first half, bars one and two. The notes wait for you.",
            playSecond = "The second half, bars three and four, down to the long low C.",
            playWhole = "Both halves together. Lean on the G flat a little.",
            performText = "Twice through, in time. Play it with a little swagger, and lean on the blue note. $PASS")
    },
))

/** The ukulele course: 26 lessons (2.20.2 added the Riffs level). The integrator registers it in Courses.of. */
val COURSE_UKULELE: List<CourseLevel> = listOf(HOLDING, NOTES, CHORDS, STRUMS, SONGS, RIFFS)
