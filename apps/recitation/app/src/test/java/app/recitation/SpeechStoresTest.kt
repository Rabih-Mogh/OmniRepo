package app.recitation

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.recitation.speech.EngineStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowContentResolver
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Where the speech engine and the speech model come from: Accent Coach when it is on the
 * phone, a download when it isn't, and in either case only if the checksums match.
 * Small stand-in files take the place of the real 34 MB and 318 MB ones.
 */
@RunWith(AndroidJUnit4::class)
class SpeechStoresTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** A stand-in for the tajweed model, where the app would fetch it from, and the store that fetches it. */
    private fun tajweed(bytes: ByteArray, checksum: String = sha256(bytes)): app.recitation.speech.TajweedStore {
        val served = folder.newFile().apply { writeBytes(bytes) }
        return app.recitation.speech.TajweedStore(context, source = served.toURI().toString(), bytes = bytes.size.toLong(), checksum = checksum)
    }

    @Test
    fun `the tajweed model is fetched once and kept`() = runBlocking {
        val model = ByteArray(300_000) { (it * 31).toByte() }
        val store = tajweed(model)
        assertFalse(store.isReady)
        val told = ArrayList<Float>()
        store.obtain { told += it }
        assertTrue(store.isReady)
        assertArrayEquals(model, store.file.readBytes())
        assertEquals(1f, told.last(), 0.001f)
        // There already: nothing is fetched again.
        told.clear()
        store.obtain { told += it }
        assertTrue(told.isEmpty())
    }

    @Test
    fun `a phone with the model as it was published goes on using it until the newer file is fetched`() = runBlocking {
        val model = ByteArray(200_000) { (it * 7).toByte() }
        val store = tajweed(model)
        // The file fetched before: the published model, which says nothing of weight.
        val older = File(context.filesDir, "tajweed/${app.recitation.speech.TajweedStore.OLDER_NAME}")
        older.parentFile!!.mkdirs()
        java.io.RandomAccessFile(older, "rw").use { it.setLength(app.recitation.speech.TajweedStore.OLDER_BYTES) }
        // There is a model to listen with, though not the one fetched now: that one is still to be had.
        assertTrue(store.isReady)
        assertFalse(store.isCurrent)
        assertEquals(older, store.file)
        var fetched = false
        store.obtain { fetched = true }
        assertTrue(fetched && store.isCurrent && store.isReady)
        // Now the new one is the one opened, and the older file is gone.
        assertEquals(app.recitation.speech.TajweedStore.NAME, store.file.name)
        assertArrayEquals(model, store.file.readBytes())
        assertFalse(older.exists())
    }

    @Test
    fun `a tajweed model damaged on the way is not kept`() = runBlocking {
        val store = tajweed(ByteArray(50_000) { it.toByte() }, checksum = "0".repeat(64))
        try {
            store.obtain { }
            fail("a damaged model was accepted")
        } catch (e: IOException) {
            assertFalse(store.isReady)
            assertFalse(store.file.exists())
        }
    }

    @Test
    fun `what is left of a download cut short does not spoil the next one`() = runBlocking {
        val model = ByteArray(120_000) { (it % 251).toByte() }
        val store = tajweed(model)
        // Half of an earlier try, and wrong at that: a server that sends the whole file again must win over it.
        File(store.file.parentFile, store.file.name + ".part").apply { parentFile!!.mkdirs(); writeBytes(ByteArray(60_000) { 1 }) }
        store.obtain { }
        assertTrue(store.isReady)
        assertArrayEquals(model, store.file.readBytes())
    }

    private val first = ByteArray(70_000) { (it * 7).toByte() }
    private val second = ByteArray(9_000) { (it * 13).toByte() }
    private val parts get() = listOf(EngineStore.Part("libone.so", first.size.toLong(), sha256(first)), EngineStore.Part("libtwo.so", second.size.toLong(), sha256(second)))

    /** A folder standing in for the repo, holding each engine file gzipped. */
    private fun repo(one: ByteArray = first, two: ByteArray = second): String {
        val dir = folder.newFolder()
        for ((name, bytes) in listOf("libone.so" to one, "libtwo.so" to two)) {
            GZIPOutputStream(File(dir, "$name.gz").outputStream()).use { it.write(bytes) }
        }
        return dir.toURI().toURL().toString()
    }

    /** Installs a stand-in Accent Coach whose package holds the given native libraries. */
    private fun installAccentCoach(libraries: Map<String, ByteArray>) {
        val apk = folder.newFile()
        ZipOutputStream(apk.outputStream()).use { zip ->
            for ((name, bytes) in libraries) {
                zip.putNextEntry(ZipEntry("lib/arm64-v8a/$name"))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        val app = ApplicationInfo().apply {
            packageName = "app.accentcoach"
            sourceDir = apk.path
        }
        shadowOf(context.packageManager).installPackage(
            PackageInfo().apply {
                packageName = "app.accentcoach"
                applicationInfo = app
            },
        )
    }

    private fun engineFile(name: String) = File(context.filesDir, "engine/${EngineStore.VERSION}/$name")

    @Test
    fun theEngineIsDownloadedOnceWhenAccentCoachIsNotThere() = runBlocking {
        val store = EngineStore(context, parts, repo())
        assertFalse(store.isReady)
        var last = 0f
        store.obtain { last = it }
        assertTrue(store.isReady)
        assertEquals(1f, last, 0.001f)
        assertArrayEquals(first, engineFile("libone.so").readBytes())
        assertArrayEquals(second, engineFile("libtwo.so").readBytes())
        // It is there now: nothing is fetched again, even with nowhere to fetch from.
        EngineStore(context, parts, "file:///nowhere/").obtain { fail("nothing should be fetched") }
    }

    @Test
    fun theEngineIsCopiedOutOfAccentCoachWithoutADownload() = runBlocking {
        installAccentCoach(mapOf("libone.so" to first, "libtwo.so" to second))
        val store = EngineStore(context, parts, "file:///nowhere/")
        store.obtain { }
        assertTrue(store.isReady)
        assertArrayEquals(first, engineFile("libone.so").readBytes())
    }

    @Test
    fun anAccentCoachWithADifferentEngineIsNotUsed() = runBlocking {
        // Same size, other bytes: an Accent Coach built with another release of the engine.
        installAccentCoach(mapOf("libone.so" to ByteArray(first.size) { 1 }, "libtwo.so" to second))
        val store = EngineStore(context, parts, repo())
        store.obtain { }
        assertArrayEquals(first, engineFile("libone.so").readBytes())
    }

    @Test
    fun aDamagedDownloadIsNotKept() = runBlocking {
        val store = EngineStore(context, parts, repo(one = ByteArray(first.size) { 2 }))
        try {
            store.obtain { }
            fail("a damaged engine was accepted")
        } catch (e: IOException) {
            assertFalse(store.isReady)
            assertFalse(engineFile("libone.so").exists())
        }
    }

    @Test
    fun anEngineOfAnotherVersionIsClearedAway() = runBlocking {
        val old = File(context.filesDir, "engine/0.9.0/libone.so").apply { parentFile!!.mkdirs(); writeBytes(first) }
        EngineStore(context, parts, repo()).obtain { }
        assertFalse(old.exists())
    }

    // ---- what the model the app listened with before left behind

    @Test
    fun whatTheOldModelLeftOnThePhoneIsFreed() {
        val old = File(context.filesDir, "model/phonemes_int8.onnx").apply { parentFile!!.mkdirs(); writeBytes(ByteArray(1_000)) }
        val library = app.recitation.data.Library.get(context)
        // What the old model had heard of a recording it hadn't finished, and what the new one has.
        val heardBefore = File(library.heard("old-model").parentFile, "old-model.rows").apply { writeBytes(ByteArray(100)) }
        val heardNow = library.heard("old-model").apply { writeBytes(ByteArray(100)) }
        assertTrue(app.recitation.speech.TajweedStore.dropOld(context))
        library.dropOldHearing()
        assertFalse(old.exists())
        assertFalse(old.parentFile!!.exists())
        assertFalse(heardBefore.exists())
        assertTrue("what the model in use has heard stays", heardNow.exists())
        // Nothing left: nothing to do.
        assertFalse(app.recitation.speech.TajweedStore.dropOld(context))
        heardNow.delete()
    }
}
