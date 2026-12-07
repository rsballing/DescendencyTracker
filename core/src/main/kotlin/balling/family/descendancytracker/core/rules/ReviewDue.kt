package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.ReviewedStatus
import java.time.LocalDate

/**
 * A living person marked done needs looking at again once a year, in case of new marriages, children or a death. Due
 * when their review is a year old, or has no date.
 */
object ReviewDue {
    fun isDue(person: Person, today: LocalDate = LocalDate.now()): Boolean {
        if (!person.isLiving || person.reviewedStatus != ReviewedStatus.REVIEWED) return false
        val on = FamilyStats.dateOf(person.lastReviewedOn, java.time.ZoneId.systemDefault()) ?: return true
        return !on.plusYears(1).isAfter(today)
    }
}
