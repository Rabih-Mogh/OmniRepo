package app.recitation.core

/**
 * The readings the Quran is recited in: the two transmissions (riwayah) of each of the ten
 * readers. Everything in the app that goes by the text (its words, the rules of tajweed,
 * the corrections) is for [HAFS]; a recording in another is still listened to and lined
 * up with Hafs's words, most of which it shares, but it is no pattern for a learner of
 * Hafs. [arabic] and [latin] name the transmitter, [imam] and [imamLatin] the reader he
 * transmits from.
 */
enum class Riwaya(val key: String, val arabic: String, val latin: String, val imam: String, val imamLatin: String) {
    HAFS("hafs", "حفص", "Hafs", "عاصم", "ʿAsim"),
    SHUBAH("shubah", "شعبة", "Shuʿbah", "عاصم", "ʿAsim"),
    WARSH("warsh", "ورش", "Warsh", "نافع", "Nafiʿ"),
    QALUN("qalun", "قالون", "Qalun", "نافع", "Nafiʿ"),
    BAZZI("bazzi", "البزي", "al-Bazzi", "ابن كثير", "Ibn Kathir"),
    QUNBUL("qunbul", "قنبل", "Qunbul", "ابن كثير", "Ibn Kathir"),
    DURI("duri", "الدوري", "al-Duri", "أبي عمرو", "Abu ʿAmr"),
    SUSI("susi", "السوسي", "al-Susi", "أبي عمرو", "Abu ʿAmr"),
    HISHAM("hisham", "هشام", "Hisham", "ابن عامر", "Ibn ʿAmir"),
    IBN_DHAKWAN("ibn-dhakwan", "ابن ذكوان", "Ibn Dhakwan", "ابن عامر", "Ibn ʿAmir"),
    KHALAF("khalaf", "خلف", "Khalaf", "حمزة", "Hamzah"),
    KHALLAD("khallad", "خلاد", "Khallad", "حمزة", "Hamzah"),
    ABU_AL_HARITH("abu-al-harith", "أبو الحارث", "Abu al-Harith", "الكسائي", "al-Kisaʾi"),
    DURI_KISAI("duri-kisai", "الدوري", "al-Duri", "الكسائي", "al-Kisaʾi"),
    IBN_WARDAN("ibn-wardan", "ابن وردان", "Ibn Wardan", "أبي جعفر", "Abu Jaʿfar"),
    IBN_JAMMAZ("ibn-jammaz", "ابن جماز", "Ibn Jammaz", "أبي جعفر", "Abu Jaʿfar"),
    RUWAYS("ruways", "رويس", "Ruways", "يعقوب", "Yaʿqub"),
    RAWH("rawh", "روح", "Rawh", "يعقوب", "Yaʿqub"),
    ISHAQ("ishaq", "إسحاق", "Ishaq", "خلف العاشر", "Khalaf al-ʿAshir"),
    IDRIS("idris", "إدريس", "Idris", "خلف العاشر", "Khalaf al-ʿAshir");

