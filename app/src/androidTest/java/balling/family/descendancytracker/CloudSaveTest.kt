package balling.family.descendancytracker

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.di.AppEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Once a file is chosen, it is written at once and replaced after each change. */
@RunWith(AndroidJUnit4::class)
class CloudSaveTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val entry = EntryPointAccessors.fromApplication(context, AppEntryPoint::class.java)
    private val cloud = entry.cloudSaver()
    private val repository = entry.familyRepository()
    private val prefs = entry.userPrefs()
    private val tag = (1..6).map { ('a'..'z').random() }.joinToString("")
    private val file = File(context.cacheDir, "cloud-$tag.db")
    private var before: String? = null

    @Before
    fun setUp() {
        before = prefs.prefs.value.cloudUri
        cloud.start()
    }

    @After
    fun tearDown() = runBlocking {
        cloud.stop()
        before?.let { prefs.setCloudUri(it) }
        repository.currentGraph().people.filter { it.preferredName.contains(tag) }.forEach { repository.deletePerson(it.id) }
        file.delete()
        Unit
    }

    private fun contains(text: String) = file.exists() && String(file.readBytes(), Charsets.ISO_8859_1).contains(text)

    private fun waitFor(millis: Long, check: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + millis
        while (System.currentTimeMillis() < end) { if (check()) return true; Thread.sleep(200) }
        return check()
    }

    @Test
    fun choosingAFileSavesAtOnceAndEachChangeReplacesIt() = runBlocking {
        file.writeText("an older copy that is longer than nothing")
        cloud.choose(Uri.fromFile(file))
        assertTrue("written at once: ${cloud.state.value.error}", String(file.readBytes(), Charsets.ISO_8859_1).startsWith("SQLite format 3"))
        assertNotNull(prefs.prefs.value.cloudSavedAt)

        repository.savePerson(Person(preferredName = "Cloud $tag"))
        assertTrue("the change reaches the file", waitFor(15_000) { contains("Cloud $tag") })
        assertTrue(cloud.state.value.error == null)

        // Stopped: further changes leave the file alone.
        cloud.stop()
        repository.savePerson(Person(preferredName = "Later $tag"))
        Thread.sleep(CloudSaverDelay + 2_000)
        assertTrue(!contains("Later $tag"))
    }

    private companion object {
        const val CloudSaverDelay = balling.family.descendancytracker.data.CloudSaver.DEBOUNCE_MILLIS
    }
}
