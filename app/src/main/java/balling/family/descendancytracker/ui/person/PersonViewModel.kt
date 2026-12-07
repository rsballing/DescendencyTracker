package balling.family.descendancytracker.ui.person

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import balling.family.descendancytracker.core.model.ExternalLink
import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.ParentChildLink
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.PersonOrdinances
import balling.family.descendancytracker.core.model.SpouseLink
import balling.family.descendancytracker.core.model.StatusChoice
import balling.family.descendancytracker.core.rules.DateOrder
import balling.family.descendancytracker.core.rules.EligibilityRow
import balling.family.descendancytracker.core.rules.Kinship
import balling.family.descendancytracker.core.rules.ValidationException
import balling.family.descendancytracker.data.DerivedViews
import balling.family.descendancytracker.data.FamilyRepository
import balling.family.descendancytracker.data.Relation
import balling.family.descendancytracker.data.UserPrefs
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SpouseCard(val spouse: Person, val link: SpouseLink)
data class RelativeCard(val person: Person, val link: ParentChildLink)

data class PersonUiState(
    val loaded: Boolean = false,
    val person: Person? = null,
    val graph: FamilyGraph = FamilyGraph.EMPTY,
    val ordinances: PersonOrdinances? = null,
    val parents: List<RelativeCard> = emptyList(),
    val spouses: List<SpouseCard> = emptyList(),
    val children: List<RelativeCard> = emptyList(),
    val links: List<ExternalLink> = emptyList(),
    val kinship: String? = null,
    val pinned: Boolean = false,
    val eligibility: List<EligibilityRow> = emptyList(),
    val dateOrder: DateOrder = DateOrder.DAY_MONTH_YEAR,
)

@HiltViewModel
class PersonViewModel @Inject constructor(
    private val repository: FamilyRepository,
    private val derived: DerivedViews,
    private val prefs: UserPrefs,
) : ViewModel() {
    private val personId = MutableStateFlow<Long?>(null)

    val state: StateFlow<PersonUiState> = combine(derived.graph, personId, prefs.prefs) { graph, id, p ->
        val person = graph.person(id) ?: return@combine PersonUiState(loaded = graph !== FamilyGraph.EMPTY, graph = graph)
        PersonUiState(
            loaded = true,
            person = person,
            graph = graph,
            ordinances = graph.ordinances(person.id),
            parents = graph.parentLinksOf(person.id).mapNotNull { l -> graph.person(l.parentId)?.let { RelativeCard(it, l) } },
            spouses = graph.spouseLinksOf(person.id).mapNotNull { l -> graph.person(l.otherId(person.id))?.let { SpouseCard(it, l) } },
            children = graph.childLinksOf(person.id).mapNotNull { l -> graph.person(l.childId)?.let { RelativeCard(it, l) } },
            links = graph.externalLinksOf(person.id),
            kinship = Kinship.describe(graph, person.id),
            pinned = person.id in p.pinned,
            eligibility = derived.eligibility.buildDashboard(person, graph),
            dateOrder = p.dateOrder,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PersonUiState())

    fun setPerson(id: Long) {
        if (personId.value == id) return
        personId.value = id
        viewModelScope.launch { prefs.addRecent(id) }
    }

    fun setOrdinance(kind: OrdinanceKind, choice: StatusChoice) {
        val id = personId.value ?: return
        viewModelScope.launch { repository.setOrdinance(id, kind, choice) }
    }

    fun setSpouseSealing(linkId: Long, choice: StatusChoice) = viewModelScope.launch { repository.setSpouseSealing(linkId, choice) }

    /** A living person's yearly review: still done, as of today. */
    fun reviewedAgain() {
        val person = state.value.person ?: return
        viewModelScope.launch { repository.savePerson(person.copy(lastReviewedOn = java.time.LocalDate.now().toString())) }
    }

    fun setRoot() { personId.value?.let { viewModelScope.launch { repository.setRoot(it) } } }

    fun togglePin() { personId.value?.let { viewModelScope.launch { prefs.togglePinned(it) } } }

    fun delete(onDone: () -> Unit) {
        val id = personId.value ?: return
        viewModelScope.launch { repository.deletePerson(id); onDone() }
    }

    fun restore(id: Long) = viewModelScope.launch { repository.restorePerson(id) }

    fun removeParentLink(linkId: Long) = viewModelScope.launch { repository.removeParentChild(linkId) }

    fun removeSpouseLink(linkId: Long) = viewModelScope.launch { repository.removeSpouse(linkId) }

    fun removeExternalLink(id: Long) = viewModelScope.launch { repository.removeExternalLink(id) }

    fun setMarriageDate(linkId: Long, date: String) = viewModelScope.launch { repository.updateMarriageDate(linkId, date) }

    fun setSealingStatusDate(linkId: Long, date: String) = viewModelScope.launch { repository.updateSealingStatusDate(linkId, date) }

    /** Links an existing person; reports the outcome through [onResult]. */
    fun linkExisting(relation: Relation, otherId: Long, mirror: List<Long>, copyChildren: Boolean, onResult: (String) -> Unit) {
        val id = personId.value ?: return
        viewModelScope.launch {
            try {
                val skipped = repository.linkRelative(id, relation, otherId, mirror, copyChildren)
                val name = state.value.graph.person(otherId)?.displayName.orEmpty()
                onResult("Added $name as ${relation.label.lowercase()}" + if (skipped.isNotEmpty()) " · skipped: ${skipped.joinToString("; ")}" else "")
            } catch (e: ValidationException) {
                onResult(e.message ?: "Could not add relative.")
            }
        }
    }
}
