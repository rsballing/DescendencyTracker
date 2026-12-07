package balling.family.descendancytracker.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Pending
import balling.family.descendancytracker.core.model.ChildrenListed
import balling.family.descendancytracker.core.rules.ReviewDue
import balling.family.descendancytracker.ui.Features
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.platform.LocalContext
import balling.family.descendancytracker.ui.components.openFamilySearch
import balling.family.descendancytracker.ui.components.reviewText
import androidx.compose.material3.rememberModalBottomSheetState
import java.time.LocalDate
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.filled.Place
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import balling.family.descendancytracker.core.rules.PlaceLibrary
import balling.family.descendancytracker.core.rules.SpouseSealing
import balling.family.descendancytracker.ui.components.SealingRow
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import balling.family.descendancytracker.ui.Routes
import balling.family.descendancytracker.ui.components.ChoiceChip
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import balling.family.descendancytracker.capture.CaptureState
import balling.family.descendancytracker.core.capture.CaptureField
import balling.family.descendancytracker.core.model.ExternalSite
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.ReviewedStatus
import balling.family.descendancytracker.core.model.Sex
import balling.family.descendancytracker.core.model.StatusChoice
import balling.family.descendancytracker.core.model.StewardshipStatus
import balling.family.descendancytracker.core.rules.DateOrder
import balling.family.descendancytracker.core.rules.DateSuggestions
import balling.family.descendancytracker.core.rules.DateText
import balling.family.descendancytracker.core.rules.Names
import balling.family.descendancytracker.data.Relation
import balling.family.descendancytracker.ui.LocalAppActions
import balling.family.descendancytracker.ui.components.DateFocusChain
import balling.family.descendancytracker.ui.components.DateInputField
import balling.family.descendancytracker.ui.components.StatusChip
import balling.family.descendancytracker.ui.components.StatusSheet
import balling.family.descendancytracker.ui.components.rememberDateFocusChain
import kotlinx.coroutines.launch

/** The focused editors that open from the summary rows. Each needs the keyboard or several fields, so each is full height. */
private enum class Section(val title: String) {
    IDENTITY("Identity"),
    BIRTH("Birth"),
    DEATH("Death"),
    MARRIAGE("Marriage"),
    ORDINANCES("Ordinances"),
    ADD_RECORD("Add online record"),
    NOTES("Notes"),
    ADD_RELATIONSHIP("Add relationship"),
}

/** Short choices that open as bottom sheets. */
private enum class Sheet { RESEARCH }

/** Where a rule a value breaks lives, so it can be marked and jumped to even when its editor is closed. */
private enum class ErrorTarget { NAME, PID, IDENTITY, DEATH }

private fun errorTarget(message: String): ErrorTarget? = when {
    message.contains("Preferred name", ignoreCase = true) -> ErrorTarget.NAME
    message.contains("PID") -> ErrorTarget.PID
    message.contains("living", ignoreCase = true) -> ErrorTarget.IDENTITY
    message.contains("Death", ignoreCase = true) -> ErrorTarget.DEATH
    else -> null
}

/** The section that holds a captured field, so its row can show that capture is waiting for it. */
private fun sectionOf(field: CaptureField): Section? = when (field) {
    CaptureField.GIVEN_NAMES, CaptureField.SURNAME, CaptureField.SEX, CaptureField.LIVING -> Section.IDENTITY
    CaptureField.BIRTH_DATE, CaptureField.BIRTH_PLACE -> Section.BIRTH
    CaptureField.DEATH_DATE, CaptureField.DEATH_PLACE -> Section.DEATH
    CaptureField.MARRIAGE_DATE -> Section.MARRIAGE
    CaptureField.NOTES -> Section.NOTES
    CaptureField.PREFERRED_NAME, CaptureField.PID -> null
}

