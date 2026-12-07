package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.OrdinanceEntry
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.PersonOrdinances

/** A child who died before turning eight needs only to be sealed to parents; the other ordinances do not apply. */
object ChildOrdinances {
    val notApplicable = listOf(OrdinanceKind.BAPTISM, OrdinanceKind.CONFIRMATION, OrdinanceKind.INITIATORY, OrdinanceKind.ENDOWMENT)

    fun applies(person: Person): Boolean = !person.isLiving && PeopleFilters.diedBeforeEight(person)

    /** [ordinances] with every one but the sealing to parents set to Not applicable. */
    fun apply(ordinances: PersonOrdinances): PersonOrdinances =
        notApplicable.fold(ordinances) { o, kind -> o.with(kind, OrdinanceEntry(OrdinanceStatus.NOT_APPLICABLE)) }

    /** [ordinances] as they must be for [person]: unchanged unless the rule applies. */
    fun enforce(person: Person, ordinances: PersonOrdinances): PersonOrdinances = if (applies(person)) apply(ordinances) else ordinances
}
