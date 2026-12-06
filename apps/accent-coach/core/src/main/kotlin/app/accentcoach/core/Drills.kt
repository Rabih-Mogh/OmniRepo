package app.accentcoach.core

/** Where in a word a lesson's sounds are judged. */
enum class Where { ANY, START, END }

/**
 * A lesson on one sound: how it is [made], the [slip] most often made with it, and the
 * words of its drill. Each of [pairs] is two words that differ in that sound only, the
 * first of them having it ("think", "sink").
 *
 * A lesson can also be on several sounds or runs of sounds ("str", "spr"), its
 * [targets], judged [where] they come in a word; [sound] is then how they are shown.
 * [group] is the heading the lesson is listed under.
 */
data class Lesson(
    val id: String,
    val title: String,
    val sound: String,
    val made: String,
    val slip: String,
    val words: List<Word>,
    val pairs: List<Pair<Word, Word>>,
    val targets: List<List<String>> = listOf(listOf(sound)),
    val where: Where = Where.ANY,
    val group: String = "",
) {
    /** True for a lesson on a single sound wherever it comes, which most are. */
    val single: Boolean get() = targets.size == 1 && targets[0].size == 1 && where == Where.ANY

    /** The lesson's sound in a few letters, for a list: the first of them, with a mark that there are more. */
    val badge: String get() = targets.first().joinToString("") + if (targets.size > 1) "…" else ""

    /** Whether the lesson is the one to go to for [phoneme]. */
    fun teaches(phoneme: String): Boolean = targets.any { it.size == 1 && it[0] == phoneme }

    /** Which of a word's [phonemes] the lesson judges. */
    fun judged(phonemes: List<String>): Set<Int> = targets.flatMap { run ->
        val at = when (where) {
            Where.START -> listOf(0)
            Where.END -> listOf(phonemes.size - run.size)
            Where.ANY -> (0..phonemes.size - run.size).toList()
        }
        at.filter { it >= 0 && phonemes.subList(it, it + run.size) == run }.flatMap { it until it + run.size }
    }.toSet()

    /** What the drill asks for, in order: each word on its own, then each pair. */
    val items: List<DrillItem> = words.map { DrillItem(listOf(it)) } + pairs.map { DrillItem(listOf(it.first, it.second)) }
}

/** One thing to say in a drill: a word, or the two words of a pair. */
data class DrillItem(val words: List<Word>) {
    val text: String get() = words.joinToString(", ") { it.text }
    val isPair: Boolean get() = words.size > 1
}

/** How the lesson's sound came out in one item of its drill. */
enum class Said {
    /** As a native speaker says it. */
    NATIVE,
    /** Close, but a little foreign. */
    CLOSE,
    /** Another sound, or none. */
    OFF,
    /** Nothing was heard at all. */
    UNHEARD,
}

/** [judged] are the sounds the drill is about; the rest of the word is in [assessment]. */
data class DrillResult(val said: Said, val judged: List<PhonemeResult>, val assessment: Assessment)

/**
 * Judges the items of a lesson's drill. Only the lesson's sound counts: a word is said
 * well when that sound was, whatever happened to the others. In a pair it is the sound
 * the two words differ in that counts, in both words, so "think, sink" is only right
 * when the two were told apart.
 */
object Drills {

    fun sentence(lesson: Lesson, item: DrillItem): Sentence = Sentence(lesson.id, lesson.title, item.text, item.words)

    /** The item's native sounds word by word, each with whether it is one the drill judges. */
    fun sounds(lesson: Lesson, item: DrillItem): List<List<Pair<String, Boolean>>> {
        val words = item.words.map { Phonemes.normalize(it.phonemes) }
        return words.map { word ->
            val judged = lesson.judged(word)
            word.mapIndexed { i, p ->
                p to if (item.isPair) words.any { it.getOrNull(i) != p } else i in judged
            }
        }
    }

    fun judge(lesson: Lesson, item: DrillItem, heard: List<String>): DrillResult =
        judgeTimed(lesson, item, heard.map { HeardPhoneme(it, -1) })

    /** As [judge], with when each sound was heard and how sure the recogniser was of it. */
    fun judgeTimed(lesson: Lesson, item: DrillItem, heard: List<HeardPhoneme>): DrillResult {
        val assessment = Assessor.assessTimed(sentence(lesson, item), heard)
        if (assessment.heard.isEmpty()) return DrillResult(Said.UNHEARD, emptyList(), assessment)
        val marks = sounds(lesson, item)
        val judged = marks.flatMapIndexed { w, word ->
            val expected = assessment.words[w].phonemes.filter { it.expected != null }
            word.indices.filter { word[it].second }.map { expected[it] }
        }
        val said = when {
            judged.any { it.verdict == Verdict.WRONG || it.verdict == Verdict.MISSING } -> Said.OFF
            // A run of consonants broken up or led into by a vowel ("es-treet", "sitreet") isn't the run.
            marks.indices.any { w -> intruded(marks[w].map { it.second }, assessment.words[w].phonemes) } -> Said.OFF
            judged.any { it.verdict == Verdict.CLOSE } -> Said.CLOSE
            else -> Said.NATIVE
        }
        return DrillResult(said, judged, assessment)
    }

    /** Whether a vowel that isn't the word's was heard inside, just before or just after a run of two or more judged sounds. */
    private fun intruded(judged: List<Boolean>, said: List<PhonemeResult>): Boolean {
        var e = 0
        for (p in said) {
            if (p.expected != null) {
                e++
                continue
            }
            if (p.heard == null || !Phonemes.isVowel(p.heard)) continue
            // The extra sound sits between the expected sounds e-1 and e.
            val before = judged.getOrElse(e - 1) { false }
            val after = judged.getOrElse(e) { false }
            val inRun = before && after
            val leadsIn = after && judged.getOrElse(e + 1) { false } && !Phonemes.isVowel(said.firstOrNull { it.expected != null }?.expected ?: "") && e == 0
            val trails = before && judged.getOrElse(e - 2) { false } && e == judged.size
            if (inRun || leadsIn || trails) return true
        }
        return false
    }

    /** A drill has gone well, and its lesson counts as learned, with three items in four native. */
    fun learned(native: Int, of: Int): Boolean = of > 0 && native * 4 >= of * 3
}