/**
 * Quick entry first (preferred name and PID), then family relationships, then one summary row per group that opens a
 * focused editor. There is no Save: every edit is kept as it is typed, the person is created once the rules are met,
 * and Back simply returns.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(vm: EditorViewModel = hiltViewModel()) {
    val form by vm.form.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    val capture by vm.capture.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val title by vm.title.collectAsStateWithLifecycle()
    val askMarriage by vm.askMarriage.collectAsStateWithLifecycle()
    val relationships by vm.relationships.collectAsStateWithLifecycle()
    val dateOrder by vm.dateOrder.collectAsStateWithLifecycle()
    val suggestedBirth by vm.suggestedBirthYear.collectAsStateWithLifecycle()
    val actions = LocalAppActions.current
    val scope = rememberCoroutineScope()

    // Opened on one section (from the Family Map): closing it closes the editor and returns there in one step.
    val direct = remember { vm.directSection?.let { name -> Section.entries.firstOrNull { it.name == name } } }
    var section by rememberSaveable { mutableStateOf(direct) }
    var sheet by rememberSaveable { mutableStateOf<Sheet?>(null) }
    var statusFor by remember { mutableStateOf<OrdinanceKind?>(null) }
    var sealingFor by remember { mutableStateOf<SpouseSealing?>(null) }
    val sealings by vm.spouseSealings.collectAsStateWithLifecycle()
    val childRule by vm.childRule.collectAsStateWithLifecycle()
    // Hoisted so the form comes back at the same scroll position after an editor closes.
    val formScroll = rememberScrollState()
    val nameFocus = remember { FocusRequester() }
    val pidFocus = remember { FocusRequester() }
    val armed = capture?.armed

    // A missing name on an entry not yet created is not an error: the entry is simply a draft until it has one.
    val invalid = (status.save as? SaveStatus.Invalid)?.message
    val needsName = invalid != null && !status.created && errorTarget(invalid) == ErrorTarget.NAME
    val error = invalid?.takeUnless { needsName }
    val failure = (status.save as? SaveStatus.Failed)?.message ?: status.writeError
    val target = error?.let(::errorTarget)

    // The first tap on PID, or on Preferred name once there is a PID, goes to FamilySearch, with the field waiting for
    // the copied text; once the user has been there, taps type in the field as usual.
    val familySearchFirst by vm.familySearchFirst.collectAsStateWithLifecycle()
    val relativePid by vm.relativePid.collectAsStateWithLifecycle()
    val pidFirst by vm.isNewRelative.collectAsStateWithLifecycle()
    var visitedFamilySearch by rememberSaveable { mutableStateOf(listOf<String>()) }
    val context = LocalContext.current
    fun goToFamilySearch(field: CaptureField): (() -> Unit)? =
        if (!familySearchFirst || field.name in visitedFamilySearch ||
            (field == CaptureField.PREFERRED_NAME && form.fsPid.isBlank())
        ) null
        else ({
            visitedFamilySearch = visitedFamilySearch + field.name
            vm.armField(field)
            // For a new relative the PID is found from the focus person's page; the name then comes from the page
            // of the PID just entered.
            val pid = when (field) {
                CaptureField.PID -> relativePid ?: form.fsPid
                else -> form.fsPid
            }
            openFamilySearch(context, pid)
        })

    // Birth, death and marriage open their editor and, the first time while still empty, go straight on to this
    // person's FamilySearch page with the date waiting for what is copied there. Without a PID they only open.
    fun openEvent(event: Section, field: CaptureField, empty: Boolean) {
        section = event
        if (familySearchFirst && empty && form.fsPid.isNotBlank() && event.name !in visitedFamilySearch) {
            visitedFamilySearch = visitedFamilySearch + event.name
            vm.armField(field)
            openFamilySearch(context, form.fsPid)
        }
    }

    // A new person opens ready to type the name, unless the first tap is to go to FamilySearch; only once, so closing
    // an editor never jumps back to the top.
    var autoFocused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(loaded) {
        if (!loaded) return@LaunchedEffect
        if (!autoFocused && vm.isNew && !familySearchFirst && form.preferredName.isEmpty() && vm.capture.value == null) {
            runCatching { nameFocus.requestFocus() }
        }
        autoFocused = true
    }

    val leave = { vm.leave(); actions.back(); Unit }
    BackHandler(enabled = section == null) { leave() }
    val closeSection = { if (direct != null && section == direct) leave() else section = null }
    BackHandler(enabled = section != null) { closeSection() }

    fun show(errorTarget: ErrorTarget?) {
        when (errorTarget) {
            ErrorTarget.NAME -> { scope.launch { formScroll.animateScrollTo(0) }; runCatching { nameFocus.requestFocus() } }
            ErrorTarget.PID -> { scope.launch { formScroll.animateScrollTo(0) }; runCatching { pidFocus.requestFocus() } }
            ErrorTarget.IDENTITY -> section = Section.IDENTITY
            ErrorTarget.DEATH -> section = Section.DEATH
            null -> Unit
        }
    }

    val birthYear = DateText.extractYear(form.birthDate) ?: suggestedBirth
    val dateField: @Composable (String, CaptureField, DateFocusChain<CaptureField>) -> Unit = { label, field, chain ->
        val suggested = when (field) {
            CaptureField.BIRTH_DATE -> suggestedBirth
            CaptureField.DEATH_DATE -> DateSuggestions.deathYear(birthYear)
            CaptureField.MARRIAGE_DATE -> DateSuggestions.marriageYear(birthYear)
            else -> null
        }
        DateField(label, form.get(field), field, armed, vm::armField, dateOrder, chain, suggested) { vm.setField(field, it) }
    }

    // What the ordinances were before "All complete" was turned on, so turning it off puts them back.
    var beforeAllComplete by rememberSaveable { mutableStateOf(mapOf<String, String>()) }
    val open = section
    if (open != null) {
        SectionEditor(
            section = open,
            capture = capture,
            error = error?.takeIf { (target == ErrorTarget.IDENTITY && open == Section.IDENTITY) || (target == ErrorTarget.DEATH && open == Section.DEATH) },
            onClose = closeSection,
            onSkip = vm::skip, onStop = vm::stopCapture, onUndo = vm::undoCapture, onRestart = vm::capturePerson,
            topActions = {
                when (open) {
                    Section.IDENTITY -> TopSwitch("Living", form.isLiving, "livingSwitch") { v ->
                        vm.edit { it.copy(isLiving = v, deathDate = if (v) "" else it.deathDate) }
                    }
                    Section.ORDINANCES -> {
                        val allComplete = OrdinanceKind.personal.all { form.ordinances[it].choice == StatusChoice.COMPLETE } &&
                            sealings.all { it.choice == StatusChoice.COMPLETE }
                        TopSwitch("All complete", allComplete, "allCompleteSwitch") { on ->
                            if (on) {
                                // Kept so turning it off again puts back what was there.
                                beforeAllComplete = OrdinanceKind.personal.associate { it.name to form.ordinances[it].choice.name } +
                                    sealings.associate { "s${it.linkId}" to it.choice.name }
                                OrdinanceKind.personal.forEach { vm.setOrdinance(it, StatusChoice.COMPLETE) }
                                sealings.forEach { vm.setSpouseSealing(it.linkId, StatusChoice.COMPLETE) }
                            } else {
                                val before = beforeAllComplete
                                OrdinanceKind.personal.forEach { kind ->
                                    vm.setOrdinance(kind, before[kind.name]?.let(StatusChoice::valueOf) ?: StatusChoice.UNKNOWN)
                                }
                                sealings.forEach { sl -> vm.setSpouseSealing(sl.linkId, before["s${sl.linkId}"]?.let(StatusChoice::valueOf) ?: StatusChoice.UNKNOWN) }
                                beforeAllComplete = emptyMap()
                            }
                        }
                    }
                    else -> Unit
                }
            },
        ) {
            when (open) {
                Section.IDENTITY -> IdentityEditor(form, armed, vm)
                Section.BIRTH -> LifeEventEditor(CaptureField.BIRTH_DATE, "Birth date", CaptureField.BIRTH_PLACE, "Birth place", form, armed, vm, dateField)
                Section.DEATH -> LifeEventEditor(CaptureField.DEATH_DATE, "Death date", CaptureField.DEATH_PLACE, "Death place", form, armed, vm, dateField)
                Section.MARRIAGE -> LifeEventEditor(CaptureField.MARRIAGE_DATE, "Marriage date", null, null, form, armed, vm, dateField)
                Section.ORDINANCES -> OrdinancesEditor(
                    form, sealings, childRule = childRule, pendingSpouses = relationships.count { it.relation == Relation.SPOUSE && it.isPending },
                    onStatus = { statusFor = it }, onSealing = { sealingFor = it },
                ) { v -> vm.edit { it.copy(ordinances = it.ordinances.copy(notes = v)) } }
                Section.NOTES -> NotesEditor(form, armed, vm)
                Section.ADD_RECORD -> AddRecordEditor(onAdd = { site, value -> vm.addLink(site, value); section = null })
                Section.ADD_RELATIONSHIP -> RelativePicker(
                    personName = form.preferredName.trim().ifBlank { "this person" },
                    candidates = { _, query -> vm.candidates(query) },
                    suggestions = { relation -> if (relation == Relation.PARENT) vm.parentSuggestions() else emptyList() },
                    barred = { relation ->
                        val who = form.preferredName.trim().ifBlank { "This person" }
                        when {
                            relation == Relation.CHILD && form.confirmedNoChildren -> "$who is confirmed to have no children. To add one, first turn that off under Research."
                            relation == Relation.PARENT && relationships.count { it.relation == Relation.PARENT } >= 2 -> "$who already has two parents."
                            relation == Relation.SPOUSE && form.confirmedNoSpouse -> "$who is confirmed to have no spouse. To add one, first turn that off under Research."
                            else -> null
                        }
                    },
                    onLink = { relation, id -> vm.addRelationship(relation, id).also { if (it == null) section = null } },
                    onCreate = { relation, name ->
                        val key = vm.createRelative(relation, name)
                        section = null
                        actions.nav.navigate(Routes.draft(key))
                    },
                )
            }
        }
    } else {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (loaded) StatusLine(status, needsName = needsName, problem = error != null || failure != null)
                        }
                    },
                    navigationIcon = { IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                )
            },
        ) { padding ->
            Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
                if (!loaded) return@Column
                Column(Modifier.weight(1f).verticalScroll(formScroll).testTag("editorForm")) {

                    // Quick entry: what creating the person needs.
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("* Required", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        }
                        val nameField: @Composable () -> Unit = {
                            CaptureTextField(
                                "Preferred name *", form.preferredName, CaptureField.PREFERRED_NAME, armed, vm::armField,
                                capitalization = KeyboardCapitalization.Words,
                                error = error?.takeIf { target == ErrorTarget.NAME },
                                imeAction = if (pidFirst) ImeAction.Done else ImeAction.Next,
                                onImeAction = { if (!pidFirst) runCatching { pidFocus.requestFocus() } },
                                modifier = Modifier.focusRequester(nameFocus).testTag("preferredName"),
                                onFirstTap = goToFamilySearch(CaptureField.PREFERRED_NAME),
                            ) { vm.setField(CaptureField.PREFERRED_NAME, it) }
                        }
                        val pidField: @Composable () -> Unit = {
                            CaptureTextField(
                                "FamilySearch PID", form.fsPid, CaptureField.PID, armed, vm::armField,
                                capitalization = KeyboardCapitalization.Characters,
                                error = error?.takeIf { target == ErrorTarget.PID },
                                imeAction = if (pidFirst) ImeAction.Next else ImeAction.Done,
                                onImeAction = { if (pidFirst) runCatching { nameFocus.requestFocus() } },
                                modifier = Modifier.focusRequester(pidFocus).testTag("pid"),
                                onFirstTap = goToFamilySearch(CaptureField.PID),
                            ) { vm.setPid(it) }
                        }
                        // A new parent, child or spouse starts with the PID, found from the focus person's FamilySearch
                        // page; the name then comes from the page of that PID.
                        if (pidFirst) { pidField(); nameField() } else { nameField(); pidField() }
                    }

                    Group("Family relationships") {
                        relationships.forEach { item ->
                            RelationshipRow(
                                item,
                                onChange = { to -> vm.changeRelationship(item, to) { problem -> problem?.let { actions.message(it, null, null) } } },
                                onRemove = { vm.removeRelationship(item) },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        ActionRow("Add relationship", Modifier.testTag("addRelationship")) { section = Section.ADD_RELATIONSHIP }
                    }

                    Group("Identity") {
                        val names = listOf(form.givenNames, form.surname).filter { it.isNotBlank() }.joinToString(" ")
                        val summary = listOfNotNull(
                            names.ifBlank { null },
                            form.sex.takeIf { it != Sex.UNKNOWN }?.label,
                            "Living".takeIf { form.isLiving },
                        ).joinToString(" · ")
                        SummaryRow(
                            "Names, sex and living", summary.ifBlank { null }, "Add given names, surname, sex",
                            onClick = { section = Section.IDENTITY },
                            armedField = armed?.takeIf { sectionOf(it) == Section.IDENTITY },
                            error = error?.takeIf { target == ErrorTarget.IDENTITY },
                        )
                    }

                    Group("Life events") {
                        LifeEventRow("Birth", form.birthDate, form.birthPlace, dateOrder, armed, Section.BIRTH) {
                            openEvent(Section.BIRTH, CaptureField.BIRTH_DATE, form.birthDate.isBlank() && form.birthPlace.isBlank())
                        }
                        if (!form.isLiving) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            LifeEventRow(
                                "Death", form.deathDate, form.deathPlace, dateOrder, armed, Section.DEATH,
                                error = error?.takeIf { target == ErrorTarget.DEATH },
                            ) { openEvent(Section.DEATH, CaptureField.DEATH_DATE, form.deathDate.isBlank() && form.deathPlace.isBlank()) }
                        }
                        if (askMarriage) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            LifeEventRow("Marriage", form.marriageDate, null, dateOrder, armed, Section.MARRIAGE) {
                                openEvent(Section.MARRIAGE, CaptureField.MARRIAGE_DATE, form.marriageDate.isBlank())
                            }
                        }
                    }

                    Group("Ordinances") {
                        SummaryRow("Status", ordinanceSummary(form, sealings), "All unknown", onClick = { section = Section.ORDINANCES })
                    }

                    Group("Research") {
                        SummaryRow("Research", researchSummary(form), "", onClick = { sheet = Sheet.RESEARCH }, summaryLines = 2)
                    }

                    Group("Online records") {
                        form.links.forEach { link ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(link.site.label, style = MaterialTheme.typography.titleSmall)
                                    Text(link.value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { vm.removeLink(link) }) { Icon(Icons.Filled.Close, contentDescription = "Remove ${link.site.label} record") }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        ActionRow("Add record") { section = Section.ADD_RECORD }
                    }

                    Group("Notes") {
                        SummaryRow(
                            "Notes", form.notes.trim().ifBlank { null }, "Add notes",
                            onClick = { section = Section.NOTES },
                            summaryLines = 2,
                            armedField = armed?.takeIf { it == CaptureField.NOTES },
                        )
                    }
                    Spacer(Modifier.size(24.dp))
                }
                if (error != null || failure != null) {
                    ProblemBar(
                        message = failure?.let { "Couldn't save: $it" } ?: error!!,
                        kept = status.created,
                        canShow = failure == null && target != null,
                        onShow = { show(target) },
                        onRetry = if (failure != null) vm::retry else null,
                    )
                }
            }
        }
    }

    when (sheet) {
        Sheet.RESEARCH -> ResearchSheet(form, vm, onDismiss = { sheet = null })
        null -> Unit
    }

    statusFor?.let { kind ->
        StatusSheet(kind.label, form.preferredName.ifBlank { null }, form.ordinances[kind].choice,
            onPick = { vm.setOrdinance(kind, it) }, onDismiss = { statusFor = null })
    }
    sealingFor?.let { sealing ->
        StatusSheet(
            "Sealed to spouse", "${form.preferredName.ifBlank { "This person" }} and ${sealing.spouseName}", sealing.choice,
            onPick = { vm.setSpouseSealing(sealing.linkId, it) }, onDismiss = { sealingFor = null },
        )
    }
}

/** Under the title: Saved, Saving…, or that the entry is still a draft. Announced politely as it changes. */
@Composable
private fun StatusLine(status: EditorStatus, needsName: Boolean, problem: Boolean) {
    val colors = MaterialTheme.colorScheme
    val (text, icon) = when {
        problem -> (if (status.created) "Not saved · the last valid version is kept" else "Not saved yet") to Icons.Filled.ErrorOutline
        needsName -> "Draft · add a preferred name to save" to Icons.Filled.EditNote
        status.save == SaveStatus.Saving -> "Saving…" to Icons.Filled.CloudSync
        status.created -> "Saved" to Icons.Filled.CloudDone
        else -> return
    }
    Row(
        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }.testTag("saveStatus"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (problem) colors.error else colors.onSurfaceVariant, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = if (problem) colors.error else colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A value breaks a rule, or saving failed. Says what, that the last valid record is untouched, and offers a way to the
 * field (Show) or another try (Retry).
 */
@Composable
private fun ProblemBar(message: String, kept: Boolean, canShow: Boolean, onShow: () -> Unit, onRetry: (() -> Unit)?) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive }.testTag("saveError"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.ErrorOutline, contentDescription = "Error", tint = MaterialTheme.colorScheme.onErrorContainer)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                Text(
                    if (kept) "Your edits are kept here; the saved record is unchanged until this is fixed." else "Your edits are kept here.",
                    color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall,
                )
            }
            if (canShow) TextButton(onClick = onShow, modifier = Modifier.heightIn(min = 48.dp)) { Text("Show") }
            onRetry?.let { TextButton(onClick = it, modifier = Modifier.heightIn(min = 48.dp)) { Text("Retry") } }
        }
    }
}

