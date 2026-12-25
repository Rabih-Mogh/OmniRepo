package app.accentcoach.core

/** What a conversation is about: where it is set, for the partner, and the partner's first line. */
data class Scene(val id: String, val name: String, val setting: String, val opener: String)

/**
 * One turn of a conversation: what the learner [said], as the partner heard it, and
 * the partner's [reply]. From the partner too: each of the [fillers] used, a [better]
 * way of putting it where there was one, and the words it found [unclear]. From the
 * phone's own hearing of the same recording: how it flowed, and the words whose sounds
 * weren't all there ([slurred]).
 */
data class TalkTurn(
    val said: String,
    val reply: String,
    val fillers: List<String> = emptyList(),
    val better: String = "",
    val unclear: List<String> = emptyList(),
    val flow: Flow? = null,
    val slurred: List<String> = emptyList(),
    /** False for a turn in which nothing was heard. */
    val spoke: Boolean = true,
)

/** What a conversation showed, taken over all its turns. */
data class Debrief(
    val turns: Int,
    val speakingMs: Int,
    val syllables: Int,
    val pauses: Int,
    /** Each filler used, with how many times, the commonest first. */
    val fillers: List<Pair<String, Int>>,
    /** The words that were hardest to make out, the ones that came up most first. */
    val unclear: List<String>,
    val better: List<String>,
    val focus: String,
) {
    val minutes: Float get() = speakingMs / 60_000f
    val fillerCount: Int get() = fillers.sumOf { it.second }
    val rate: Float get() = if (speakingMs <= 0) 0f else syllables * 1000f / speakingMs
    val fillersAMinute: Float get() = if (speakingMs <= 0) 0f else fillerCount / minutes
    val pausesAMinute: Float get() = if (speakingMs <= 0) 0f else pauses / minutes
}

/** The settings a conversation can have, what the partner is told, and what a finished one showed. */
object Talks {

    val SCENES = listOf(
        Scene("anything", "Anything", "An easy chat between two people with time to talk, about whatever comes up.", "What's been on your mind today?"),
        Scene("day", "Your day", "A friend asking about the other's day.", "How has your day been so far?"),
        Scene("work", "Explaining your work", "Two people who have just met; one asks the other what they do, and is curious about the details.", "So, what do you do?"),
        Scene("interview", "A job interview", "A job interview. You are the interviewer: polite, attentive, asking one thing at a time.", "Thanks for coming in. Tell me a little about yourself."),
        Scene("meeting", "Speaking up in a meeting", "A work meeting. You are a colleague who wants the other's opinion and asks them to explain it.", "Before we move on, what's your view on how the last project went?"),
        Scene("story", "Telling a story", "A friend who likes a good story and asks what happened next.", "Tell me about something that happened to you recently."),
    )

    /** A finished conversation with this many turns spoken counts as the day's talk. */
    const val ENOUGH = 2

    /** What is asked next when there is no partner to follow what was said: questions that fit after anything. */
    val FOLLOW_UPS = listOf(
        "Why is that?",
        "Can you give me an example?",
        "What happened after that?",
        "How did you feel about it?",
        "What would you do differently?",
        "And what do other people think about it?",
    )

    /** What the partner is told: who it is, and exactly what to send back after each recording. */
    fun system(scene: Scene): String = """
        You are a friendly, patient conversation partner for an adult practising spoken English. Setting: ${scene.setting}
        Each turn you are given a recording of what they just said. Answer with JSON only, with these keys:
        "heard": exactly what they said, word for word, keeping every filler (um, uh, like, you know) and every repeated or restarted word, in normal spelling.
        "reply": what you say next: one or two short sentences of plain spoken English that respond to what they said and end with a question that keeps them talking. No corrections, and no remarks about their English.
        "fillers": a list with one entry for each time a filler word or phrase was used.
        "better": if something they said was wrong or unnatural, the same thing as a fluent speaker would say it; otherwise an empty string.
        "unclear": a list of the words you could not make out or had to guess.
        If the recording has no speech in it, make "heard" an empty string and ask them in "reply" to say it again.
    """.trimIndent()

    /** The words of what was said, in small letters, without its punctuation. */
    fun words(said: String): List<String> =
        said.lowercase().split(Regex("[^a-z'’]+")).map { it.trim('\'', '’') }.filter { it.isNotEmpty() }

