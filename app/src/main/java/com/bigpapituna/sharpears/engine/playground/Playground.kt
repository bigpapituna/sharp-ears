package com.bigpapituna.sharpears.engine.playground

import com.bigpapituna.sharpears.engine.BUNS_X
import com.bigpapituna.sharpears.engine.CourseLesson
import com.bigpapituna.sharpears.engine.CourseLevel
import com.bigpapituna.sharpears.engine.Exercise
import com.bigpapituna.sharpears.engine.FIND_C
import com.bigpapituna.sharpears.engine.MARY_X
import com.bigpapituna.sharpears.engine.ODE_LINE
import com.bigpapituna.sharpears.engine.Practice
import com.bigpapituna.sharpears.engine.Step
import com.bigpapituna.sharpears.engine.StepKind
import com.bigpapituna.sharpears.engine.bite
import com.bigpapituna.sharpears.engine.dynamics
import com.bigpapituna.sharpears.engine.fingered
import com.bigpapituna.sharpears.engine.fingers
import com.bigpapituna.sharpears.engine.frame
import com.bigpapituna.sharpears.engine.keys
import com.bigpapituna.sharpears.engine.lane
import com.bigpapituna.sharpears.engine.pop
import com.bigpapituna.sharpears.engine.scene
import com.bigpapituna.sharpears.engine.theory.Hit
import com.bigpapituna.sharpears.engine.theory.KeyNames
import com.bigpapituna.sharpears.engine.theory.Mood
import com.bigpapituna.sharpears.engine.theory.RhythmVisual
import com.bigpapituna.sharpears.engine.theory.Scene
import com.bigpapituna.sharpears.engine.theory.Tint
import com.bigpapituna.sharpears.engine.theory.Touch
import com.bigpapituna.sharpears.engine.touch
import com.bigpapituna.sharpears.engine.walk

/*
 * Pup's Playground (2.1, docs/KIDS-PLAN.md section 4): twelve short lessons written as games, the first unit of the
 * course. Kids start here; grown-ups can open it. Each READ step is one to three scenes the pup says over a picture;
 * the games that the embedded player cannot show ([Game]) draw their own stage in ui/playground.
 *
 * Copy: short, warm, second person, sentence case, no em dashes, no percentages, nothing called wrong; pictures carry
 * what letters would (the skin team swaps note names for colours and animals on the keys).
 */

/** The unit's id; Profile.firstUnitId is this for kids. */
const val PLAYGROUND_ID = "playground"

/**
 * A Playground step that draws its own stage (ui/playground's registry) instead of the embedded player. Each still has
 * an ordinary [Step.kind] and exercise, so a screen that does not know the game can play it in the player.
 */
sealed class Game {
    /** The case's name, as the enum's was (the brief's step log sends it). */
    val name: String get() = toString().substringBefore('(')

    companion object {
        /** The Playground's stages, in the enum's old order (the chess cases carry data and are not listed). */
        val entries: List<Game> by lazy { listOf(HIGH_LOW, KEY_HUNT, CLAP, SOFT_LOUD, CONCERT, ECHO, CHORD, SOFT_LOUD_TUNE, SET_LIST, PICK, HAND,
            PEDAL, BALLOONS, CAROUSEL, STRONGMAN, PHOTO, COPY, TAP, BEAT, HIGHER_LOWER, LOUD_QUIET, TEMPO, SKY_CHORD, JAM) }
    }

