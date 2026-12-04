package app.recitation

import app.recitation.speech.decoderOrder
import app.recitation.speech.isPlatformDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which of a phone's sound decoders a recording is opened with once one of them has broken off in the middle of a recording. */
class DecoderOrderTest {
    private val phone = listOf("c2.qti.aac.hw.decoder", "OMX.qcom.audio.decoder.aac", "c2.android.aac.decoder", "OMX.google.aac.decoder")

    @Test
    fun androidsOwnDecodersAreToldFromThePhoneMakers() {
        assertTrue(isPlatformDecoder("c2.android.aac.decoder"))
        assertTrue(isPlatformDecoder("OMX.google.aac.decoder"))
        assertFalse(isPlatformDecoder("c2.qti.aac.hw.decoder"))
        assertFalse(isPlatformDecoder("OMX.SEC.aac.dec"))
    }

    @Test
    fun theDecoderThatBrokeOffIsNotGoneBackToWhileThereIsAnother() {
        // The phone maker's decoder broke off: Android's own are tried first, then the maker's other one, the broken one last.
        assertEquals(
            listOf("c2.android.aac.decoder", "OMX.google.aac.decoder", "OMX.qcom.audio.decoder.aac", "c2.qti.aac.hw.decoder"),
            decoderOrder(phone, setOf("c2.qti.aac.hw.decoder")),
        )
        // Android's own broke off too: the one left that hasn't comes first.
        assertEquals("OMX.google.aac.decoder", decoderOrder(phone, setOf("c2.qti.aac.hw.decoder", "c2.android.aac.decoder", "OMX.qcom.audio.decoder.aac")).first())
    }

    @Test
    fun whenEveryDecoderHasBrokenOffTheyAreStillTriedAndroidsOwnFirst() {
        assertEquals(
            listOf("c2.android.aac.decoder", "OMX.google.aac.decoder", "c2.qti.aac.hw.decoder", "OMX.qcom.audio.decoder.aac"),
            decoderOrder(phone, phone.toSet()),
        )
        // A phone that lists a decoder twice is asked for it once.
        assertEquals(listOf("c2.android.aac.decoder"), decoderOrder(listOf("c2.android.aac.decoder", "c2.android.aac.decoder"), emptySet()))
    }
}
