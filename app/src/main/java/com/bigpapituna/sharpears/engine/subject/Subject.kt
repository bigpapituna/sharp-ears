package com.bigpapituna.sharpears.engine.subject

import com.bigpapituna.sharpears.engine.COURSE
import com.bigpapituna.sharpears.engine.CourseLesson
import com.bigpapituna.sharpears.engine.CourseLevel
import com.bigpapituna.sharpears.engine.CoursePath
import com.bigpapituna.sharpears.engine.chess.COURSE_CHESS
import com.bigpapituna.sharpears.engine.cooking.COOK_DINNERS_ID
import com.bigpapituna.sharpears.engine.cooking.COURSE_COOKING
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.engine.cooking.cookLesson
import com.bigpapituna.sharpears.engine.cooking.recipeIdOf
import com.bigpapituna.sharpears.engine.family.Audience
import com.bigpapituna.sharpears.engine.family.Profile
import com.bigpapituna.sharpears.engine.nav.LearnTabs
import com.bigpapituna.sharpears.engine.nav.LearnTabs.Tab.EAR
import com.bigpapituna.sharpears.engine.nav.LearnTabs.Tab.ROAD
import com.bigpapituna.sharpears.engine.strings.COURSE_GUITAR
import com.bigpapituna.sharpears.engine.strings.COURSE_UKULELE

/**
 * 2.20 (docs/PACKS-PLAN.md, "What a subject is"): what a person learns, chosen on Home above Learn. Piano is the base. Each other
 * subject has its own course (the same CourseLevel > CourseLesson > Step shapes, [Courses.of]) and its own progress, namespaced by
 * lesson id [prefix], so nothing in storage changes. Learn shows the chosen subject's course and only its [tabs]; [mic] says
 * whether the subject listens through the note matcher. The choice is kept per profile (Prefs.subject).
 */
enum class Subject(val id: String, val title: String, val prefix: String, val tabs: List<LearnTabs.Tab>, val mic: Boolean) {
    PIANO("piano", "Piano", "", LearnTabs.PIANO, true),
    // 2.22.1 (QA S-02): no Theory on the strings: the theory course is the piano's (the keyboard, the black keys), not theirs.
    // ponytail: hidden until the strings have a theory course of their own; Ear training is shared.
    UKULELE("uke", "Ukulele", "uke-", listOf(ROAD, EAR), true),
    GUITAR("guitar", "Guitar", "gtr-", listOf(ROAD, EAR), true),
    CHESS("chess", "Chess", "chess-", listOf(ROAD), false),
    // 2.21: cooking is three areas (Tonight, Skills, Cookbook), not one road.
    COOKING("cooking", "Cooking", "cook-", listOf(LearnTabs.Tab.TONIGHT, LearnTabs.Tab.SKILLS, LearnTabs.Tab.COOKBOOK), false);

    companion object {
        /** The subject a lesson belongs to, by its id's prefix ("uke-3" is the ukulele's); every other id is piano's. */
        fun of(lessonId: String) = entries.lastOrNull { it.prefix.isNotEmpty() && lessonId.startsWith(it.prefix) } ?: PIANO

        /**
         * The subjects [audience] sees, in chip order. v1: a grown-up all of them, a big kid piano and chess (the plan: "chess for
         * big kids is fine"), a little kid piano alone. With one subject Home shows no chips.
         */
        fun forProfile(audience: Audience): List<Subject> = when (audience) {
            Audience.GROWN_UP -> entries
            Audience.BIG_KID -> listOf(PIANO, CHESS)
            Audience.LITTLE_KID -> listOf(PIANO)
        }

        fun forProfile(profile: Profile): List<Subject> = forProfile(profile.audience)

        /** The subject to show: the one kept ([wanted]) when this person has it, else piano (a pref left from a grown-up's choice). */
        fun pick(wanted: Subject?, shown: List<Subject>): Subject = wanted?.takeIf { it in shown } ?: PIANO

        /** A subject by its id ("uke"), enum name or title, any case; null for anything else (the pref, `--es subject`). */
        fun parse(s: String?): Subject? {
            val t = s?.trim() ?: return null
            return entries.firstOrNull { it.id.equals(t, true) || it.name.equals(t, true) || it.title.equals(t, true) }
        }
    }
}

/** Each subject's course; piano's is [COURSE], the others' are filled by their own files (engine/strings, chess, cooking). */
object Courses {
    fun of(subject: Subject): List<CourseLevel> = when (subject) {
        Subject.PIANO -> COURSE
        Subject.UKULELE -> COURSE_UKULELE
        Subject.GUITAR -> COURSE_GUITAR
        Subject.CHESS -> COURSE_CHESS
        Subject.COOKING -> COURSE_COOKING
    }

    /** Every subject's lessons, piano's first (SpokenCatalog lists them all). */
    fun lessons(): List<CourseLesson> = Subject.entries.flatMap { of(it) }.flatMap { it.lessons }

    /**
     * The lessons whose lines the natural voice has recorded (assets/voice): piano's. The other subjects' lines are in the
     * catalog but not rendered in that voice, so SpokenCatalogTest checks assets/voice against these lessons only. Liam's
     * course folder holds every subject's since 2.21.1 (CoachRulesTest checks it against lessons()).
     * TODO(render job): the natural voice's render of the new subjects' lines removes this exemption: then recorded() is lessons().
     */
    fun recorded(): List<CourseLesson> = of(Subject.PIANO).flatMap { it.lessons }

    /**
     * A lesson of any subject by its id (a debug route, a screen restored after a fold); null when no course has it. 2.21: a
     * Trending recipe ("cook-<id>", from the media host) is a cooking lesson too while it is on the phone.
     */
    fun lesson(id: String): CourseLesson? = of(Subject.of(id)).flatMap { it.lessons }.firstOrNull { it.id == id }
        ?: recipeIdOf(id)?.let(Recipes::find)?.let(::cookLesson)

    /**
     * The road of a subject other than piano: its course as written, every lesson counted, nothing an extra. Piano's road is the
     * person's own CoursePath (the kid pages, placement), which the caller keeps. 2.21: cooking's road is its Skills (the
     * dinners are Tonight's menu, not stops), so a dinner leads on to nothing and the gallery counts the skills. 2.32.0: the
     * skills are seven levels (SKILL_GROUPS); only Dinners is left off. cook-shelves: cooking's Skills tab draws them as open
     * shelves (ui/cooking/Skills.kt), not this road; it still counts them ("3 of 40 lessons") and names a lesson's section.
     */
    fun path(subject: Subject): CoursePath = CoursePath(firstUnitId = "",
        course = of(subject).let { c -> if (subject == Subject.COOKING) c.filter { it.id != COOK_DINNERS_ID } else c })
}
