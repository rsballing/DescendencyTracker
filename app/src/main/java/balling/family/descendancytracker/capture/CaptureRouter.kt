package balling.family.descendancytracker.capture

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import balling.family.descendancytracker.core.capture.CaptureField
import balling.family.descendancytracker.core.capture.CaptureParser
import balling.family.descendancytracker.core.capture.CapturePlan
import balling.family.descendancytracker.core.capture.CapturePlanner
import balling.family.descendancytracker.core.capture.CapturedLink
import balling.family.descendancytracker.core.capture.FieldValue
import balling.family.descendancytracker.core.capture.ReviewItem
import balling.family.descendancytracker.core.rules.Names
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

sealed interface CaptureOutcome {
    /** [unsure]: the text did not look like what the field holds, so the user is offered a quick Undo. */
    data class Filled(val message: String, val unsure: Boolean = false) : CaptureOutcome
    data class Review(val plan: CapturePlan.Review) : CaptureOutcome
    data class AskWhere(val text: String, val links: List<CapturedLink>) : CaptureOutcome
    /** Nothing is armed and there is no capture in progress. */
    data class NoSession(val text: String) : CaptureOutcome
    data object NothingRecognised : CaptureOutcome
}

/**
 * Every entry route — Select & Fill, Copy & Return and Share — feeds text here. It runs the
 * parser and planner against the armed field and either fills the target or asks for review.
 */
@Singleton
class CaptureRouter @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val session: CaptureSession,
) {
    fun handle(text: String, clipHash: Int? = null): CaptureOutcome {
        val state = session.state.value ?: return CaptureOutcome.NoSession(text)
        val armed = state.armed
        val result = CaptureParser.parse(text, armed)
        val captured = state.captured.mapValues { it.value.value }
        return when (val plan = CapturePlanner.plan(result, armed, state.effectiveValues, captured, state.queue)) {
            is CapturePlan.Fill -> {
                val message = fillMessage(plan.fills, plan.links, armed)
                session.apply(plan.fills + plan.attached, plan.links, message, clipHash)
                buzz()
                CaptureOutcome.Filled(message, plan.unsure)
            }
            // Nothing conflicts and nothing typed would be replaced: fill straight away, with Undo, and no card.
            is CapturePlan.Review -> if (plan.items.all { it.ticked }) {
                CaptureOutcome.Filled(applyReview(plan.items, plan, clipHash))
            } else {
                clipHash?.let(session::markClipConsumed)
                CaptureOutcome.Review(plan)
            }
            is CapturePlan.AskWhere -> {
                clipHash?.let(session::markClipConsumed)
                CaptureOutcome.AskWhere(plan.text, plan.links)
            }
            CapturePlan.Nothing -> CaptureOutcome.NothingRecognised
        }
    }

    /** Applies the ticked items of a review card. */
    fun applyReview(items: List<ReviewItem>, plan: CapturePlan.Review, clipHash: Int? = null): String {
        val fills = items.map { FieldValue(it.field, it.value) }
        val message = if (fills.isEmpty() && plan.links.isNotEmpty()) "Link added"
        else "Filled ${fills.joinToString { it.field.label.lowercase() }}".replaceFirstChar { it.uppercase() }
        val attached = plan.attached.filter { a ->
            // Given names and surname follow the preferred name only when it was ticked.
            a.field == CaptureField.LIVING || fills.any { it.field == CaptureField.PREFERRED_NAME }
        }
        session.apply(fills + attached, plan.links, message, clipHash)
        buzz()
        return message
    }

    /** The user chose a field for free text. A preferred name also fills the given names and surname. */
    fun applyTo(field: CaptureField, text: String, links: List<CapturedLink>): String {
        val message = "${field.label} ← ${text.take(40)}"
        val split = if (field == CaptureField.PREFERRED_NAME) Names.split(text) else null
        val state = session.state.value
        // Given names or a surname the user typed are kept.
        val derived = listOfNotNull(split?.given?.let { FieldValue(CaptureField.GIVEN_NAMES, it) }, split?.surname?.let { FieldValue(CaptureField.SURNAME, it) })
            .filter { d -> state == null || state.effectiveValues[d.field].isNullOrBlank() || state.effectiveValues[d.field] == state.captured[d.field]?.value }
        session.apply(listOf(FieldValue(field, text)) + derived, links, message)
        buzz()
        return message
    }

    /** Starts a person capture for a brand-new person from text that arrived with nothing armed. */
    fun startNewPerson(text: String): CaptureOutcome {
        val key = UUID.randomUUID().toString()
        session.armPerson(key, "new person", "editor?draft=$key", emptyMap())
        return handle(text)
    }

    private fun fillMessage(fills: List<FieldValue>, links: List<CapturedLink>, armed: CaptureField?): String {
        if (fills.isEmpty()) return if (links.isNotEmpty()) "Added ${links.first().site.label} link" else "Nothing to fill"
        val fill = fills.first()
        val base = "${fill.field.label} ← ${fill.value.take(48)}"
        return if (armed != null && fill.field != armed) "$base · still waiting for ${armed.label.lowercase()}" else base
    }

    private fun buzz() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)
        }
        runCatching { vibrator?.vibrate(VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE)) }
    }
}
