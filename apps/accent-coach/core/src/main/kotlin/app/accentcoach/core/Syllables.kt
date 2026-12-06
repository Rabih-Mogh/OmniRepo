package app.accentcoach.core

/** Cuts a word's phonemes into syllables: one for each vowel, with the consonants shared out round them. */
object Syllables {

    /** A vowel, or a consonant standing in for one ("n̩" in button). */
    fun isNucleus(p: String): Boolean = Phonemes.isVowel(p) || p.endsWith('̩')

    fun count(phonemes: List<String>): Int = phonemes.count(::isNucleus)

    /**
     * Where each syllable of [phonemes] starts. Consonants between two vowels go to the
     * second one as far as they can start an English syllable ("a-bout", "un-dis-a-bled",
     * "ex-tra"); the rest end the first.
     */
    fun starts(phonemes: List<String>): List<Int> {
        val nuclei = phonemes.indices.filter { isNucleus(phonemes[it]) }
        if (nuclei.isEmpty()) return listOf(0)
        val starts = mutableListOf(0)
        for ((before, after) in nuclei.zipWithNext()) {
            val between = phonemes.subList(before + 1, after)
            val kept = between.indices.firstOrNull { between.drop(it) in ONSETS || (between.size - it == 1 && between[it] != "ŋ") } ?: between.size
            starts += before + 1 + kept
        }
        return starts
    }

    fun split(phonemes: List<String>): List<List<String>> {
        val starts = starts(phonemes)
        return starts.mapIndexed { i, from -> phonemes.subList(from, starts.getOrNull(i + 1) ?: phonemes.size) }
    }

    /** Which syllable the phoneme at [index] is in. */
    fun at(phonemes: List<String>, index: Int): Int = starts(phonemes).indexOfLast { it <= index }.coerceAtLeast(0)

    /** The runs of consonants an English syllable can start with. */
    private val ONSETS: Set<List<String>> = listOf(
        "p l", "b l", "k l", "ɡ l", "f l", "s l", "p ɹ", "b ɹ", "t ɹ", "d ɹ", "k ɹ", "ɡ ɹ", "f ɹ", "θ ɹ", "ʃ ɹ",
        "t w", "d w", "k w", "s w", "s p", "s t", "s k", "s m", "s n", "s f",
        "s p l", "s p ɹ", "s t ɹ", "s k ɹ", "s k w",
        "p j", "b j", "f j", "v j", "m j", "k j", "h j",
    ).map { it.split(' ') }.toSet()
}
