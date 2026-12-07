package balling.family.descendancytracker.data

import balling.family.descendancytracker.core.model.OrdinanceEntry
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.PersonOrdinances
import balling.family.descendancytracker.core.model.Sex
import javax.inject.Inject

/** A small fictional family for the Settings test-data reset. */
class SampleData @Inject constructor(private val repository: FamilyRepository) {

    suspend fun load() {
        repository.clearAll()
        val complete = OrdinanceEntry(OrdinanceStatus.COMPLETE)
        suspend fun add(name: String, sex: Sex, birth: String?, death: String?, living: Boolean = false, place: String? = null, done: Boolean = false) =
            repository.savePerson(
                Person(preferredName = name, sex = sex, birthDateText = birth, deathDateText = death, isLiving = living, birthPlace = place),
                if (done) PersonOrdinances(0, complete, complete, complete, complete, complete) else null,
            )

        val me = add("Alex Example", Sex.UNKNOWN, "1990", null, living = true)
        val dad = add("Samuel Example", Sex.MALE, "1958", null, living = true)
        val mom = add("Ruth Lambert", Sex.FEMALE, "1960", null, living = true)
        val gpa = add("Henry Example", Sex.MALE, "12 Mar 1921", "4 Feb 1995", place = "Provo, Utah, Utah, United States", done = true)
        val gma = add("Eliza Thornton", Sex.FEMALE, "1924", "2001", place = "Manti, Sanpete, Utah, United States")
        val ggpa = add("Josiah Example", Sex.MALE, "1880", "1914", place = "Springville, Utah, Utah, United States")
        val ggma = add("Mary Ann Jones", Sex.FEMALE, "14 Jun 1884", "1918")
        val greatAunt = add("Clara Example", Sex.FEMALE, "1906", "1917")
        val greatUncle = add("Walter Example", Sex.MALE, "1909", "1930")
        val cousin = add("Nora Example", Sex.FEMALE, "1935", null)
        val mgpa = add("Peter Lambert", Sex.MALE, "1930", "2010")

        repository.setRoot(me)
        repository.linkRelative(me, Relation.PARENT, dad)
        repository.linkRelative(me, Relation.PARENT, mom)
        repository.linkRelative(dad, Relation.SPOUSE, mom)
        repository.linkRelative(dad, Relation.PARENT, gpa)
        repository.linkRelative(dad, Relation.PARENT, gma)
        repository.linkRelative(gpa, Relation.SPOUSE, gma)
        repository.linkRelative(gpa, Relation.PARENT, ggpa)
        repository.linkRelative(gpa, Relation.PARENT, ggma)
        repository.linkRelative(ggpa, Relation.SPOUSE, ggma)
        repository.linkRelative(ggpa, Relation.CHILD, greatAunt, mirrorSpouseIds = listOf(ggma))
        repository.linkRelative(ggpa, Relation.CHILD, greatUncle, mirrorSpouseIds = listOf(ggma))
        repository.linkRelative(greatUncle, Relation.CHILD, cousin)
        repository.linkRelative(mom, Relation.PARENT, mgpa)
    }
}