/** "+ Add relationship": an action at the foot of a group. */
@Composable
private fun ActionRow(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Text(label, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
    }
}

/** One relationship: its type, the other person, whether it is still waiting, and a menu to correct or remove it. */
@Composable
private fun RelationshipRow(item: RelationshipItem, onChange: (Relation) -> Unit, onRemove: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}.testTag("relationship-${item.relation.name}-${item.otherName}")) {
            Text(item.relation.label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Text(item.otherName, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (item.isPending) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (item.error != null) Icons.Filled.ErrorOutline else Icons.Filled.HourglassEmpty, contentDescription = null,
                        tint = if (item.error != null) colors.error else colors.onSurfaceVariant, modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        item.error?.let { "Not linked: $it" } ?: "Pending · links when both people are saved",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (item.error != null) colors.error else colors.onSurfaceVariant,
                    )
                }
            }
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Change or remove ${item.relation.label.lowercase()} ${item.otherName}")
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                Relation.entries.filter { it != item.relation }.forEach { r ->
                    DropdownMenuItem(text = { Text("Change to ${r.label.lowercase()}") }, onClick = { menu = false; onChange(r) })
                }
                DropdownMenuItem(
                    text = { Text("Remove relationship") },
                    leadingIcon = { Icon(Icons.Filled.LinkOff, contentDescription = null) },
                    onClick = { menu = false; onRemove() },
                )
            }
        }
    }
}

