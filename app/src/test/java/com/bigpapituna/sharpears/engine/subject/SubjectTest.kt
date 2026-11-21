package com.bigpapituna.sharpears.engine.subject

import com.bigpapituna.sharpears.engine.COURSE
import com.bigpapituna.sharpears.engine.CourseLesson
import com.bigpapituna.sharpears.engine.CourseLevel
import com.bigpapituna.sharpears.engine.CoursePath
import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.Step
import com.bigpapituna.sharpears.engine.StepKind
import com.bigpapituna.sharpears.engine.chess.COURSE_CHESS
import com.bigpapituna.sharpears.engine.cooking.COURSE_COOKING
import com.bigpapituna.sharpears.engine.family.Audience
import com.bigpapituna.sharpears.engine.nav.LearnTabs
import com.bigpapituna.sharpears.engine.nav.LearnTabs.Tab
import com.bigpapituna.sharpears.engine.nav.Layout
import com.bigpapituna.sharpears.engine.playground.Game
import com.bigpapituna.sharpears.engine.strings.COURSE_GUITAR
import com.bigpapituna.sharpears.engine.strings.COURSE_UKULELE
import com.bigpapituna.sharpears.engine.subject.Subject.CHESS
import com.bigpapituna.sharpears.engine.subject.Subject.COOKING
import com.bigpapituna.sharpears.engine.subject.Subject.GUITAR
import com.bigpapituna.sharpears.engine.subject.Subject.PIANO
import com.bigpapituna.sharpears.engine.subject.Subject.UKULELE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.20 (docs/PACKS-PLAN.md, "What a subject is"): the subjects, their courses, who sees which, and Learn's tabs per subject. */
class SubjectTest {
    @Test fun theFiveSubjectsAsThePlanWritesThem() {
        assertEquals(listOf("piano", "uke", "guitar", "chess", "cooking"), Subject.entries.map { it.id })
        assertEquals(listOf("", "uke-", "gtr-", "chess-", "cook-"), Subject.entries.map { it.prefix })
        assertEquals(listOf(true, true, true, false, false), Subject.entries.map { it.mic })
        assertEquals(LearnTabs.PIANO, PIANO.tabs)
        assertEquals(listOf(Tab.ROAD, Tab.EAR), UKULELE.tabs)
        assertEquals(listOf(Tab.ROAD), CHESS.tabs)
        assertEquals(listOf(Tab.TONIGHT, Tab.SKILLS, Tab.COOKBOOK), COOKING.tabs)
    }

    @Test fun aLessonBelongsToTheSubjectItsIdStartsWith() {
        assertEquals(UKULELE, Subject.of("uke-1"))
        assertEquals(GUITAR, Subject.of("gtr-power-chords"))
        assertEquals(CHESS, Subject.of("chess-mate-in-1"))
        assertEquals(COOKING, Subject.of("cook-eggs"))
        assertEquals(PIANO, Subject.of("basics-1"))
        assertEquals(PIANO, Subject.of("playground-3"))
        assertEquals(PIANO, Subject.of("uke"))                   // the prefix has its dash
        // Nothing in storage moves: every piano lesson stays piano's.
        for (l in COURSE.flatMap { it.lessons }) assertEquals(l.id, PIANO, Subject.of(l.id))
    }

    @Test fun everySubjectsLessonsCarryItsPrefixAndNoIdIsTwice() {
        for (s in Subject.entries - PIANO) for (l in Courses.of(s).flatMap { it.lessons }) assertEquals(l.id, s, Subject.of(l.id))
        val ids = Courses.lessons().map { it.id }
        assertEquals("unique lesson ids", ids.size, ids.toSet().size)
    }

    @Test fun coursesPickEachSubjectsOwnPianoFirst() {
        assertSame(COURSE, Courses.of(PIANO))
        assertSame(COURSE_UKULELE, Courses.of(UKULELE))
        assertSame(COURSE_GUITAR, Courses.of(GUITAR))
        assertSame(COURSE_CHESS, Courses.of(CHESS))
        assertSame(COURSE_COOKING, Courses.of(COOKING))
        val piano = COURSE.flatMap { it.lessons }
        assertEquals(piano, Courses.lessons().take(piano.size))
        assertSame(piano.first(), Courses.lesson(piano.first().id))
        assertNull(Courses.lesson("uke-no-such-lesson"))
        assertNull(Courses.lesson("no-such-lesson"))
    }

    @Test fun aSubjectsRoadIsItsCourseWithNothingExtra() {
        val lv = CourseLevel("uke-first", "First notes", "", listOf(
            CourseLesson("uke-1", "Holding it", "", listOf(Step(StepKind.READ, "Hold it like this."))),
            CourseLesson("uke-2", "The C string", "", listOf(Step(StepKind.READ, "Pluck the C string.")))))
        val road = CoursePath(firstUnitId = "", course = listOf(lv))
        assertEquals(listOf(lv), road.levels)
        assertFalse(road.isExtra(lv))
        assertEquals(2, road.counted.size)
        assertEquals("uke-1", road.next { false }?.id)
        assertEquals("uke-2", road.after(lv.lessons[0])?.id)
        assertEquals("0 of 2 lessons", road.progressLine({ false }, { false }))
        for (s in Subject.entries - PIANO - COOKING) assertEquals(s.name, Courses.of(s).sumOf { it.lessons.size }, Courses.path(s).lessons.size)
        // 2.21: cooking's road is its skills (eight, then 16 with cook-basics, 40 in seven levels in 2.32.0); the dinners are
        // Tonight's menu, still found by id, leading on to nothing.
        val cooking = Courses.path(COOKING)
        assertEquals(com.bigpapituna.sharpears.engine.cooking.SKILL_GROUPS.map { it.id }, cooking.levels.map { it.id })
        assertEquals(70, cooking.lessons.size)   // cook-basics3: 30 more in five more groups
        assertEquals(70, cooking.counted.size)
        val dinner = Courses.lesson("cook-shakshuka")!!
        assertNull(cooking.levelOf(dinner))
        assertNull(cooking.after(dinner))
    }

