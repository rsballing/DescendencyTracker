package balling.family.descendancytracker.ui.components

import balling.family.descendancytracker.core.model.ReviewedStatus
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** "Reviewed 27 Nov 2026", "Review in progress" or "Not reviewed". */
fun reviewText(status: ReviewedStatus, lastReviewedOn: String?): String = when (status) {
    ReviewedStatus.NOT_REVIEWED -> "Not reviewed"
    ReviewedStatus.IN_PROGRESS -> "Review in progress"
    ReviewedStatus.REVIEWED -> listOfNotNull("Reviewed", lastReviewedOn?.let(::formatReviewDate)).joinToString(" ")
}

private fun formatReviewDate(iso: String): String =
    runCatching { LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())) }.getOrDefault(iso)