    /** The pup flies up on high keys and lands on low ones: any-of groups over half the piano, heard by the note matcher (StageKeys). */
    data object HIGH_LOW : Game()
    /** A big keyboard: the dog houses (two black keys), the fences (three) or the Cs light up as they are found. */
    data object KEY_HUNT : Game()
    /** Clap with the pup's drum ([ClapCounter]); the exercise's beats and tempo set the drum. */
    data object CLAP : Game()
    /** Keep the pup asleep with soft notes, wake him with loud ones ([SoftLoudGame]); a toy, it never fails. */
    data object SOFT_LOUD : Game()
    /**
     * Play a song for everyone, in time; passes at [CONCERT_PASS]. The lesson's [concertPlan] says which: pick one of
     * three (the garden's [CONCERT_SONGS], the pond's), the next of the kid's recital songs (the concert hall), or the
     * page's own song for the step (2.3: the workshop's Mary, the treehouse's and the night sky's two each).
     */
    data object CONCERT : Game()
    /**
     * 2.2, copy the pup: each round is a little tune (the notes between two rests of the exercise) that the pup plays,
     * with frogs on lily pads at the pond and lights on the stage in the concert hall, then hears back note by note.
     */
    data object ECHO : Game()
    /** 2.2, the pond's first chord: three keys at once (the exercise's chords), and the pup settles on them. */
    data object CHORD : Game()
    /**
     * 2.2, soft and loud for real: a tune (the exercise's phrases) the usual way, then softly, then loudly, each graded
     * as a whole ([TuneLoudness]); the pup naps or wakes. A toy, it never fails.
     */
    data object SOFT_LOUD_TUNE : Game()
    /**
     * 2.2, pick your three: choose three songs from the shelf ([SHELF]) for the recital and play the start of each once
     * (wait mode). The exercise is the default set's first bite, for a screen that does not know the game.
     */
    data object SET_LIST : Game()
    /**
     * 2.3, the workshop: tap the picture that is right ([pickRounds]: how to sit, a level wrist, a short or long note, the
     * pedal down or up). No microphone; three tries and the round goes by. The exercise is a middle C, for a screen that
     * does not know the game.
     */
    data object PICK : Game()
    /**
     * 2.3, the workshop: the painted hand over big keys, a finger on each key of its home; each round the hand presses
     * a finger and the kid plays the key under it ([handLook]: a bubble under the palm, the finger numbers called).
     */
    data object HAND : Game()
    /** 2.3, the workshop: play a little tune, and the pup plays it back with the sustain pedal down (the soft foot presses it). */
    data object PEDAL : Game()
    /** 2.3, the fair: the pup calls a balloon by its colour (a letter for readers); its key pops it. A round is a bunch of balloons. */
    data object BALLOONS : Game()
    /** 2.3, the fair: C D E F G and back, a run a round; every smooth run spins the carousel faster. */
    data object CAROUSEL : Game()
    /** 2.3, the fair: a heavy note sends the puck up the strongman's pole, the biggest rings the bell. Every height is cheered. */
    data object STRONGMAN : Game()
    /** 2.3, the fair: pick a song from the shelf, play its start three times (three photos), hear it back, send the photo card. */
    data object PHOTO : Game()
    /**
     * 2.3, the treehouse (and once under the stars): copy the pup a phrase at a time. In the treehouse the painted hand
     * plays each note with its finger and the pup calls the fingers; by ear, after the first round only the sound is
     * left ([StageGame.Copy]); under the stars the stars sing the tune.
     */
    data object COPY : Game()
    /**
     * 2.3: the app plays, the kid taps the answer ([StageGame.Tap], [TapQuiz]): which finger the painted hand pressed (then
     * the key), up or down, same or different, which was louder, fast or slow, long or short, happy or sad. The exercise
     * is the sounds it plays, for a screen that does not know the game.
     */
    data object TAP : Game()
    /** 2.3, the night sky: middle C on every beat of the pup's drum or the metronome, a star a beat ([StageGame.Beat], [BeatStars]). */
    data object BEAT : Game()
    /** 2.3, the night sky: a note higher or lower than the pup's ([StageGame.HigherLower], [HigherLowerJudge]); any key that way counts. */
    data object HIGHER_LOWER : Game()
    /** 2.3, the night sky: middle C your usual way, then loud and quiet, each note graded ([StageGame.LoudQuiet], [TuneLoudness]). */
    data object LOUD_QUIET : Game()
    /** 2.3, the night sky: C to G your usual way, then fast and slow ([StageGame.Tempo], [TempoTune]): the rabbit and the turtle. */
    data object TEMPO : Game()
    /** 2.3, the night sky: the happy chord, C E G together, three times ([ChordJudge]); the rain cloud turns into the sun. */
    data object SKY_CHORD : Game()
    /** 2.3, the night sky: any black keys with the band ([StageGame.Jam], [StarJam]), every note a star; a toy, it never fails. */
    data object JAM : Game()
    /*
     * packs (2.20.0, docs/PACKS-PLAN.md "Chess"): a chess step's own stage (ui/chess), graded into the lesson runner. Game was an
     * enum; these carry data, so it is a sealed class with the old entries as data objects. pk-core and pk-content-chess-cook add
     * the same two cases with the same signatures: keep one copy at the merge.
     */
    /** [count] puzzles of [theme] (a Lichess theme: mateIn1, fork...) rated in [rating], each solved with at most one wrong move. */
    data class ChessPuzzle(val theme: String, val rating: IntRange, val count: Int) : Game()
    /** Move [piece] (K Q R B N P, white) standing on [from] ("d4") to every square it can reach on an otherwise empty board. */
    data class ChessReach(val piece: String, val from: String) : Game()
}

