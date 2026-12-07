package balling.family.descendancytracker

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.StatusChoice
import balling.family.descendancytracker.di.AppEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** A child who died before 8 is saved with every ordinance but the sealing to parents Not applicable. */
@RunWith(AndroidJUnit4::class)
class ChildOrdinancesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repository = EntryPointAccessors.fromApplication(context, AppEntryPoint::class.java).familyRepository()
    private val tag = (1..6).map { ('a'..'z').random() }.joinToString("")

    @After
    fun tearDown() = runBlocking {
        repository.currentGraph().people.filter { it.preferredName.contains(tag) }.forEach { repository.deletePerson(it.id) }
    }

    @Test
    fun savingAndChangingKeepOnlyTheSealingToParents() = runBlocking {
        val id = repository.savePerson(Person(preferredName = "Child $tag", birthDateText = "1900", deathDateText = "1903"))
        val g = repository.awaitGraph { it.ordinances(id).baptism.status == OrdinanceStatus.NOT_APPLICABLE }
        listOf(OrdinanceKind.BAPTISM, OrdinanceKind.CONFIRMATION, OrdinanceKind.INITIATORY, OrdinanceKind.ENDOWMENT)
            .forEach { assertEquals(it.name, OrdinanceStatus.NOT_APPLICABLE, g.ordinances(id)[it].status) }
        assertEquals(OrdinanceStatus.UNKNOWN, g.ordinances(id).sealedToParents.status)

        repository.setOrdinance(id, OrdinanceKind.SEALED_TO_PARENTS, StatusChoice.OPEN)
        repository.setOrdinance(id, OrdinanceKind.BAPTISM, StatusChoice.OPEN)
        val after = repository.awaitGraph { it.ordinances(id).sealedToParents.status == OrdinanceStatus.OPEN }
        assertEquals(OrdinanceStatus.NOT_APPLICABLE, after.ordinances(id).baptism.status)

        // An adult is left alone.
        val adult = repository.savePerson(Person(preferredName = "Adult $tag", birthDateText = "1900", deathDateText = "1950"))
        assertEquals(OrdinanceStatus.UNKNOWN, repository.awaitGraph { it.person(adult) != null }.ordinances(adult).baptism.status)
    }
}