/** "All unknown", or counts such as "1 complete · 1 open · 3 unknown", plus a mention of notes. */
private fun ordinanceSummary(form: EditorForm, sealings: List<SpouseSealing>): String {
    val choices = OrdinanceKind.personal.map { form.ordinances[it].choice }
    val notes = form.ordinances.notes?.takeIf { it.isNotBlank() }?.let { "Notes" }
    val spouse = when (sealings.size) {
        0 -> null
        1 -> "Spouse sealing ${sealings[0].choice.label.lowercase()}"
        else -> "${sealings.count { it.choice == StatusChoice.COMPLETE }} of ${sealings.size} spouse sealings complete"
    }
    if (choices.all { it == StatusChoice.UNKNOWN }) return listOfNotNull("All unknown", spouse, notes).joinToString(" · ")
    val counts = choices.groupingBy { it }.eachCount().entries.sortedBy { it.key.ordinal }
        .map { (choice, n) -> "$n ${choice.label.lowercase()}" }
    return (counts + listOfNotNull(spouse, notes)).joinToString(" · ")
}

/** The review status buttons: short enough for all three to sit on one line. */
private val ReviewedStatus.buttonLabel: String
    get() = when (this) {
        ReviewedStatus.NOT_REVIEWED -> "Not started"
        ReviewedStatus.IN_PROGRESS -> "In progress"
        ReviewedStatus.REVIEWED -> "Done"
    }