    fun debrief(turns: List<TalkTurn>): Debrief {
        val spoken = turns.filter { it.spoke }
        val speakingMs = spoken.sumOf { it.flow?.speakingMs ?: 0 }
        val fillers = spoken.flatMap { it.fillers }.map { it.lowercase().trim() }.filter { it.isNotEmpty() }
            .groupingBy { it }.eachCount().toList().sortedByDescending { it.second }
        val unclear = spoken.flatMap { (it.slurred + it.unclear).map { w -> w.lowercase() }.distinct() }
            .groupingBy { it }.eachCount().toList().sortedByDescending { it.second }.map { it.first }.take(UNCLEAR)
        val debrief = Debrief(
            turns = spoken.size,
            speakingMs = speakingMs,
            syllables = spoken.sumOf { it.flow?.syllables ?: 0 },
            pauses = spoken.sumOf { it.flow?.pauses?.size ?: 0 },
            fillers = fillers,
            unclear = unclear,
            better = spoken.map { it.better.trim() }.filter { it.isNotEmpty() }.take(BETTER),
            focus = "",
        )
        return debrief.copy(focus = focus(debrief))
    }

    /** The one thing to work on next time: the first of these that the conversation showed. */
    private fun focus(d: Debrief): String = when {
        d.turns == 0 -> "Nothing was heard. Next time, speak a little closer to the phone."
        d.fillersAMinute >= MANY_FILLERS ->
            "Fillers: ${d.fillerCount} of them, mostly \"${d.fillers.first().first}\". When you need a moment, stop silently instead. A short pause sounds surer than a filler."
        d.unclear.size >= UNCLEAR ->
            "Clear words. These were hard to make out: ${d.unclear.joinToString(", ")}. Add them to My words and build them up."
        d.speakingMs > 0 && d.rate < Fluency.SLOW ->
            "Pace. You spoke at ${"%.1f".format(d.rate)} syllables a second, where four to five is usual. Run the words of a phrase together."
        d.pausesAMinute >= MANY_PAUSES ->
            "Longer runs. You stopped ${d.pauses} times in mid-phrase. Finish the phrase you are on before you stop to think."
        else -> "Nothing stood out. Next time pick a harder setting, or say more each turn."
    }

    private const val UNCLEAR = 3
    private const val BETTER = 2
    private const val MANY_FILLERS = 5f
    private const val MANY_PAUSES = 8f
}

/**
 * Works out the sounds of a word the dictionary hasn't got from one it has: a plural,
 * a past tense or an -ing form from its plain form, which is all an old word list holds.
 */
object Inflect {

    /** The plain forms [word] may be made from, each with the ending that was added to it. */
    fun stems(word: String): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        fun cut(ending: String, add: String) {
            if (!word.endsWith(ending) || word.length - ending.length < 2) return
            val stem = word.dropLast(ending.length)
            out += stem to add
            out += stem + "e" to add
            // "running", "stopped": the last letter was doubled.
            if (stem.length > 2 && stem[stem.length - 1] == stem[stem.length - 2]) out += stem.dropLast(1) to add
            // "tries", "tried": a y turned into an i.
            if (stem.endsWith("i")) out += stem.dropLast(1) + "y" to add
        }
        cut("'s", "s")
        cut("es", "s")
        cut("s", "s")
        cut("ed", "ed")
        cut("d", "ed")
        cut("ing", "ing")
        return out.distinct()
    }

    /** The sounds of a plain form with an [ending] ("s", "ed" or "ing") said after it, as English says it after that last sound. */
    fun add(stem: List<String>, ending: String): List<String> {
        val last = stem.lastOrNull() ?: return stem
        return stem + when (ending) {
            "s" -> if (last in HISSING) listOf("ɪ", "z") else if (last in VOICELESS) listOf("s") else listOf("z")
            "ed" -> if (last == "t" || last == "d") listOf("ɪ", "d") else if (last in VOICELESS || last in HISSING_VOICELESS) listOf("t") else listOf("d")
            else -> listOf("ɪ", "ŋ")
        }
    }

    private val HISSING = setOf("s", "z", "ʃ", "ʒ", "tʃ", "dʒ")
    private val HISSING_VOICELESS = setOf("s", "ʃ", "tʃ")
    private val VOICELESS = setOf("p", "t", "k", "f", "θ")
}