/**
 * Where a lesson sits in the pup's world (the map and the album pages). 2.3 adds four places, each with its scene, trail,
 * stickers and album page (ui/world/Scenes.kt, engine/world): the workshop, the treehouse, the night sky and the fair.
 */
enum class Place(val title: String) {
    GARDEN("The garden"), POND("The pond"), CONCERT_HALL("The concert hall"),
    WORKSHOP("The workshop"), TREEHOUSE("The treehouse"), NIGHT_SKY("The night sky"), FAIR("The fair"),
}

/**
 * The Playground's pass mark for playing in time (lesson 7's drum and lesson 12's concert): Perform accuracy in percent.
 * It stands for "two stars": if the skin team's two-star rule lands elsewhere, this follows it.
 */
const val CONCERT_PASS = 60

// ---- Ranges for the any-of exercises ------------------------------------------------------------------------------

/** Every key to the right of middle C, the app's example first. */
private fun high(demo: String) = "$demo|C#4..C8"
/** Every key to the left of middle C. */
private fun low(demo: String) = "$demo|A0..B3"
/**
 * The two-black-key groups (dog houses) and three-black-key groups (fences) in the two octaves around middle C, the
 * nearest first: what the stage's note matcher listens for (StageKeys). One in another octave still counts on the
 * piano: the matcher names it and the hunt takes it (HuntJudge).
 */
internal const val DOG_HOUSES = "C#4|D#4|C#5|D#5"
internal const val FENCES = "F#4|G#4|A#4|F#5|G#5|A#5"
/** Any C a child can reach from the bench. */
internal const val ANY_C = "C4|C2|C3|C5|C6"

internal fun rounds(vararg tokens: String, beats: Int = 2) = tokens.joinToString(" ") { "$it:$beats" }

// ---- Builders -------------------------------------------------------------------------------------------------------

internal fun read(vararg scenes: Scene) = Step(StepKind.READ, scenes.joinToString(" ") { it.caption }, scenes = scenes.toList())
internal fun listen(text: String, ex: Exercise) = Step(StepKind.LISTEN, text, ex)
internal fun play(text: String, ex: Exercise, game: Game? = null) = Step(StepKind.PLAY, text, ex, game = game)
internal fun memory(text: String, ex: Exercise) = Step(StepKind.FROM_MEMORY, text, ex)
internal fun perform(text: String, ex: Exercise, game: Game? = null) = Step(StepKind.PERFORM, text, ex, game = game)
private fun lesson(n: Int, title: String, summary: String, vararg steps: Step) = CourseLesson("playground-$n", title, summary, steps.toList())

// ---- The tunes --------------------------------------------------------------------------------------------------------

/** Lesson 4: up three steps and back down (the pond's left paw walks them too). */
internal val STEPS = Exercise(right = "C4:1 D4:1 E4:2 E4:1 D4:1 C4:2", bpm = 72.0, practice = Practice.RIGHT)
/** Lesson 10: up to G and back, one finger per key; the bite is the climb. */
private val UP_TO_G = Exercise(right = "C4:1 D4:1 E4:1 F4:1 G4:4 F4:1 E4:1 D4:1 C4:4", bpm = 76.0, practice = Practice.RIGHT, phraseEnd = 8.0)
/** Lesson 7: middle C on every beat, two bars (the pond's drum plays it slower and quicker). */
internal val DRUM = Exercise(right = List(8) { "C4:1" }.joinToString(" "), bpm = 80.0, practice = Practice.RIGHT, beatLines = true)

/** A song for the concert: its title, the picture on its card, and the exercise (right hand, the band on the left). */
data class ConcertSong(val title: String, val picture: String, val exercise: Exercise)