/** "Reviewed 27 Nov 2026 · No more findable": review and flags in one line (and stewardship, when it is shown). */
private fun researchSummary(form: EditorForm): String = listOfNotNull(
    reviewText(form.reviewedStatus, form.lastReviewedOn),
    form.stewardship.label.takeIf { Features.STEWARDSHIP && form.stewardship != StewardshipStatus.UNASSIGNED }?.let { "Stewardship: $it" },
    "Confirmed no children".takeIf { form.confirmedNoChildren },
    "More children to find".takeIf { form.childrenListed == ChildrenListed.MORE && !form.confirmedNoChildren },
    "All children listed".takeIf { form.childrenListed == ChildrenListed.ALL && !form.confirmedNoChildren },
    "Confirmed no spouse".takeIf { form.confirmedNoSpouse },
    "Non-blood relative".takeIf { form.nonBloodRelative },
    "No more findable".takeIf { form.noMoreFindable },
).joinToString(" · ")

/** A labelled group of rows on a quiet card. */
@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp).semantics { heading() },
    )
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
    ) { Column(content = content) }
}

/**
 * A row that opens an editor: label, the values it holds (or what to add), a chevron. It shows when capture is waiting
 * for one of its fields and when a save error belongs to it.
 */
@Composable
private fun SummaryRow(
    title: String,
    summary: String?,
    placeholder: String,
    onClick: () -> Unit,
    summaryLines: Int = 1,
    note: String? = null,
    armedField: CaptureField? = null,
    error: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .clickable(onClickLabel = "Edit ${title.lowercase()}", role = Role.Button, onClick = onClick)
            .then(if (armedField != null) Modifier.border(2.dp, colors.primary, RoundedCornerShape(12.dp)) else Modifier)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
            .testTag("row-$title"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (error != null) colors.error else colors.onSurface)
            Text(
                summary ?: placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = summaryLines,
                overflow = TextOverflow.Ellipsis,
            )
            note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
            armedField?.let {
                Text("Waiting for text → ${it.label}", style = MaterialTheme.typography.bodySmall, color = colors.primary, fontWeight = FontWeight.SemiBold)
            }
            error?.let {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = colors.error, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = colors.error)
                }
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.onSurfaceVariant)
    }
}

