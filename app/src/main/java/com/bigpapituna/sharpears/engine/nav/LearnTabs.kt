package com.bigpapituna.sharpears.engine.nav

import com.bigpapituna.sharpears.engine.subject.Subject

/**
 * 2.18.3, Learn in tabs (Roy: "easier tabs where you could press different learning modes, such as theory, ear training, sight
 * read, and also the current main learning road"). Four tabs across the top of Learn: Road (the course path, the default),
 * Theory (the academy's path), Ear training (the workout and the games) and Sight reading (the levels). They were three rows
 * under the Chords section before, easy to scroll past.
 *
 * Who sees what is the rule the side rows had, moved, not changed: a kid who cannot read yet has the road only (the pup's world
 * is the whole path for them), and the layout's [Simple.learnSideRows] cuts the other three in Simple (its "Show more" brings
 * them). With the road alone there is no tab row at all.
 *
 * Pure functions (LearnTabsTest); ui/LearnScreen.kt asks them. The last tab is kept per profile (Prefs.learnTab).
 */
object LearnTabs {
    enum class Tab(val label: String) {
        ROAD("Road"), THEORY("Theory"), EAR("Ear training"), SIGHT("Sight reading"),
        // 2.21: cooking's three areas (CLAUDE.md "2.21.0 kitchen"): the menu, the eight skills as a short road, what you cooked.
        TONIGHT("Tonight"), SKILLS("Skills"), COOKBOOK("Cookbook");

        /** The preference's and the debug route's spelling (`--es screen learn --es tab ear`). */
        val wire: String get() = when (this) { ROAD -> "road"; THEORY -> "theory"; EAR -> "ear"; SIGHT -> "sight"
            TONIGHT -> "tonight"; SKILLS -> "skills"; COOKBOOK -> "cookbook" }
    }

    /** Piano's four, the 2.18.3 tabs. */
    val PIANO = listOf(Tab.ROAD, Tab.THEORY, Tab.EAR, Tab.SIGHT)

    /**
     * The tabs this person has, in order: always the road; the other three for grown-ups and readers in a layout with them.
     * 2.20: and only the [subject]'s own (Subject.tabs: the strings keep Ear training (2.22.1: not piano's Theory), chess the road). 2.21: a subject
     * with no road of its own (cooking) is its tabs, in every layout: they are the subject, not extras.
     */
    fun tabs(kid: Boolean, reader: Boolean, layout: Layout, subject: Subject = Subject.PIANO): List<Tab> =
        if (Tab.ROAD !in subject.tabs) subject.tabs
        else (if ((!kid || reader) && Simple.learnSideRows(layout)) PIANO else listOf(Tab.ROAD)).filter { it in subject.tabs }

    /**
     * The tab to open: the one asked for (the last one used, or the debug route's) when this person has it, else the first
     * shown (the road; cooking's Tonight).
     */
    fun pick(wanted: Tab?, shown: List<Tab>): Tab = wanted?.takeIf { it in shown } ?: shown.firstOrNull() ?: Tab.ROAD

    /** A tab by its wire name, enum name or label, any case ("ear", "EAR", "Ear training"); null for anything else. */
    fun parse(s: String?): Tab? {
        val t = s?.trim() ?: return null
        return Tab.entries.firstOrNull { it.wire.equals(t, true) || it.name.equals(t, true) || it.label.equals(t, true) }
    }
}
