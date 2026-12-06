package app.accentcoach.data

import app.accentcoach.core.MyWord
import app.accentcoach.core.MyWords
import app.accentcoach.core.Word
import java.io.InputStream

/**
 * The native sounds of some 234,000 English words, bundled in assets/dictionary.txt: a
 * word, a tab and its phonemes on each line, the lines sorted. In a word of more than
 * one syllable the vowel of the stressed one starts with a stress mark (ˈ). It is read
 * through each time rather than kept in memory, as it is only wanted when a word is added.
 */
class Dictionary(private val open: () -> InputStream) {

    /** Those of [words] (in small letters) that the dictionary has, with their phonemes and stress. */
    fun lookup(words: Set<String>): Map<String, Word> {
        val found = HashMap<String, Word>()
        val last = words.maxOrNull() ?: return found
        open().bufferedReader().useLines { lines ->
            for (line in lines) {
                val tab = line.indexOf('\t')
                if (tab < 0) continue
                val word = line.substring(0, tab)
                if (word in words) {
                    val phonemes = line.substring(tab + 1).split(' ')
                    val stress = phonemes.indexOfFirst { it.startsWith(STRESS) }.takeIf { it >= 0 }
                    found[word] = Word(word, phonemes.map { it.removePrefix(STRESS) }, stress)
                }
                // Sorted, so nothing past the last word wanted can be one of them.
                if (found.size == words.size || word > last) break
            }
        }
        return found
    }

    private companion object {
        const val STRESS = "ˈ"
    }
}

/**
 * Works out the native sounds of what the learner typed. A word the [dictionary] has
 * gets them from there. Any other is said by the phone's voice and written down by the
 * recogniser ([hear]); the result is marked as heard, since it is only as good as that
 * hearing.
 */
class References(private val dictionary: Dictionary, private val hear: suspend (String) -> List<String>) {

    /** [text] is as [MyWords.clean] left it. Throws what [hear] throws for a word that can't be worked out. */
    suspend fun of(text: String): MyWord {
        val parts = text.split(' ')
        val known = dictionary.lookup(parts.map(MyWords::key).toSet())
        var heard = false
        val words = parts.map { part ->
            known[MyWords.key(part)]?.copy(text = part) ?: Word(part, hear(part)).also { heard = true }
        }
        return MyWord(text, words, heard)
    }
}