/** "14 Jun 1904 · Copenhagen, Denmark" for an event, read with the user's date order. */
@Composable
private fun LifeEventRow(
    title: String,
    date: String,
    place: String?,
    order: DateOrder,
    armed: CaptureField?,
    section: Section,
    error: String? = null,
    onClick: () -> Unit,
) {
    val summary = listOfNotNull(DateText.normalize(date, order), place?.trim()?.ifBlank { null }).joinToString(" · ")
    val placeholder = if (place != null) "Add ${title.lowercase()} date and place" else "Add ${title.lowercase()} date"
    SummaryRow(title, summary.ifBlank { null }, placeholder, onClick, armedField = armed?.takeIf { sectionOf(it) == section }, error = error)
}

/** Full-height editor for one section: Back and Done both return to the form with everything kept. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SectionEditor(
    section: Section,
    capture: CaptureState?,
    error: String?,
    onClose: () -> Unit,
    onSkip: () -> Unit,
    onStop: () -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    topActions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(section.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to the form") } },
                actions = {
                    topActions()
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        // The form scrolls above the keyboard.
        Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState())
                    .testTag("sectionEditor"),
            ) {
                error?.let {
                    Text(
                        it, color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).semantics { liveRegion = LiveRegionMode.Assertive },
                    )
                }
                // Room below the last line lets it scroll clear of the Undo bubble.
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    content()
                    // Directly under the fields. Adding a record has its own Add button; a relationship closes when picked.
                    if (section != Section.ADD_RECORD && section != Section.ADD_RELATIONSHIP) {
                        Button(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sectionDone")) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Done")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IdentityEditor(form: EditorForm, armed: CaptureField?, vm: EditorViewModel) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        // Start from the preferred name: earlier words become the given names, the last the surname. Both stay editable.
        if (form.givenNames.isBlank() && form.surname.isBlank() && form.preferredName.isNotBlank()) {
            val split = Names.split(form.preferredName)
            vm.edit { it.copy(givenNames = split.given.orEmpty(), surname = split.surname.orEmpty()) }
        }
        runCatching { first.requestFocus() }
    }
    OutlinedTextField(
        form.givenNames, { v -> vm.edit { it.copy(givenNames = v) } }, label = { Text("Given names") },
        singleLine = true, modifier = Modifier.fillMaxWidth().focusRequester(first),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
    )
    OutlinedTextField(
        form.surname, { v -> vm.edit { it.copy(surname = v) } }, label = { Text("Surname") },
        singleLine = true, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
    )
    ChipRow("Sex", Sex.entries, form.sex, { it.label }) { v -> vm.edit { it.copy(sex = v) } }
    if (armed == CaptureField.LIVING || armed == CaptureField.SEX) Text("Waiting for text → ${armed.label}", color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun LifeEventEditor(
    dateField: CaptureField,
    dateLabel: String,
    placeField: CaptureField?,
    placeLabel: String?,
    form: EditorForm,
    armed: CaptureField?,
    vm: EditorViewModel,
    date: @Composable (String, CaptureField, DateFocusChain<CaptureField>) -> Unit,
) {
    val chain = rememberDateFocusChain(listOf(dateField))
    date(dateLabel, dateField, chain)
    if (placeField != null && placeLabel != null) {
        val places by vm.places.collectAsStateWithLifecycle()
        PlaceField(placeLabel, placeField, form.get(placeField), places, armed, vm)
    }
}

/**
 * A place field that suggests places already used in the tree as it is typed (the most used ones while it is empty).
 * Tapping a suggestion fills the field; typing on ignores them.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaceField(label: String, field: CaptureField, value: String, library: PlaceLibrary, armed: CaptureField?, vm: EditorViewModel) {
    var focused by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<String?>(null) }
    val suggestions = remember(value, library) { library.suggest(value) }
    val show = focused && suggestions.isNotEmpty() && picked != value
    val bringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(show, suggestions) { if (show) runCatching { bringIntoView.bringIntoView() } }

    Column(Modifier.bringIntoViewRequester(bringIntoView)) {
        CaptureTextField(
            label, value, field, armed, vm::armField,
            capitalization = KeyboardCapitalization.Words,
            modifier = Modifier.onFocusChanged { focused = it.isFocused }.testTag("place-${field.name}"),
        ) { vm.setField(field, it) }
        if (show) {
            Text(
                if (value.isBlank()) "Places already in your tree" else "Suggestions",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
            ) {
                Column {
                    suggestions.forEachIndexed { i, place ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                .clickable(onClickLabel = "Use this place", role = Role.Button) { picked = place.name; vm.setField(field, place.name) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("placeSuggestion-${place.name}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Place, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(highlight(place.name, value), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Text(
                                if (place.uses == 1) "Used once" else "Used ${place.uses}×",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The words of [place] that the typed words begin, in bold. */
private fun highlight(place: String, typed: String) = buildAnnotatedString {
    val words = PlaceLibrary.key(typed).split(' ').filter { it.isNotEmpty() }
    var last = 0
    for (match in Regex("""[\p{L}\p{N}'’-]+""").findAll(place)) {
        append(place.substring(last, match.range.first))
        val key = PlaceLibrary.key(match.value)
        if (words.any { key.startsWith(it) }) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(match.value) } else append(match.value)
        last = match.range.last + 1
    }
    append(place.substring(last))
}