    @Test fun littleKidsSeePianoAloneBigKidsChessToo() {
        assertEquals(Subject.entries, Subject.forProfile(Audience.GROWN_UP))
        assertEquals(listOf(PIANO, CHESS), Subject.forProfile(Audience.BIG_KID))
        assertEquals(listOf(PIANO), Subject.forProfile(Audience.LITTLE_KID))
        // A subject kept from another time shows only where the person has it.
        assertEquals(PIANO, Subject.pick(UKULELE, Subject.forProfile(Audience.LITTLE_KID)))
        assertEquals(PIANO, Subject.pick(COOKING, Subject.forProfile(Audience.BIG_KID)))
        assertEquals(CHESS, Subject.pick(CHESS, Subject.forProfile(Audience.BIG_KID)))
        assertEquals(PIANO, Subject.pick(null, Subject.entries))
    }

    @Test fun parseReadsTheIdTheNameAndTheTitle() {
        assertEquals(UKULELE, Subject.parse("uke"))
        assertEquals(UKULELE, Subject.parse(" Ukulele "))
        assertEquals(GUITAR, Subject.parse("GUITAR"))
        assertEquals(COOKING, Subject.parse("cooking"))
        assertNull(Subject.parse("violin"))
        assertNull(Subject.parse(null))
    }

    @Test fun learnShowsOnlyTheSubjectsTabs() {
        assertEquals(LearnTabs.PIANO, LearnTabs.tabs(kid = false, reader = true, layout = Layout.FULL, subject = PIANO))
        // 2.22.1 (QA S-02): the theory course is the piano's (the keyboard, the black keys), so the strings have no Theory tab;
        // one kept from the piano (or `--es tab theory`) opens their road.
        assertEquals(listOf(Tab.ROAD, Tab.EAR), LearnTabs.tabs(kid = false, reader = true, layout = Layout.FULL, subject = UKULELE))
        assertEquals(listOf(Tab.ROAD, Tab.EAR), LearnTabs.tabs(kid = false, reader = true, layout = Layout.FULL, subject = GUITAR))
        assertEquals(Tab.ROAD, LearnTabs.pick(Tab.THEORY, LearnTabs.tabs(kid = false, reader = true, layout = Layout.FULL, subject = GUITAR)))
        assertEquals(listOf(Tab.ROAD), LearnTabs.tabs(kid = false, reader = true, layout = Layout.FULL, subject = CHESS))
        // 2.21: cooking is its three areas, in any layout (it is grown-ups only).
        assertEquals(listOf(Tab.TONIGHT, Tab.SKILLS, Tab.COOKBOOK), LearnTabs.tabs(kid = false, reader = true, layout = Layout.SIMPLE, subject = COOKING))
        // The old rule still comes first: Simple and a kid who cannot read have the road alone, whatever subject has a road.
        for (s in Subject.entries - COOKING) {
            assertEquals(listOf(Tab.ROAD), LearnTabs.tabs(kid = false, reader = true, layout = Layout.SIMPLE, subject = s))
            assertEquals(listOf(Tab.ROAD), LearnTabs.tabs(kid = true, reader = false, layout = Layout.FULL, subject = s))
        }
        // Without a subject it is piano's, as before 2.20.
        for (l in Layout.entries) assertEquals(LearnTabs.tabs(false, true, l, PIANO), LearnTabs.tabs(false, true, l))
    }

    @Test fun theVoiceCatalogHasEverySubjectsLines() {
        val all = SpokenCatalog.all().toSet()
        for (l in Courses.lessons()) {
            for (step in l.steps) assertTrue("${l.id}: ${step.text}", SpokenCatalog.normalize(step.text.replace("\n\n", " ")) in all)
            assertTrue(l.id, SpokenCatalog.normalize("Next: the lesson " + com.bigpapituna.sharpears.engine.theory.spokenNumerals(l.title)) in all)
        }
    }

    @Test fun theGameHooksAsTheOtherBranchesCallThem() {
        val puzzle = Game.ChessPuzzle(theme = "mateIn1", rating = 400..800, count = 5)
        val reach = Game.ChessReach(piece = "knight", from = "d4")
        val cook = Game.CookSession(recipeId = "eggs-three-ways")
        val step = Step(StepKind.PLAY, "Find the mate.", game = puzzle)
        assertNull(step.exercise)
        assertEquals(400..800, (step.game as Game.ChessPuzzle).rating)
        // The parent brief logs a step's game by name: the Playground's keep the enum's, the new ones their class's.
        assertEquals(listOf("ChessPuzzle", "ChessReach", "CookSession"), listOf(puzzle, reach, cook).map { it.name })
        assertEquals("CLAP", Game.CLAP.name)
        assertEquals("SOFT_LOUD_TUNE", Game.SOFT_LOUD_TUNE.toString())
        assertEquals(Game.ChessReach("knight", "d4"), reach)
    }
}
