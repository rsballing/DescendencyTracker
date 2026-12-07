package balling.family.descendancytracker.di

import balling.family.descendancytracker.capture.CaptureSession
import balling.family.descendancytracker.data.FamilyRepository
import balling.family.descendancytracker.data.UserPrefs
import balling.family.descendancytracker.ui.editor.DraftStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Lets instrumented tests reach the app's singletons without the Hilt test runner. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AppEntryPoint {
    fun captureSession(): CaptureSession
    fun familyRepository(): FamilyRepository
    fun draftStore(): DraftStore
    fun userPrefs(): UserPrefs
    fun feedbackLog(): balling.family.descendancytracker.data.FeedbackLog
    fun cloudSaver(): balling.family.descendancytracker.data.CloudSaver
}
