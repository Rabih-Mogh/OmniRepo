package app.accentcoach.core

/**
 * A result written out in full as text, to be sent to whoever is tuning the app: what
 * was to be said, every sound the recogniser wrote down with its time and how sure it
 * was, how each was graded, and the stress and pace measured. It holds no sound.
 */
object Report {

    fun text(version: String, kind: String, assessment: Assessment, raw: List<HeardPhoneme>, stress: List<StressNote>, flow: Flow?): String = buildString {
        appendLine("Accent Coach $version result ($kind)")
        appendLine("Said: " + assessment.words.joinToString(" ") { it.word.text })
        appendLine("Native: " + assessment.words.joinToString(" ") { "/" + Stress.marked(it.word) + "/" })
        appendLine("Clarity: ${assessment.clarity}, native: ${assessment.score}")
        appendLine("Heard: " + raw.joinToString(" ") { h ->
            "${h.symbol}@${h.timeMs}(${pct(h.sure)}" + (h.other?.let { "|$it ${pct(h.otherSure)}" } ?: "") + ")"
        })
        for (w in assessment.words) {
            appendLine("${w.word.text}: " + w.phonemes.joinToString(" ") { p ->
                "${p.expected ?: "-"}>${p.heard ?: "-"}:${p.verdict.name.lowercase()}" + (if (p.unsure) "?" else "")
            })
        }
        for (n in stress) {
            appendLine("Stress ${n.word}: ${n.syllables.joinToString("·")} native ${n.expected + 1}, heard ${n.heard?.plus(1) ?: "unclear"}; " +
                n.beats.joinToString(" ") { "${it.syllable + 1}:${"%.1f".format(it.peakDb)}dB/${it.lengthMs}ms" })
        }
        flow?.let { f ->
            appendLine("Flow: ${f.syllables} syllables in ${f.speakingMs}ms = ${"%.1f".format(f.rate)}/s; pauses " +
                (f.pauses.joinToString(" ") { "${it.lengthMs}ms@${it.atMs}(after ${it.after ?: "?"})" }.ifEmpty { "none" }))
        }
    }.trimEnd()

    private fun pct(share: Float) = "%.2f".format(share)
}
