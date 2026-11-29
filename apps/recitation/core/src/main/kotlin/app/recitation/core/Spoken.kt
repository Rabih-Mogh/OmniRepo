package app.recitation.core

/**
 * Which letter of a word is being said, going by how far through the word's sounds a
 * reciter is. A word's sounds are known from its spelling (see [Phonemizer]), each with
 * the letter or sign that writes it; a long vowel takes twice the time of the rest.
 * It is an estimate: how long each sound is held differs from one reciter to the next.
 */
object Spoken {
    /**
     * The stretch of [word], as the mushaf writes it, that holds the letter being said when
     * [part] (0..1) of the word's sounds have been said: the letter with the signs on it.
     * Null for a word with no sounds.
     */
    fun letter(word: String, part: Float): IntRange? {
        val phones = Phonemizer.word(word)
        if (phones.isEmpty()) return null
        fun weight(phone: Phone) = if (phone.sound == Sound.AA || phone.sound == Sound.II || phone.sound == Sound.UU) 2f else 1f
        val whole = phones.sumOf { weight(it).toDouble() }.toFloat()
        var passed = 0f
        var said = phones.last()
        for (phone in phones) {
            passed += weight(phone)
            if (part * whole < passed) {
                said = phone
                break
            }
        }
        // The sound is written by the characters up to its mark; the letter is those with every sign that sits on it.
        var at = (said.upTo - 1).coerceIn(0, word.length - 1)
        while (at > 0 && isSign(word[at])) at--
        var end = at + 1
        while (end < word.length && isSign(word[end])) end++
        return at until end
    }

    private fun isSign(c: Char) = Character.getType(c).let { it == Character.NON_SPACING_MARK.toInt() || it == Character.ENCLOSING_MARK.toInt() || it == Character.COMBINING_SPACING_MARK.toInt() }
}
