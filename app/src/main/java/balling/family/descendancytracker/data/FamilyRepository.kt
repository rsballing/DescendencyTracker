package balling.family.descendancytracker.data

import androidx.room.withTransaction
import balling.family.descendancytracker.core.model.ExternalSite
import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.PersonOrdinances
import balling.family.descendancytracker.core.model.StatusChoice
import balling.family.descendancytracker.core.model.StewardshipStatus
import balling.family.descendancytracker.core.rules.ChildOrdinances
import balling.family.descendancytracker.core.rules.DateText
import balling.family.descendancytracker.core.rules.PersonRules
import balling.family.descendancytracker.core.rules.RelationshipRules
import balling.family.descendancytracker.core.rules.ValidationException
import balling.family.descendancytracker.data.db.AppDatabase
import balling.family.descendancytracker.data.db.ExternalLinkEntity
import balling.family.descendancytracker.data.db.ParentChildLinkEntity
import balling.family.descendancytracker.data.db.SpouseLinkEntity
import balling.family.descendancytracker.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The single source of truth for family data. Every screen observes [graph]; every change goes
 * through a suspend function here so normalisation, validation and sync metadata are applied once.
 */
@Singleton
class FamilyRepository @Inject constructor(
    private val db: AppDatabase,
    @ApplicationScope scope: CoroutineScope,
) {
    private val dao = db.familyDao()

    val graph: StateFlow<FamilyGraph?> = combine(
        dao.observeActivePeople(),
        dao.observeActiveParentLinks(),
        dao.observeActiveSpouseLinks(),
        dao.observeOrdinances(),
        dao.observeActiveExternalLinks(),
    ) { people, parents, spouses, ordinances, links ->
        FamilyGraph(
            people.map { it.toModel() },
            parents.map { it.toModel() },
            spouses.map { it.toModel() },
            ordinances.map { it.toModel() },
            links.map { it.toModel() },
        )
    }.stateIn(scope, SharingStarted.Eagerly, null)

    init {
        // People entered before the rule, or brought in from a backup, are brought into line once the data is loaded.
        scope.launch { applyChildRule() }
    }

    /** Sets Not applicable on every ordinance but the sealing to parents for each child who died before 8. */
    suspend fun applyChildRule() {
        val graph = currentGraph()
        val now = now()
        val due = graph.people.filter { p -> ChildOrdinances.applies(p) && ChildOrdinances.apply(graph.ordinances(p.id)) != graph.ordinances(p.id) }
        if (due.isEmpty()) return
        db.withTransaction {
            due.forEach { p ->
                val previous = dao.ordinances(p.id)
                val current = previous?.toModel() ?: PersonOrdinances(p.id)
                dao.upsertOrdinances(ChildOrdinances.apply(current).toEntity(previous, now, DEVICE))
            }
        }
    }

    suspend fun currentGraph(): FamilyGraph = graph.first { it != null }!!

    /**
     * The graph once it satisfies [ready], for reading back a write: Room publishes changes a moment after they are
     * made. Gives up after [timeoutMs] and returns the latest graph.
     */
    suspend fun awaitGraph(timeoutMs: Long = 3_000, ready: (FamilyGraph) -> Boolean): FamilyGraph =
        withTimeoutOrNull(timeoutMs) { graph.first { it != null && ready(it) }!! } ?: currentGraph()

    /** Sets the marriage date on the spouse link between [a] and [b], when there is one and it differs. */
    suspend fun setMarriageDateBetween(a: Long, b: Long, marriageDate: String?) {
        val link = dao.spouseLinkBetween(a, b)?.takeIf { !it.isDeleted } ?: return
        val normalized = DateText.normalize(marriageDate)
        if (link.marriageDateText != normalized) updateMarriageDate(link.spouseLinkId, normalized)
    }

    private fun now(): String = Instant.now().toString()

    /**
     * Normalises, validates and saves a person. Returns the person's id. Throws [ValidationException].
     * A new person that carries a [Person.stableUuid] is created once: saving it again, even after a restart that lost
     * the returned id, updates the record with that uuid instead of adding another.
     */
    suspend fun savePerson(person: Person, ordinances: PersonOrdinances? = null): Long {
        val known = if (person.id == 0L && person.stableUuid.isNotBlank()) dao.personByUuid(person.stableUuid)?.personId else null
        val normalized = PersonRules.normalize(if (known != null) person.copy(id = known) else person, ::now)
        PersonRules.validate(normalized, currentGraph())
        val now = now()
        return db.withTransaction {
            val id = if (normalized.id == 0L) {
                dao.insertPerson(newPersonEntity(normalized, normalized.stableUuid.ifBlank { UUID.randomUUID().toString() }, now, DEVICE))
            } else {
                val existing = dao.person(normalized.id) ?: throw ValidationException("Person not found.")
                dao.updatePerson(
                    existing.withModel(normalized).copy(updatedAt = now, version = existing.version + 1, lastModifiedByDevice = DEVICE)
                )
                normalized.id
            }
            // A child who died before 8 needs only the sealing to parents; the rest are set Not applicable.
            val previous = dao.ordinances(id)
            val current = ordinances?.copy(personId = id) ?: previous?.toModel() ?: PersonOrdinances(id)
            val enforced = ChildOrdinances.enforce(normalized, current)
            if (ordinances != null || enforced != current) {
                dao.upsertOrdinances(enforced.toEntity(previous, now, DEVICE))
            }
            if (!dao.hasRoot()) dao.setRoot(id, now)
            id
        }
    }

    suspend fun deletePerson(id: Long) = dao.softDeletePerson(id, now())

    suspend fun restorePerson(id: Long) = dao.restorePerson(id, now())

    suspend fun setRoot(id: Long) = dao.setRoot(id, now())

    suspend fun setStewardship(personId: Long, status: StewardshipStatus) = dao.setStewardship(personId, status.name, now())

    suspend fun setOrdinance(personId: Long, kind: OrdinanceKind, choice: StatusChoice) {
        val now = now()
        db.withTransaction {
            val previous = dao.ordinances(personId)
            val current = previous?.toModel() ?: PersonOrdinances(personId)
            val person = dao.person(personId)?.toModel()
            val changed = current.with(kind, choice.toEntry())
            dao.upsertOrdinances((if (person != null) ChildOrdinances.enforce(person, changed) else changed).toEntity(previous, now, DEVICE))
        }
    }

    suspend fun setSpouseSealing(spouseLinkId: Long, choice: StatusChoice) {
        val link = dao.spouseLink(spouseLinkId) ?: return
        val entry = choice.toEntry()
        dao.updateSpouseLink(
            link.copy(
                sealingToSpouseStatus = entry.status.name, sealingReserved = entry.reserved,
                updatedAt = now(), version = link.version + 1, lastModifiedByDevice = DEVICE,
            )
        )
    }

    /** Sets the status of whichever ordinance a work item refers to. */
    suspend fun setStatus(personId: Long, kind: OrdinanceKind, spouseLinkId: Long?, choice: StatusChoice) {
        if (kind == OrdinanceKind.SEALED_TO_SPOUSE) setSpouseSealing(spouseLinkId ?: return, choice)
        else setOrdinance(personId, kind, choice)
    }

    suspend fun addParentChild(parentId: Long, childId: Long, childOrder: Int? = null): Long {
        RelationshipRules.validateParentChild(currentGraph(), parentId, childId, childOrder)
        val now = now()
        val existing = dao.parentLink(parentId, childId)
        if (existing != null) {
            // The desktop schema keeps a unique (parent, child) row, so revive a soft-deleted link.
            dao.updateParentLink(existing.copy(isDeleted = false, deletedAt = null, childOrder = childOrder, updatedAt = now, version = existing.version + 1))
            return existing.linkId
        }
        return dao.insertParentLink(
            ParentChildLinkEntity(
                stableUuid = UUID.randomUUID().toString(), parentPersonId = parentId, childPersonId = childId,
                childOrder = childOrder, notes = null, isDeleted = false, createdAt = now, updatedAt = now, deletedAt = null,
                version = 1, syncStatus = "LOCAL_ONLY", lastSyncedAt = null, lastModifiedByDevice = DEVICE,
            )
        )
    }

    suspend fun removeParentChild(linkId: Long) = dao.softDeleteParentLink(linkId, now())

    suspend fun addSpouse(personId: Long, spouseId: Long, marriageDate: String? = null): Long {
        RelationshipRules.validateSpouse(currentGraph(), personId, spouseId)
        val now = now()
        val existing = dao.spouseLinkBetween(personId, spouseId)
        if (existing != null) {
            dao.updateSpouseLink(existing.copy(isDeleted = false, deletedAt = null, updatedAt = now, version = existing.version + 1))
            return existing.spouseLinkId
        }
        return dao.insertSpouseLink(
            SpouseLinkEntity(
                stableUuid = UUID.randomUUID().toString(), personAId = personId, personBId = spouseId,
                marriageDateText = DateText.normalize(marriageDate),
                marriageNotes = null, sealingToSpouseStatus = "UNKNOWN", sealingStatusDate = null, sealingNotes = null,
                isDeleted = false, createdAt = now, updatedAt = now, deletedAt = null, version = 1, syncStatus = "LOCAL_ONLY",
                lastSyncedAt = null, lastModifiedByDevice = DEVICE, sealingReserved = false,
            )
        )
    }

    suspend fun updateMarriageDate(spouseLinkId: Long, marriageDate: String?) {
        val link = dao.spouseLink(spouseLinkId) ?: return
        dao.updateSpouseLink(
            link.copy(
                marriageDateText = DateText.normalize(marriageDate),
                updatedAt = now(), version = link.version + 1, lastModifiedByDevice = DEVICE,
            )
        )
    }

    suspend fun updateSealingStatusDate(spouseLinkId: Long, date: String?) {
        val link = dao.spouseLink(spouseLinkId) ?: return
        dao.updateSpouseLink(
            link.copy(
                sealingStatusDate = DateText.normalize(date),
                updatedAt = now(), version = link.version + 1, lastModifiedByDevice = DEVICE,
            )
        )
    }

    suspend fun removeSpouse(linkId: Long) = dao.softDeleteSpouseLink(linkId, now())

    /** Adds an external link unless the person already has the same one. */
    suspend fun addExternalLink(personId: Long, site: ExternalSite, value: String) {
        val trimmed = value.trim().ifEmpty { return }
        if (dao.externalLinks(personId).any { it.value.equals(trimmed, ignoreCase = true) }) return
        val now = now()
        dao.insertExternalLink(
            ExternalLinkEntity(
                stableUuid = UUID.randomUUID().toString(), personId = personId, site = site.name, value = trimmed,
                isDeleted = false, createdAt = now, updatedAt = now, deletedAt = null, version = 1, syncStatus = "LOCAL_ONLY",
            )
        )
    }

    suspend fun removeExternalLink(id: Long) = dao.softDeleteExternalLink(id, now())

    /**
     * Links [otherId] to [personId] as a [relation]. For a child, [mirrorSpouseIds] also become its
     * parents; for a spouse, [copyChildren] makes the new spouse a parent of [personId]'s children.
     * Returns notes about mirrored links that were skipped (for example, a child with two parents).
     */
    suspend fun linkRelative(
        personId: Long,
        relation: Relation,
        otherId: Long,
        mirrorSpouseIds: List<Long> = emptyList(),
        copyChildren: Boolean = false,
    ): List<String> {
        val skipped = ArrayList<String>()
        when (relation) {
            Relation.PARENT -> addParentChild(otherId, personId)
            Relation.CHILD -> {
                addParentChild(personId, otherId)
                for (spouseId in mirrorSpouseIds) {
                    try { addParentChild(spouseId, otherId) } catch (e: ValidationException) { skipped += e.message.orEmpty() }
                }
            }
            Relation.SPOUSE -> {
                addSpouse(personId, otherId)
                if (copyChildren) {
                    for (child in currentGraph().childrenOf(personId)) {
                        try { addParentChild(otherId, child.id) } catch (e: ValidationException) { skipped += e.message.orEmpty() }
                    }
                }
            }
        }
        return skipped
    }

    suspend fun clearAll() = db.withTransaction {
        dao.deleteAllExternalLinks()
        dao.deleteAllOrdinances()
        dao.deleteAllParentLinks()
        dao.deleteAllSpouseLinks()
        dao.deleteAllPeople()
    }

    companion object {
        const val DEVICE = "android"
    }
}

enum class Relation(val label: String) {
    PARENT("Parent"),
    CHILD("Child"),
    SPOUSE("Spouse");

    companion object {
        fun of(name: String?): Relation? = entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}
