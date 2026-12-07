package balling.family.descendancytracker

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import balling.family.descendancytracker.capture.CaptureSession
import balling.family.descendancytracker.capture.ProcessTextActivity
import balling.family.descendancytracker.core.capture.CaptureField
import balling.family.descendancytracker.di.AppEntryPoint
import dagger.hilt.android.EntryPointAccessors
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Select & Fill: text sent with ACTION_PROCESS_TEXT lands in the armed field and the queue advances. */
@RunWith(AndroidJUnit4::class)
class ProcessTextActivityTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var session: CaptureSession

    @Before
    fun setUp() {
        session = EntryPointAccessors.fromApplication(context, AppEntryPoint::class.java).captureSession()
        session.stop()
    }

    @After
    fun tearDown() = session.stop()

    private fun sendText(text: String) {
        val intent = Intent(context, ProcessTextActivity::class.java)
            .setAction(Intent.ACTION_PROCESS_TEXT)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_PROCESS_TEXT, text)
            .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
        ActivityScenario.launch<ProcessTextActivity>(intent).close()
    }

    @Test
    fun fillsArmedDateField() {
        session.armField("test", "Test person", "editor?draft=test", CaptureField.BIRTH_DATE, emptyMap())
        sendText("14 June 1904")
        val state = session.state.value!!
        assertEquals("14 Jun 1904", state.captured[CaptureField.BIRTH_DATE]?.value)
        assertEquals(null, state.armed) // A single armed field is finished once filled.
    }

    @Test
    fun personQueueAdvancesAndPidGoesToPidField() {
        session.armPerson("test", "Test person", "editor?draft=test", emptyMap())
        assertEquals(CaptureField.PREFERRED_NAME, session.state.value!!.armed)
        sendText("MARY ANN JONES")
        assertEquals("Mary Ann Jones", session.state.value!!.captured[CaptureField.PREFERRED_NAME]?.value)
        assertEquals("Jones", session.state.value!!.captured[CaptureField.SURNAME]?.value)
        assertEquals(CaptureField.PID, session.state.value!!.armed)
        sendText("https://www.familysearch.org/tree/person/details/KWJ1-ABC")
        assertEquals("KWJ1-ABC", session.state.value!!.captured[CaptureField.PID]?.value)
        assertEquals(1, session.state.value!!.links.size)
        assertEquals(CaptureField.BIRTH_DATE, session.state.value!!.armed)
        // Undo puts the PID field back and re-arms it.
        session.undo()
        assertEquals("", session.state.value!!.captured[CaptureField.PID]?.value)
        assertEquals(CaptureField.PID, session.state.value!!.armed)
    }
}