    companion object {
        /** The reading kept under [key]; null if there is none, or none is kept. */
        fun of(key: String?): Riwaya? = entries.firstOrNull { it.key == key }

        /**
         * The reading a video's or a playlist's [title] names, e.g. "سورة يوسف برواية ورش عن
         * نافع" or "Surah Maryam - Warsh"; null if it names none. A best guess from untidy
         * titles: the app shows it and lets it be put right.
         *
         * A transmitter whose name is also an everyday name (هشام، خلف، روح، إسحاق، إدريس:
         * a reciter may be called so) counts only where the title says it is a reading: after
         * the word for one ("برواية هشام"), or before "from" and his reader ("خلف عن حمزة").
         */
        fun named(title: String): Riwaya? {
            val words = arabic(title)
            fun has(vararg w: String) = w.any { it in words }
            fun pair(a: String, b: String) = words.indices.any { words[it] == a && words.getOrNull(it + 1) == b }
            // Said to be a reading: the word for one right before, or "عن" and the reader right after.
            fun stated(name: String, vararg readers: String) = words.indices.any { i ->
                words[i] == name && (words.getOrNull(i - 1) in RIWAYAH_WORDS || (words.getOrNull(i + 1) == "عن" && readers.any { r -> words.drop(i + 2).take(2).any { it == r } }))
            }
            when {
                has("ورش") -> return WARSH
                has("قالون") -> return QALUN
                has("شعبه") -> return SHUBAH
                has("السوسي", "سوسي") -> return SUSI
                has("البزي") -> return BAZZI
                has("قنبل") -> return QUNBUL
                has("الدوري", "دوري") -> return if (has("الكسائي", "كسائي")) DURI_KISAI else DURI
                pair("ابن", "ذكوان") -> return IBN_DHAKWAN
                has("خلاد") -> return KHALLAD
                pair("ابو", "الحارث") || pair("ابي", "الحارث") -> return ABU_AL_HARITH
                pair("ابن", "وردان") -> return IBN_WARDAN
                pair("ابن", "جماز") -> return IBN_JAMMAZ
                has("رويس") -> return RUWAYS
                stated("هشام", "ابن", "عامر") -> return HISHAM
                stated("خلف", "حمزه") -> return KHALAF
                stated("روح", "يعقوب") -> return RAWH
                stated("اسحاق", "خلف") -> return ISHAQ
                stated("ادريس", "خلف") -> return IDRIS
                has("حفص") -> return HAFS
            }
            val latin = latin(title)
            fun any(vararg w: String) = w.any { it in latin }
            fun saidSo(vararg names: String) = latin.indices.any { i ->
                latin[i] in names && (latin.getOrNull(i - 1) in LATIN_RIWAYAH_WORDS || latin.getOrNull(i + 1) in setOf("an", "from"))
            }
            return when {
                any("warsh", "warch", "wersh", "warsch") -> WARSH
                any("qalun", "qaloon", "qalon", "qaloun", "kaloun", "kalon", "qalune") -> QALUN
                any("shubah", "shuba", "shoba", "shobah", "chouba", "shouba") -> SHUBAH
                any("susi", "soosi", "sousi", "soussi") -> SUSI
                any("bazzi", "bazi", "bezzi") -> BAZZI
                any("qunbul", "qonbol", "qumbul", "qunbol", "konbol") -> QUNBUL
                any("duri", "doori", "douri", "douri") -> if (any("kisai", "kisaai", "kisaei", "kisae")) DURI_KISAI else DURI
                any("dhakwan", "zakwan", "thakwan") -> IBN_DHAKWAN
                any("khallad", "khalad") -> KHALLAD
                any("wardan") -> IBN_WARDAN
                any("jammaz", "jamaz") -> IBN_JAMMAZ
                any("ruways", "ruwais", "rowis", "rouways", "ruwys") -> RUWAYS
                saidSo("hisham", "hicham") -> HISHAM
                saidSo("khalaf") -> KHALAF
                saidSo("rawh", "rauh", "rooh") -> RAWH
                saidSo("ishaq", "ishak") -> ISHAQ
                saidSo("idris", "idrees") -> IDRIS
                any("hafs", "hafss", "hafes") -> HAFS
                else -> null
            }
        }

        private val RIWAYAH_WORDS = setOf("روايه", "بروايه", "لروايه", "وروايه", "راويه", "الراوي")
        private val LATIN_RIWAYAH_WORDS = setOf("riwayah", "riwaya", "riwayat", "rewayat", "rewaya", "riwayet", "riwayate")

        /** The words of [title] in Arabic letters, their marks off and their spellings evened out: أإآ as ا, ة as ه, ى as ي. */
        private fun arabic(title: String): List<String> {
            val out = StringBuilder()
            for (c in title) {
                when {
                    c in 'ً'..'ٟ' || c == 'ٰ' || c == 'ـ' -> {}
                    c == 'أ' || c == 'إ' || c == 'آ' || c == 'ٱ' -> out.append('ا')
                    c == 'ة' -> out.append('ه')
                    c == 'ى' -> out.append('ي')
                    c in 'ء'..'ي' -> out.append(c)
                    else -> out.append(' ')
                }
            }
            return out.split(' ').filter { it.isNotEmpty() }
        }

        /** The words of [title] in Latin letters, small, with what marks an ʿayn or a hamza taken out of them. */
        private fun latin(title: String): List<String> {
            val out = StringBuilder()
            for (c in title.lowercase()) {
                when {
                    c in 'a'..'z' -> out.append(c)
                    c == '\'' || c == '’' || c == '‘' || c == 'ʿ' || c == 'ʾ' || c == '`' -> {}
                    else -> out.append(' ')
                }
            }
            return out.split(' ').filter { it.isNotEmpty() }
        }
    }
}
