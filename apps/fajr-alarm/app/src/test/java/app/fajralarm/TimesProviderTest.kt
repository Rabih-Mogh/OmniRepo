package app.fajralarm

import android.app.Application
import android.content.ContentValues
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.net.Uri
import android.os.Process
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.fajralarm.core.AlarmSettings
import app.fajralarm.core.IshaEnd
import app.fajralarm.core.PrayerClock
import app.fajralarm.core.PrayerTime
import app.fajralarm.core.PrayerTimeCalculator
import app.fajralarm.data.SettingsStore
import app.fajralarm.data.TimesProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowBinder
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** What another app is told when it asks whose prayer time a moment is in. */
@RunWith(AndroidJUnit4::class)
class TimesProviderTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val beirut = AlarmSettings(latitude = 33.8938, longitude = 35.5018)
    private val zone: ZoneId = ZoneId.systemDefault()
    private val day = PrayerTimeCalculator.compute(LocalDate.of(2026, 11, 25), zone, beirut.calcParams()!!)

    @After
    fun callAsThisApp() = ShadowBinder.reset()

    /** The rows given for an address, each as its columns by name. */
    private fun ask(uri: Uri, projection: Array<String>? = null): List<Map<String, Any?>> =
        app.contentResolver.query(uri, projection, null, null, null)!!.use { rows ->
            generateSequence { if (rows.moveToNext()) rows else null }.map { row ->
                row.columnNames.associateWith { name ->
                    val i = row.getColumnIndexOrThrow(name)
                    if (name == TimesProvider.COL_PRAYER) row.getString(i) else row.getLong(i)
                }
            }.toList()
        }

    private fun ask(moment: ZonedDateTime) = ask(TimesProvider.uriAt(moment.toInstant().toEpochMilli()))

    private fun ZonedDateTime.millis() = toInstant().toEpochMilli()

    @Test
    fun `a moment is answered with the prayer whose time it is in`() {
        SettingsStore(app).save(beirut)
        assertEquals(
            listOf(mapOf("prayer" to "DHUHR", "start" to day.dhuhr!!.millis(), "end" to day.asr!!.millis())),
            ask(day.dhuhr!!.plusMinutes(30)),
        )
        // The names are the ones the app knows its times by, and what is given is what the app itself works out.
        for (moment in listOf(day.fajr!!, day.duha!!, day.asr!!, day.maghrib!!, day.isha!!.plusHours(1), day.lastThird!!.plusMinutes(5))) {
            val window = PrayerClock.windowAt(moment, beirut.calcParams()!!, zone)!!
            assertEquals(
                listOf(mapOf("prayer" to window.prayer.name, "start" to window.start.millis(), "end" to window.end.millis())),
                ask(moment),
            )
            assertNotNull(PrayerTime.valueOf(ask(moment).single()["prayer"] as String))
        }
        // In the last third of the night it is Isha, which runs to Fajr, and not the night prayer.
        assertEquals("ISHA", ask(day.lastThird!!.plusMinutes(5)).single()["prayer"])
        // A day months back is answered as well as today.
        val then = PrayerTimeCalculator.compute(LocalDate.of(2026, 9, 1), zone, beirut.calcParams()!!)
        assertEquals("ASR", ask(then.asr!!.plusMinutes(10)).single()["prayer"])

        // It goes by the settings as they are when it is asked.
        SettingsStore(app).save(beirut.copy(ishaEnd = IshaEnd.MIDNIGHT_END))
        assertEquals("LAST_THIRD", ask(day.lastThird!!.plusMinutes(5)).single()["prayer"])
        assertEquals(emptyList<Any>(), ask(day.midnight!!.plusMinutes(5)))
    }

    @Test
    fun `no row where no prayer's time is in, with no place set, or for another address`() {
        // No place yet.
        assertEquals(emptyList<Any>(), ask(day.dhuhr!!.plusMinutes(30)))
        SettingsStore(app).save(beirut)
        assertEquals(1, ask(day.dhuhr!!.plusMinutes(30)).size)
        // Between sunrise and Duha, and in the minutes kept clear before Dhuhr.
        assertEquals(emptyList<Any>(), ask(day.sunrise!!.plusMinutes(1)))
        assertEquals(emptyList<Any>(), ask(day.dhuhr!!.minusMinutes(5)))
        // An address that isn't /at/<epoch millis> gets nothing, and nothing is thrown for it.
        for (address in listOf("", "/", "/at", "/at/", "/at/now", "/at/12.5", "/at/-1", "/at/99999999999999999999", "/at/1/2", "/on/1")) {
            val uri = Uri.parse("content://${TimesProvider.AUTHORITY}$address")
            assertEquals(address, emptyList<Any>(), ask(uri))
            assertNull(address, app.contentResolver.getType(uri))
        }
        assertEquals(emptyList<Any>(), ask(TimesProvider.uriAt(Long.MAX_VALUE)))
        assertEquals("vnd.android.cursor.item/vnd.app.fajralarm.times.window", app.contentResolver.getType(TimesProvider.uriAt(0)))
    }

    @Test
    fun `only the columns asked for are given, and nothing can be written`() {
        SettingsStore(app).save(beirut)
        val uri = TimesProvider.uriAt(day.asr!!.plusMinutes(10).millis())
        assertEquals(listOf(mapOf("end" to day.maghrib!!.millis(), "prayer" to "ASR")), ask(uri, arrayOf("end", "prayer")))
        assertEquals(listOf("end", "prayer"), ask(uri, arrayOf("end", "prayer", "latitude")).single().keys.toList())

        assertNull(app.contentResolver.insert(uri, ContentValues().apply { put("prayer", "FAJR") }))
        assertEquals(0, app.contentResolver.update(uri, ContentValues().apply { put("prayer", "FAJR") }, null, null))
        assertEquals(0, app.contentResolver.delete(uri, null, null))
        assertEquals("ASR", ask(uri).single()["prayer"])
    }

    @Test
    fun `an app signed with another certificate is told nothing`() {
        SettingsStore(app).save(beirut)
        val moment = day.dhuhr!!.plusMinutes(30)
        val packages = shadowOf(app.packageManager)

        fun install(name: String, uid: Int, certificate: String) {
            packages.installPackage(
                PackageInfo().apply {
                    packageName = name
                    signatures = arrayOf(Signature(certificate))
                    applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = name; this.uid = uid }
                },
            )
            packages.setPackagesForUid(uid, name)
        }
        // This app's own certificate.
        val own = "0a0b"
        packages.getInternalMutablePackageInfo(app.packageName).signatures = arrayOf(Signature(own))
        packages.setPackagesForUid(Process.myUid(), app.packageName)
        install("app.rakaat", 10_071, own)
        install("com.example.other", 10_072, "0c0d0e")

        assertTrue(TimesProvider.sameSigner(app, Process.myUid()))
        assertTrue("the maker's other app", TimesProvider.sameSigner(app, 10_071))
        assertFalse("anyone else's", TimesProvider.sameSigner(app, 10_072))
        assertFalse("an app the phone doesn't know", TimesProvider.sameSigner(app, 10_099))

        ShadowBinder.setCallingUid(10_071)
        assertEquals("DHUHR", ask(moment).single()["prayer"])
        ShadowBinder.setCallingUid(10_072)
        assertEquals(emptyList<Any>(), ask(moment))
        ShadowBinder.setCallingUid(10_099)
        assertEquals(emptyList<Any>(), ask(moment))
    }
}