@Composable
private fun OrdinancesEditor(
    form: EditorForm,
    sealings: List<SpouseSealing>,
    childRule: Boolean = false,
    pendingSpouses: Int,
    onStatus: (OrdinanceKind) -> Unit,
    onSealing: (SpouseSealing) -> Unit,
    onNotes: (String) -> Unit,
) {
    if (childRule) {
        Text(
            "Died before age 8: only the sealing to parents is needed, so the others are set to Not applicable.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("childRuleNote"),
        )
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
    ) {
        Column {
            OrdinanceKind.personal.forEachIndexed { index, kind ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .clickable(onClickLabel = "Change ${kind.label} status", role = Role.Button) { onStatus(kind) }
                        .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(kind.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    StatusChip(form.ordinances[kind].choice, compact = true)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    // Sealed to spouse belongs to each marriage, so it is listed per spouse rather than as one status.
    Text("Sealed to spouse", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() })
    if (sealings.isEmpty()) {
        Text(
            if (pendingSpouses > 0) "Not applicable yet: the spouse is linked once both people are saved, then each sealing can be set here."
            else "Not applicable: no spouse. Add one under Family relationships; each marriage keeps its own sealing.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("noSpouseSealing"),
        )
    } else {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
        ) {
            Column {
                sealings.forEachIndexed { i, sealing ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SealingRow(sealing) { onSealing(sealing) }
                }
            }
        }
    }
    OutlinedTextField(
        form.ordinances.notes.orEmpty(), onNotes, label = { Text("Ordinance notes") },
        minLines = 3, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
    )
}

@Composable
private fun NotesEditor(form: EditorForm, armed: CaptureField?, vm: EditorViewModel) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    CaptureTextField(
        "Notes", form.notes, CaptureField.NOTES, armed, vm::armField, singleLine = false, minLines = 8,
        modifier = Modifier.focusRequester(focus),
    ) { vm.setField(CaptureField.NOTES, it) }
}

/** Provider and URL or record ID, shown only while a record is being added. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddRecordEditor(onAdd: (ExternalSite, String) -> Unit) {
    var site by rememberSaveable { mutableStateOf(ExternalSite.OTHER) }
    var value by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Text("Provider", style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ExternalSite.entries.forEach { s ->
            ChoiceChip(s.label, selected = s == site, onClick = { site = s })
        }
    }
    OutlinedTextField(
        value, { value = it }, label = { Text("URL or record ID") }, singleLine = true,
        supportingText = { Text("A pasted URL picks its provider automatically.") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onDone = { if (value.isNotBlank()) onAdd(site, value) }),
        modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("recordValue"),
    )
    Button(onClick = { onAdd(site, value) }, enabled = value.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Add record") }
}

/** A short single choice in a bottom sheet: tap a row to pick it and close. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> ChoiceSheet(title: String, options: List<T>, selected: T, label: (T) -> String, onDismiss: () -> Unit, onPick: (T) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 16.dp).navigationBarsPadding()) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            options.forEach { option ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .selectable(selected = option == selected, role = Role.RadioButton) { onPick(option); onDismiss() }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = option == selected, onClick = null)
                    Spacer(Modifier.width(12.dp))
                    Text(label(option), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

/** Review status, stewardship and the four research flags together in one sheet; each change is kept at once. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResearchSheet(form: EditorForm, vm: EditorViewModel, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 16.dp).navigationBarsPadding(),
        ) {
            // Opening Research means the work has begun: Not started becomes In progress, and children not yet
            // checked become More to find (unless confirmed to have none).
            LaunchedEffect(Unit) {
                vm.edit {
                    it.copy(
                        reviewedStatus = if (it.reviewedStatus == ReviewedStatus.NOT_REVIEWED) ReviewedStatus.IN_PROGRESS else it.reviewedStatus,
                        childrenListed = if (it.childrenListed == ChildrenListed.UNKNOWN && !it.confirmedNoChildren) ChildrenListed.MORE else it.childrenListed,
                    )
                }
            }
            Text("Research", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(vertical = 8.dp))
            Text("Review", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusTile(Icons.Filled.Pending, "In progress", form.reviewedStatus != ReviewedStatus.REVIEWED, "reviewInProgress", Modifier.weight(1f)) {
                    vm.edit { it.copy(reviewedStatus = ReviewedStatus.IN_PROGRESS) }
                }
                StatusTile(Icons.Filled.TaskAlt, "Done", form.reviewedStatus == ReviewedStatus.REVIEWED, "reviewDone", Modifier.weight(1f)) {
                    // Marking a person done records the day, shown as "Reviewed 27 Nov 2026".
                    vm.edit { it.copy(reviewedStatus = ReviewedStatus.REVIEWED, lastReviewedOn = LocalDate.now().toString()) }
                }
            }
            if (ReviewDue.isDue(form.toPerson())) {
                // Living and marked done over a year ago: look again for new marriages, children or a death.
                Row(Modifier.fillMaxWidth().testTag("reviewDue"), verticalAlignment = Alignment.CenterVertically) {
                    Text("Yearly review due: check for new marriages, children or a death.", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.edit { it.copy(lastReviewedOn = LocalDate.now().toString()) } }, modifier = Modifier.testTag("reviewedAgain")) {
                        Text("Checked today")
                    }
                }
            }
            if (Features.STEWARDSHIP) {
                ChipRow("Stewardship", StewardshipStatus.entries, form.stewardship, { it.label }) { v -> vm.edit { it.copy(stewardship = v) } }
            }
            // Whether every child is linked: "More to find" keeps them on the work list even when some are. "None" is
            // Confirmed no children, which also stops children being added.
            Text("Children status", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val none = form.confirmedNoChildren
                StatusTile(Icons.Filled.PersonSearch, "More to find", !none && form.childrenListed != ChildrenListed.ALL, "childrenMore", Modifier.weight(1f)) {
                    vm.edit { it.copy(childrenListed = ChildrenListed.MORE, confirmedNoChildren = false) }
                }
                StatusTile(Icons.Filled.FamilyRestroom, "All listed", !none && form.childrenListed == ChildrenListed.ALL, "childrenAll", Modifier.weight(1f)) {
                    vm.edit { it.copy(childrenListed = ChildrenListed.ALL, confirmedNoChildren = false) }
                }
                StatusTile(Icons.Filled.ChildCare, "None", none, "childrenNone", Modifier.weight(1f), zero = true) {
                    vm.edit { it.copy(childrenListed = ChildrenListed.ALL, confirmedNoChildren = true) }
                }
            }
            SwitchRow("Confirmed no spouse", form.confirmedNoSpouse) { v -> vm.edit { it.copy(confirmedNoSpouse = v) } }
            SwitchRow("Non-blood relative", form.nonBloodRelative) { v -> vm.edit { it.copy(nonBloodRelative = v) } }
            SwitchRow("No more findable", form.noMoreFindable) { v -> vm.edit { it.copy(noMoreFindable = v) } }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp).testTag("researchClose")) { Text("Done") }
        }
    }
}

/**
 * One choice of a Research status as a picture with its word under it; filled when chosen. [zero] adds a 0 beside the
 * picture, as the People filters do for "none".
 */
@Composable
private fun StatusTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, tag: String,
    modifier: Modifier = Modifier, zero: Boolean = false, onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val tint = if (selected) colors.onPrimary else colors.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) colors.primary else Color.Transparent,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outline),
        modifier = modifier.heightIn(min = 72.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .testTag(tag),
    ) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
                if (zero) Text("0", color = tint, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 1.dp))
            }
            Spacer(Modifier.size(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = tint, textAlign = TextAlign.Center, maxLines = 2,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
        }
    }
}

