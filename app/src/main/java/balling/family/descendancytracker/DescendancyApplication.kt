package balling.family.descendancytracker

import android.app.Application
import balling.family.descendancytracker.capture.CaptureNotifier
import balling.family.descendancytracker.data.CloudSaver
import balling.family.descendancytracker.ui.editor.Autosaver
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class DescendancyApplication : Application() {
    @Inject lateinit var captureNotifier: CaptureNotifier

    /** Created at launch so entries left unfinished last time are saved and linked as soon as they can be. */
    @Inject lateinit var autosaver: Autosaver

    @Inject lateinit var cloudSaver: CloudSaver

    override fun onCreate() {
        super.onCreate()
        captureNotifier.start()
        cloudSaver.start()
    }
}
