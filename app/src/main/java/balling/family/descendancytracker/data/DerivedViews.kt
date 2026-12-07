package balling.family.descendancytracker.data

import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.rules.AncestorLines
import balling.family.descendancytracker.core.rules.OrdinanceEligibility
import balling.family.descendancytracker.core.rules.WorkQueue
import balling.family.descendancytracker.core.rules.WorkQueueRow
import balling.family.descendancytracker.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

/** The derived views, computed once per data change and shared by every screen. */
@Singleton
class DerivedViews @Inject constructor(
    repository: FamilyRepository,
    @ApplicationScope scope: CoroutineScope,
) {
    val eligibility = OrdinanceEligibility()
    val ancestorLines = AncestorLines(eligibility)
    private val workQueueBuilder = WorkQueue(eligibility)

    val graph: StateFlow<FamilyGraph> = repository.graph.map { it ?: FamilyGraph.EMPTY }
        .stateIn(scope, SharingStarted.Eagerly, FamilyGraph.EMPTY)

    val workQueue: StateFlow<List<WorkQueueRow>> = graph.map { workQueueBuilder.build(it) }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Each person's most urgent bucket, used for attention colouring in lists and trees. */
    val attention: StateFlow<Map<Long, OrdinanceStatus>> = workQueue.map { rows -> rows.associate { it.personId to it.bucket } }
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())
}