/** A labelled switch for a section's top bar, top right: Living, All complete. */
@Composable
private fun TopSwitch(label: String, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(start = 8.dp, end = 4.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 8.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** A text field with a capture icon; the field glows while it is armed. */
@Composable
fun CaptureTextField(
    label: String,
    value: String,
    field: CaptureField,
    armed: CaptureField?,
    onArm: (CaptureField) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 3,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    error: String? = null,
    imeAction: ImeAction = ImeAction.Default,
    onImeAction: (() -> Unit)? = null,
    /** When set, a tap on the field calls this instead of starting to type (used to go to FamilySearch first). */
    onFirstTap: (() -> Unit)? = null,
    onValueChange: (String) -> Unit,
) {
    val isArmed = armed == field
    Box { OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else minLines,
        isError = error != null,
        keyboardOptions = KeyboardOptions(capitalization = capitalization, imeAction = imeAction),
        keyboardActions = KeyboardActions(onNext = { onImeAction?.invoke() ?: defaultKeyboardAction(ImeAction.Next) }),
        supportingText = when {
            isArmed -> ({ Text("Waiting for text…") })
            error != null -> ({ Text(error) })
            else -> null
        },
        trailingIcon = {
            IconButton(onClick = { onArm(field) }) {
                Icon(
                    Icons.Filled.DocumentScanner,
                    contentDescription = "Capture ${field.label.lowercase()}",
                    tint = if (isArmed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        modifier = modifier.fillMaxWidth().then(
            if (isArmed) Modifier.border(3.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(6.dp)) else Modifier
        ),
    )
        // Over the text, short of the capture icon, so typing waits until FamilySearch has been visited.
        onFirstTap?.let { tap ->
            Box(
                Modifier.matchParentSize().padding(end = 56.dp)
                    .clickable(onClickLabel = "Open FamilySearch", role = Role.Button, onClick = tap)
                    .testTag("openFamilySearch-${field.name}"),
            )
        }
    }
}

/** Exact / About / Other date entry with the capture icon. */
@Composable
private fun DateField(
    label: String,
    value: String,
    field: CaptureField,
    armed: CaptureField?,
    onArm: (CaptureField) -> Unit,
    order: DateOrder,
    chain: DateFocusChain<CaptureField>,
    suggestedYear: Int?,
    onValueChange: (String) -> Unit,
) {
    val isArmed = armed == field
    DateInputField(
        label = label,
        value = value,
        onValueChange = onValueChange,
        order = order,
        chain = chain,
        key = field,
        suggestedYear = suggestedYear,
        highlighted = isArmed,
        supportingOverride = if (isArmed) "Waiting for text…" else null,
        trailingIcon = {
            IconButton(onClick = { onArm(field) }) {
                Icon(
                    Icons.Filled.DocumentScanner,
                    contentDescription = "Capture ${field.label.lowercase()}",
                    tint = if (isArmed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChipRow(label: String, options: List<T>, selected: T, text: (T) -> String, oneLine: Boolean = false, onSelect: (T) -> Unit) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        if (oneLine) {
            // Equal shares of one line, never wrapping.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { option ->
                    ChoiceChip(text(option), selected = option == selected, onClick = { onSelect(option) }, modifier = Modifier.weight(1f))
                }
            }
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { option ->
                    ChoiceChip(text(option), selected = option == selected, onClick = { onSelect(option) })
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}
