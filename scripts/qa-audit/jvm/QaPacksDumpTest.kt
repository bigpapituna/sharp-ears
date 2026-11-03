package com.bigpapituna.sharpears.qa

import com.bigpapituna.sharpears.engine.*
import com.bigpapituna.sharpears.engine.subject.Courses
import com.bigpapituna.sharpears.engine.subject.Subject
import org.junit.Test
import java.io.File

// THROWAWAY (2.20 QA, scripts/qa-audit/packs_walk.py): dumps each new subject's course to app/build/qa-packs/<subject id>.json
// in course.json's shape (kind, text, game, bpm, beats, notes, groups). Copy into app/src/test/java/com/bigpapituna/sharpears/qa/,
// run `gradlew testDebugUnitTest --tests "*QaPacksDumpTest*"`, delete. Not committed under app/.
class QaPacksDumpTest {
    private fun q(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""
    @Test fun dump() {
        File("build/qa-packs").mkdirs()
        for (subject in Subject.entries.filter { it != Subject.PIANO }) {
            val sb = StringBuilder("[")
            var firstL = true
            for (lv in Courses.of(subject)) for (l in lv.lessons) {
                if (!firstL) sb.append(","); firstL = false
                sb.append("{\"level\":${q(lv.id)},\"id\":${q(l.id)},\"title\":${q(l.title)},\"steps\":[")
                l.steps.forEachIndexed { i, s ->
                    if (i > 0) sb.append(",")
                    sb.append("{\"kind\":${q(s.kind.name)},\"text\":${q(s.text)},\"game\":${q(s.game?.toString() ?: "")},\"scenes\":${s.scenes.size}")
                    val ex = s.exercise
                    if (ex != null) {
                        val song = ex.toSong(l.id, l.title)
                        sb.append(",\"bpm\":${ex.bpm},\"beats\":${ex.beats},\"practice\":${q(ex.practice.name)},\"right\":${q(ex.right)},\"endMs\":${song.durationMs}")
                        sb.append(",\"notes\":[" + song.notes.joinToString(",") { "[${it.midi},${it.startMs},${it.durationMs},${if (it.hand == Hand.RIGHT) 1 else 0}]" } + "]")
                    }
                    sb.append("}")
                }
                sb.append("]}")
            }
            sb.append("]")
            File("build/qa-packs/${subject.id}.json").writeText(sb.toString())
        }
    }
}