/** Lesson 12 offers these three, all learned in the Playground, a little slower than in the course, passing at [CONCERT_PASS]. */
val CONCERT_SONGS = listOf(
    ConcertSong("Hot Cross Buns", "buns", BUNS_X.copy(bpm = 72.0, practice = Practice.RIGHT, pass = CONCERT_PASS, phraseEnd = null)),
    ConcertSong("Mary Had a Little Lamb", "lamb", MARY_X.copy(bpm = 80.0, practice = Practice.RIGHT, pass = CONCERT_PASS, phraseEnd = null)),
    ConcertSong("Ode to Joy", "five", ODE_LINE.copy(left = "C3:4 G2:4 C3:4 G2:4", bpm = 80.0, practice = Practice.RIGHT, pass = CONCERT_PASS, phraseEnd = null)),
)

/** Lesson 7's two pictures: the drum's beat, and a clap on each one (the pond's drum too). */
internal fun drumBeat(words: List<String>, bpm: Int = 80) =
    RhythmVisual(4, 4, bpm, (0 until 4).map { Hit(it.toFloat(), 1f) }, counts = words, loops = 2, pitch = 36)

// ---- The twelve lessons -----------------------------------------------------------------------------------------------

val PLAYGROUND: CourseLevel = CourseLevel(PLAYGROUND_ID, "Pup's Playground", "Twelve little games: high and low, the black keys, your first songs, and a concert.", listOf(
    lesson(1, "High and low", "Make the pup fly with high keys, and land him with low ones.",
        read(
            scene("Keys on the left sound low, like a big bear. Keys on the right sound high, like a little bird.",
                keys("C3", "C6", listOf(frame("C3", "Low"), frame("G3", "Low"), frame("C4"), frame("G4"), frame("C5", "High", Tint.BLUE),
                    frame("C6", "High", Tint.BLUE)), stepMs = 650, names = KeyNames.NONE), Mood.LISTEN),
            scene("Play a high key and I fly up. Play a low key and I land.",
                keys("C3", "C6", listOf(frame("C6", "Fly up", Tint.BLUE), frame("C3", "Land", clear = true), frame("A5", "Fly up", Tint.BLUE, clear = true),
                    frame("E3", "Land", clear = true)), stepMs = 1000, names = KeyNames.NONE), Mood.POINT)),
        play("Fly me up! Play any key on the high side, three times.",
            Exercise(right = rounds(high("C6"), high("G6"), high("C7")), bpm = 60.0, practice = Practice.RIGHT), Game.HIGH_LOW),
        play("Now bring me down to the grass. Play any key on the low side, three times.",
            Exercise(left = rounds(low("C3"), low("G2"), low("C2")), bpm = 60.0, practice = Practice.LEFT), Game.HIGH_LOW),
        play("Now up and down. A high key to fly, a low key to land.",
            Exercise(right = rounds(high("E6"), "r", high("A6"), "r", high("C7"), "r"), left = rounds("r", low("C3"), "r", low("G2"), "r", low("C2")),
                bpm = 60.0), Game.HIGH_LOW)),

    lesson(2, "Two black, three black", "Find the dog house and the fence in the black keys.",
        read(
            scene("Look at the black keys. They sit in little groups of two and three.",
                keys("C3", "B5", listOf(frame("C#3 D#3", "Two"), frame("F#3 G#3 A#3", "Three", Tint.BLUE), frame("C#4 D#4", "Two"),
                    frame("F#4 G#4 A#4", "Three", Tint.BLUE)), stepMs = 950, names = KeyNames.NONE), Mood.POINT),
            scene("Two black keys make my dog house.",
                keys("C3", "B5", listOf(frame("C#3 D#3", "Dog house"), frame("C#4 D#4", "Dog house"), frame("C#5 D#5", "Dog house")),
                    stepMs = 900, names = KeyNames.NONE)),
            scene("Three black keys make my garden fence.",
                keys("C3", "B5", listOf(frame("F#3 G#3 A#3", "Fence", Tint.BLUE), frame("F#4 G#4 A#4", "Fence", Tint.BLUE),
                    frame("F#5 G#5 A#5", "Fence", Tint.BLUE)), stepMs = 900, names = KeyNames.NONE), Mood.CHEER)),
        play("Find my dog house! Play one of its two black keys.",
            Exercise(right = rounds(DOG_HOUSES, DOG_HOUSES, DOG_HOUSES), bpm = 60.0, practice = Practice.RIGHT), Game.KEY_HUNT),
        play("Now find the fence. Play one of its three black keys.",
            Exercise(right = rounds(FENCES, FENCES, FENCES), bpm = 60.0, practice = Practice.RIGHT), Game.KEY_HUNT),
        play("Dog house or fence? Find the one I point at.",
            Exercise(right = rounds(DOG_HOUSES, FENCES, FENCES, DOG_HOUSES, FENCES, DOG_HOUSES), bpm = 60.0, practice = Practice.RIGHT), Game.KEY_HUNT)),

    lesson(3, "Where C lives", "C lives just to the left of the dog house.",
        read(
            scene("Find a dog house. The white key just to its left is C.",
                keys("C3", "B5", listOf(frame("C#4 D#4", "Dog house", Tint.BLUE), frame("C4", "C")), stepMs = 1300, names = KeyNames.NONE), Mood.POINT),
            scene("Every dog house has a C beside it, from low to high.",
                keys("C2", "C6", walk("C2 C3 C4 C5 C6", mapOf(0 to "C", 4 to "C")), stepMs = 700, finale = "C3 C4 C5"), Mood.LISTEN),
            scene("The C nearest the middle is middle C. It is your home key.",
                keys("C3", "B5", listOf(frame("C4", "Middle C")), stepMs = 1500, names = KeyNames.NONE), Mood.CHEER)),
        play("Find a C. Any C will do!",
            Exercise(right = rounds(ANY_C, ANY_C, ANY_C, ANY_C), bpm = 60.0, practice = Practice.RIGHT), Game.KEY_HUNT),
        play("Now middle C, your home key, three times.", Exercise(right = "C4:1 r:1 C4:1 r:1 C4:2", bpm = 66.0, practice = Practice.RIGHT)),
        listen("Listen to every C, from low to high.", FIND_C),
        play("Now play every C, from low to high. Your left hand takes the low ones.", FIND_C)),

    lesson(4, "Pup's steps", "Walk up and down three white keys with the pup.",
        read(
            scene("Here are three steps going up: C, D and E.", keys("A3", "G4", walk("C4 D4 E4"), stepMs = 750), Mood.POINT),
            scene("Your thumb takes C, the next finger D, and the middle finger E.",
                fingers("C4 D4 E4 F4 G4", "", intro = false, steps = fingered("C4 D4 E4", "1 2 3"), stepMs = 750)),
            scene("Up the steps and back down again.", lane(STEPS.right, bpm = 72), Mood.LISTEN)),
        listen("Listen to me walk up and down.", STEPS),
        play("Your turn. Walk up the steps and back down.", STEPS),
        play("Now start at the top: down the steps and back up.", Exercise(right = "E4:1 D4:1 C4:2 C4:1 D4:1 E4:2", bpm = 72.0, practice = Practice.RIGHT)),
        memory("Once more, up and down, all by yourself. The names are hidden now.", STEPS)),

    lesson(5, "Hot Cross Buns", "Your three steps make a whole song.",
        read(
            scene("This song walks down your three steps.", lane(BUNS_X.bite().right, bpm = 80), Mood.LISTEN),
            scene("Sing it while you play: hot cross buns!", pop("Hot", "cross", "buns", notes = listOf("E4", "D4", "C4"), stepMs = 750), Mood.PLAY)),
        listen("Listen to the start of the song. The band plays along.", BUNS_X.copy(practice = Practice.RIGHT).bite()),
        play("Your turn: hot cross buns, hot cross buns.", BUNS_X.copy(practice = Practice.RIGHT).bite()),
        memory("Once more, all by yourself. The names are hidden now.", BUNS_X.copy(practice = Practice.RIGHT).bite()),
        play("Now the whole song. In the middle the notes go quick: one a penny, two a penny.", BUNS_X.copy(practice = Practice.RIGHT, phraseEnd = null))),

    lesson(6, "Copy the pup", "The pup plays a little tune. Play it back by ear.",
        read(
            scene("I play a few notes. You listen, then play them back.",
                keys("A3", "G4", listOf(frame("E4", "Me"), frame("C4", "Me"), frame("E4", "You", Tint.BLUE, clear = true), frame("C4", "You", Tint.BLUE)),
                    stepMs = 850, names = KeyNames.NONE), Mood.LISTEN),
            scene("We start with two notes, then try three.",
                keys("A3", "G4", walk("E4 C4") + walk("C4 D4 E4", clearFirst = true), stepMs = 650, names = KeyNames.NONE), Mood.POINT),
            scene("I play each tune twice. If it slips away, that is fine: listen again and have another go.",
                keys("A3", "G4", walk("E4 C4") + walk("E4 C4", clearFirst = true), stepMs = 650, names = KeyNames.NONE), Mood.THINK)),
        listen("My turn. Listen to two notes, twice.", Exercise(right = "E4:1 C4:2 r:1 E4:1 C4:2", bpm = 72.0, practice = Practice.RIGHT)),
        memory("Your turn! Play my two notes back.", Exercise(right = "E4:1 C4:2", bpm = 72.0, practice = Practice.RIGHT)),
        listen("My turn again. Three notes this time.", Exercise(right = "C4:1 D4:1 E4:2 r:1 C4:1 D4:1 E4:2", bpm = 72.0, practice = Practice.RIGHT)),
        memory("Your turn! Play all three back.", Exercise(right = "C4:1 D4:1 E4:2", bpm = 72.0, practice = Practice.RIGHT)),
        listen("Last one. Three notes going down. Do you know this one?", Exercise(right = "E4:1 D4:1 C4:2 r:1 E4:1 D4:1 C4:2", bpm = 72.0, practice = Practice.RIGHT)),
        memory("Your turn! Play them back.", Exercise(right = "E4:1 D4:1 C4:2", bpm = 72.0, practice = Practice.RIGHT))),

    lesson(7, "The steady drum", "Clap with the pup's drum, then play C on every beat.",
        read(
            scene("Music has a heartbeat. I keep it on my drum: boom, boom, boom, boom.", drumBeat(listOf("Boom", "boom", "boom", "boom")), Mood.LISTEN),
            scene("Clap once on every boom. Not faster, not slower: just with me.", drumBeat(listOf("Clap", "clap", "clap", "clap")), Mood.PLAY)),
        play("Clap with my drum! One clap on every boom.", DRUM, Game.CLAP),
        play("Now my drum goes slowly. Wait for each boom, then clap.", DRUM.copy(bpm = 60.0), Game.CLAP),
        perform("Now play middle C on every boom. The clicks count you in, and the notes keep moving.", DRUM.copy(pass = CONCERT_PASS))),

    lesson(8, "Mary Had a Little Lamb", "A lamb comes to the pond, on four keys.",
        read(
            scene("Mary's lamb walks on four keys: C, D, E and G.", keys("A3", "A4", walk("C4 D4 E4 G4"), stepMs = 700), Mood.POINT),
            scene("Three E notes come in a row. Lift your finger a little between them.",
                touch("E4 E4 E4", Touch.STACCATO, labels = listOf("Lift between"), stepMs = 520))),
        listen("Listen to the start of the song.", MARY_X.copy(practice = Practice.RIGHT).bite()),
        play("Your turn: Mary had a little lamb.", MARY_X.copy(practice = Practice.RIGHT).bite()),
        memory("Once more, all by yourself. The names are hidden now.", MARY_X.copy(practice = Practice.RIGHT).bite()),
        play("Now the whole line: little lamb, little lamb.", MARY_X.copy(practice = Practice.RIGHT, phraseEnd = null))),

    lesson(9, "Left paw", "Your left hand joins in on a low C.",
        read(
            scene("Your left hand is a paw too. Its little finger plays the C below the middle.",
                fingers(right = "", left = "G3 F3 E3 D3 C3", steps = fingered("C3 C3", "5 5", right = false, labels = mapOf(0 to "Little finger")), stepMs = 800),
                Mood.POINT),
            scene("Play it on every boom, four times.", lane("", "C3:1 C3:1 C3:1 C3:1", bpm = 72), Mood.LISTEN),
            scene("Then hold it down while your right hand plays on top.", lane("E4:1 D4:1 C4:2", "C3:4", bpm = 72))),
        // The left paw's low C is always its little finger, as the scene says (worked out alone, it would be the thumb).
        play("Low C with your little finger, four times.", Exercise(left = "C3:1 C3:1 C3:1 C3:1", bpm = 72.0, practice = Practice.LEFT, leftFingers = "5 5 5 5")),
        play("Left paw, right paw: low C, then middle C, back and forth.",
            Exercise(right = "r:1 C4:1 r:1 C4:1 r:1 C4:1 r:1 C4:1", left = "C3:1 r:1 C3:1 r:1 C3:1 r:1 C3:1 r:1", bpm = 72.0, leftFingers = "5 5 5 5")),
        play("Hold the low C while your right hand plays hot cross buns.",
            Exercise(right = "E4:1 D4:1 C4:2 E4:1 D4:1 C4:2", left = "C3:4 C3:4", bpm = 72.0, leftFingers = "5 5"))),

    lesson(10, "Up to G", "Five fingers, five keys, all the way up to G.",
        read(
            scene("Five fingers, five keys: C, D, E, F and G.", fingers("C4 D4 E4 F4 G4", ""), Mood.POINT),
            scene("Climb up to G with one finger on each key, then come back down.",
                fingers("C4 D4 E4 F4 G4", "", intro = false, steps = fingered("C4 D4 E4 F4 G4 F4 E4 D4 C4", "1 2 3 4 5 4 3 2 1"), stepMs = 520), Mood.LISTEN)),
        listen("Listen to me climb to G and back.", UP_TO_G),
        play("Your turn. One finger for each key.", UP_TO_G),
        memory("Once more, all by yourself. The names are hidden now.", UP_TO_G),
        play("Now a real tune that uses all five fingers.", ODE_LINE.bite())),

    lesson(11, "Soft and loud", "Soft notes keep the pup asleep. A loud one wakes him up.",
        read(
            scene("Time for my nap. Soft notes sound like a lullaby.",
                dynamics("C4 E4 G4 E4 C4", listOf(36, 34, 32, 30, 28), mapOf(0 to "Soft"), stepMs = 800), Mood.LISTEN),
            scene("A loud note goes boom and wakes me up!",
                dynamics("C4 C4 C4", listOf(36, 34, 118), mapOf(0 to "Soft", 2 to "Loud"), stepMs = 950), Mood.CHEER),
            scene("I can only guess how loud you play. My ears are not perfect at this, so it is just for fun.",
                dynamics("C4 C4 C4 C4", listOf(40, 104, 40, 104), mapOf(0 to "Soft", 1 to "Loud"), stepMs = 700), Mood.THINK)),
        play("Play middle C. Soft keeps me asleep, loud wakes me up!", SoftLoud.exercise(), Game.SOFT_LOUD),
        read(scene("Shh, that was lovely. Here is my lullaby. Goodnight!", dynamics("G4 E4 D4 C4", listOf(34, 30, 26, 22), mapOf(0 to "Soft"), stepMs = 900), Mood.LISTEN))),

    lesson(12, "Pup's concert", "Play a song for everyone, with the band.",
        read(
            scene("Tonight is my concert, and you are the star!", pop("The lights", "The band", "And you!", notes = listOf("C4+E4+G4", "F4+A4+C5", "G4+B4+D5"), stepMs = 800),
                Mood.CHEER),
            scene("Pick a song. The notes keep moving, so if you slip, just keep going.", lane(BUNS_X.bite().right, "C3:4 C3:4", bpm = 72), Mood.POINT)),
        perform("Play your song for everyone, right to the end!", CONCERT_SONGS.first().exercise, Game.CONCERT),
        perform("Everyone wants more! Pick a song for an encore.", CONCERT_SONGS[1].exercise, Game.CONCERT),
        read(scene("Listen to them cheer. Take a bow, piano player!", pop("Bravo", "bravo", "bravo!", notes = listOf("C4+E4+G4", "E4+G4+C5", "G4+C5+E5"), stepMs = 700),
            Mood.CHEER))),
))

/** Where each Playground lesson sits in the pup's world, from its page (engine/playground/Pages.kt). */
val PLAYGROUND_PLACES: Map<String, Place> by lazy { PLAYGROUND_PAGES.flatMap { p -> p.lessonIds.map { it to p.place } }.toMap() }

/** The plan's short path for big kids (section 4): these five, then Basics. */
val BIG_KID_LESSONS: List<String> = listOf(2, 3, 6, 7, 12).map { "playground-$it" }

/**
 * Lessons with any-of ranges ("any key above C4", "a dog house", "any D"), on every page: the player's octave hint stays
 * off there, the octave is the point.
 */
val ANY_OF_LESSONS: Set<String> by lazy {
    PLAYGROUND_LEVELS.flatMap { it.lessons }
        .filter { l -> l.steps.any { s -> s.exercise?.let { '|' in it.right || '|' in it.left } == true } }.map { it.id }.toSet()
}
