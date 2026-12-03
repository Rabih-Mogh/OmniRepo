package app.recitation.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Which reading a recording is in, as its title says. */
class RiwayaTest {
    @Test
    fun `a title that names a reading is read for it, in Arabic or Latin letters`() {
        assertEquals(Riwaya.WARSH, Riwaya.named("سورة يوسف برواية ورش عن نافع - ياسين الجزائري"))
        assertEquals(Riwaya.WARSH, Riwaya.named("Surah Maryam | Warsh 'an Nafi' | Abdul Basit"))
        assertEquals(Riwaya.QALUN, Riwaya.named("المصحف المرتل برواية قالون عن نافع"))
        assertEquals(Riwaya.QALUN, Riwaya.named("Quran - Riwayat Qaloon"))
        assertEquals(Riwaya.SHUBAH, Riwaya.named("سورة الكهف برواية شُعْبَة عن عاصم"))
        assertEquals(Riwaya.SHUBAH, Riwaya.named("Al-Kahf (Shu'bah)"))
        assertEquals(Riwaya.SUSI, Riwaya.named("رواية السوسي عن أبي عمرو"))
        assertEquals(Riwaya.BAZZI, Riwaya.named("رواية البزي عن ابن كثير"))
        assertEquals(Riwaya.QUNBUL, Riwaya.named("رواية قنبل عن ابن كثير"))
        assertEquals(Riwaya.IBN_DHAKWAN, Riwaya.named("رواية ابن ذكوان عن ابن عامر"))
        assertEquals(Riwaya.KHALLAD, Riwaya.named("رواية خلاد عن حمزة"))
        assertEquals(Riwaya.ABU_AL_HARITH, Riwaya.named("رواية أبي الحارث عن الكسائي"))
        assertEquals(Riwaya.IBN_WARDAN, Riwaya.named("رواية ابن وردان عن أبي جعفر"))
        assertEquals(Riwaya.RUWAYS, Riwaya.named("رواية رويس عن يعقوب"))
        assertEquals(Riwaya.HAFS, Riwaya.named("سورة البقرة برواية حفص عن عاصم"))
        assertEquals(Riwaya.HAFS, Riwaya.named("Al-Baqarah (Hafs)"))
    }

    @Test
    fun `the two called al-Duri are told apart by their reader`() {
        assertEquals(Riwaya.DURI, Riwaya.named("رواية الدوري عن أبي عمرو"))
        assertEquals(Riwaya.DURI_KISAI, Riwaya.named("رواية الدوري عن الكسائي"))
        assertEquals(Riwaya.DURI, Riwaya.named("Surah Yusuf - Al-Duri"))
        assertEquals(Riwaya.DURI_KISAI, Riwaya.named("Al-Duri 'an al-Kisa'i"))
    }

    @Test
    fun `a transmitter whose name is an everyday name counts only where the title says it is a reading`() {
        // A reciter called Hisham, a surah's name that is a word (ar-Ruh), a man called Idris: no reading is named.
        assertNull(Riwaya.named("سورة الملك - القارئ هشام الهراز"))
        assertNull(Riwaya.named("تلاوة خاشعة تريح الروح - سورة مريم"))
        assertNull(Riwaya.named("سورة يس - إدريس أبكر"))
        assertNull(Riwaya.named("Surah Ya-Sin - Idris Abkar"))
        assertNull(Riwaya.named("Surah Al-Mulk - Hisham"))
        // Said to be one, they are.
        assertEquals(Riwaya.HISHAM, Riwaya.named("سورة الملك برواية هشام عن ابن عامر"))
        assertEquals(Riwaya.HISHAM, Riwaya.named("هشام عن ابن عامر - سورة الملك"))
        assertEquals(Riwaya.KHALAF, Riwaya.named("رواية خلف عن حمزة"))
        assertEquals(Riwaya.RAWH, Riwaya.named("برواية روح عن يعقوب"))
        assertEquals(Riwaya.IDRIS, Riwaya.named("رواية إدريس عن خلف العاشر"))
        assertEquals(Riwaya.KHALAF, Riwaya.named("Riwayat Khalaf 'an Hamzah"))
        assertEquals(Riwaya.RAWH, Riwaya.named("Rawh 'an Ya'qub"))
    }

    @Test
    fun `a title that names none says nothing, and a reading is kept and found by its key`() {
        assertNull(Riwaya.named("002 | سورة البقرة | مشاري العفاسي"))
        assertNull(Riwaya.named("Surah Ya-Sin (Yaseen) - Full"))
        assertNull(Riwaya.named(""))
        for (r in Riwaya.entries) assertEquals(r, Riwaya.of(r.key))
        assertNull(Riwaya.of(null))
        assertNull(Riwaya.of("something else"))
        // Twenty: two from each of the ten.
        assertEquals(20, Riwaya.entries.size)
        assertTrue(Riwaya.entries.groupBy { it.imam }.all { it.value.size == 2 })
    }
}
