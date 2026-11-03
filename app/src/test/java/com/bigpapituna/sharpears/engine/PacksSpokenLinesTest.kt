package com.bigpapituna.sharpears.engine

import com.bigpapituna.sharpears.engine.subject.Courses
import com.bigpapituna.sharpears.engine.subject.Subject
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * packs-visuals: the four new subjects' spoken lines are being rendered by the coach voice, keyed by SHA-1 of their text
 * (SpokenCatalog.key). Giving their scenes pictures must not change a word, add or drop a scene. The snapshot holds every
 * step's scene count and each scene's caption and `say` keys, then every catalog key of those lessons, as the 2.20.0
 * content had them. A missing snapshot is written (and the test fails, so it is committed on purpose).
 */
class PacksSpokenLinesTest {
    private val snapshot = File("src/test/resources/packs-spoken-keys.txt")

    private fun dump(): String {
        val lessons = listOf(Subject.UKULELE, Subject.GUITAR, Subject.CHESS, Subject.COOKING).flatMap { Courses.of(it) }.flatMap { it.lessons }
        val out = StringBuilder()
        for (l in lessons) l.steps.forEachIndexed { i, st ->
            out.append("${l.id} step $i ${st.kind} scenes ${st.scenes.size} text ${SpokenCatalog.key(st.text)}\n")
            st.scenes.forEachIndexed { k, sc -> out.append("${l.id} step $i scene $k ${SpokenCatalog.key(sc.caption)} ${SpokenCatalog.key(sc.say)} ${sc.mood}\n") }
        }
        SpokenCatalog.all(lessons = lessons).map(SpokenCatalog::key).sorted().forEach { out.append(it).append('\n') }
        return out.toString()
    }

    @Test fun theNewSubjectsSayExactlyWhatTheySaidIn2200() {
        val now = dump()
        if (!snapshot.exists()) {
            snapshot.parentFile.mkdirs(); snapshot.writeText(now)
            throw AssertionError("snapshot written to $snapshot: commit it")
        }
        assertEquals(snapshot.readText().replace("\r\n", "\n"), now)
    }
}
