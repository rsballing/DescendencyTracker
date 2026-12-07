package balling.family.descendancytracker

import balling.family.descendancytracker.core.model.StatusChoice
import androidx.compose.ui.test.hasClickAction
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToLog
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import balling.family.descendancytracker.capture.CaptureSession
import balling.family.descendancytracker.capture.ProcessTextActivity
import balling.family.descendancytracker.core.model.ExternalSite
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.ReviewedStatus
import balling.family.descendancytracker.core.model.Sex
import balling.family.descendancytracker.core.model.StewardshipStatus
import balling.family.descendancytracker.data.FamilyRepository
import balling.family.descendancytracker.di.AppEntryPoint
import balling.family.descendancytracker.ui.editor.DraftStore
import balling.family.descendancytracker.ui.editor.PersonRef
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The New person screen in the real app, with no Save button anywhere: entering things out of order and coming back,
 * adding a child while the parent is still a draft, editing a created person without duplicates, capture, every field,
 * and rule errors. Run it on a narrow display (for example `adb shell wm density` set for 360 dp) to check the
 * keyboard layout; screenshots of each step are saved under the app's files/editor-walkthrough folder.
 * People and drafts it creates are deleted afterwards.
 */
@RunWith(AndroidJUnit4::class)
class EditorWorkflowTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val entry = EntryPointAccessors.fromApplication(context, AppEntryPoint::class.java)
    private val repository: FamilyRepository = entry.familyRepository()
    private val session: CaptureSession = entry.captureSession()
    private val drafts: DraftStore = entry.draftStore()
    private val tag = ('A'..'Z').random() + (1..4).map { ('a'..'z').random() }.joinToString("")
    private lateinit var draftsBefore: Set<String>

    private val userPrefs = entry.userPrefs()
    private var familySearchFirst = true

    @Before
    fun setUp() {
        // These tests type straight into the fields; going to FamilySearch first has its own test.
        familySearchFirst = userPrefs.prefs.value.familySearchFirst
        runBlocking { userPrefs.setFamilySearchFirst(false) }
        session.stop()
        draftsBefore = runBlocking { drafts.awaitLoaded() }.drafts.keys
    }

    @After
    fun tearDown() {
        runBlocking { userPrefs.setFamilySearchFirst(familySearchFirst) }
        session.stop()
        (drafts.state.value.drafts.keys - draftsBefore).forEach { drafts.remove(it) }
        runBlocking {
            repository.currentGraph().people.filter { it.preferredName.contains(tag) }.forEach { repository.deletePerson(it.id) }
        }
    }

    private fun name(base: String) = "$base $tag"
    private fun pid() = "Z" + (1..3).map { ('A'..'Z').random() }.joinToString("") + "-" + (1..3).map { ('0'..'9').random() }.joinToString("")

    private fun graph() = runBlocking { repository.currentGraph() }
    private fun peopleTagged() = graph().people.filter { it.preferredName.contains(tag) }

    private fun openNewPerson() {
        rule.onNodeWithTag("addPerson").performClick()
        rule.onNodeWithTag("preferredName").assertIsDisplayed()
    }

    private fun back() = rule.onNodeWithContentDescription("Back").performClick()

    /** Waits for the autosave to write a person matching [match]. */
    private fun saved(timeout: Long = 6_000, match: (Person) -> Boolean): Person {
        rule.waitUntil(timeout) { graph().people.any(match) }
        return graph().people.first(match)
    }

    private fun saved(name: String) = saved { it.preferredName == name }

    private fun row(title: String) = rule.onNodeWithTag("row-$title").performScrollTo()
    private fun field(label: String): SemanticsNodeInteraction =
        rule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("sectionEditor")) and hasText(label, substring = true))

    private fun done() = rule.onNodeWithTag("sectionDone").performScrollTo().performClick()

    private fun relationshipRow(relation: String, name: String) = rule.onNodeWithTag("relationship-$relation-$name")

    private fun isPending(relation: String, name: String) =
        runCatching { relationshipRow(relation, name).assertTextContains("Pending", substring = true) }.isSuccess

    private fun sendText(text: String) {
        val intent = Intent(context, ProcessTextActivity::class.java)
            .setAction(Intent.ACTION_PROCESS_TEXT).setType("text/plain")
            .putExtra(Intent.EXTRA_PROCESS_TEXT, text).putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
        ActivityScenario.launch<ProcessTextActivity>(intent).close()
        rule.waitForIdle()
    }

    private fun screenshot(name: String) {
        rule.waitForIdle()
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val dir = context.getExternalFilesDir("editor-walkthrough")!!
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Bottom of the area the keyboard leaves free, in the compose root's coordinates (dp). */
    private fun freeBottomDp(): Float {
        var bottomPx = 0
        rule.runOnUiThread {
            val view = rule.activity.window.decorView
            val ime = ViewCompat.getRootWindowInsets(view)?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0
            bottomPx = view.height - ime
        }
        return bottomPx / rule.activity.resources.displayMetrics.density
    }

    private fun keyboardUp(): Boolean {
        var up = false
        rule.runOnUiThread { up = ViewCompat.getRootWindowInsets(rule.activity.window.decorView)?.isVisible(WindowInsetsCompat.Type.ime()) == true }
        return up
    }

    private fun addRelationship(relation: String, search: String) {
        rule.onNodeWithTag("addRelationship").performScrollTo().performClick()
        rule.onNodeWithTag("relation-$relation").performClick()
        rule.onNodeWithTag("relationshipSearch").performTextInput(search)
    }

    @Test
    fun openingAndLeavingABlankFormCreatesNothing() {
        val people = graph().people.size
        openNewPerson()
        back()
        rule.onNodeWithTag("addPerson").assertIsDisplayed()
        Thread.sleep(1_000)
        assertEquals(draftsBefore, drafts.state.value.drafts.keys)
        assertEquals(draftsBefore, runBlocking { drafts.readFromDisk() }.drafts.keys)
        assertEquals(people, graph().people.size)
    }

    /** Workflow 1: PID, notes, a relationship and an incomplete date before the name; rotate, leave, come back. */
    @Test
    fun outOfOrderEntryIsKeptThroughRotationAndReturning() {
        val parentName = name("Out Parent")
        val parentId = runBlocking { repository.savePerson(Person(preferredName = parentName, birthDateText = "1860")) }
        val pid = pid()
        val name = name("Out Of Order")

        openNewPerson()
        row("Notes").performClick()
        field("Notes").performTextInput("Notes typed first $tag")
        done()
        rule.onNodeWithTag("pid").performTextInput(pid)
        addRelationship("PARENT", "Out Parent $tag")
        rule.onNodeWithTag("candidate-$parentId").performClick()
        rule.onNodeWithTag("relationshipSearch").assertDoesNotExistSafely()
        row("Birth").performClick()
        rule.onNodeWithText("Other").performClick()
        field("Date").performTextInput("Jun 18")
        done()
        rule.waitUntil(3_000) { isPending("PARENT", parentName) }
        rule.onNodeWithTag("saveStatus").assertTextContains("Draft", substring = true)
        screenshot("01-out-of-order-before-name")

        // Everything is on the device already, before the person has a name, and nothing is in the tree yet.
        rule.waitUntil(3_000) { runBlocking { drafts.readFromDisk() }.drafts.values.any { it.form.fsPid == pid } }
        val disk = runBlocking { drafts.readFromDisk() }
        val draft = disk.drafts.values.first { it.form.fsPid == pid }
        assertEquals("Notes typed first $tag", draft.form.notes)
        assertEquals("Jun 18", draft.form.birthDate)
        assertTrue(disk.relationships.any { it.from == PersonRef.Draft(draft.key) && it.to == PersonRef.Saved(parentId) })
        assertTrue(graph().people.none { it.fsPid == pid })

        // Rotation (activity recreated): same screen, same values.
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("pid").assertTextContains(pid)
        row("Notes").assertTextContains("Notes typed first", substring = true)

        // Leave, then find it again on People.
        back()
        rule.onNodeWithTag("drafts").assertIsDisplayed()
        screenshot("02-resume-draft-on-people")
        rule.onNodeWithTag("resume-${draft.key}").performClick()
        rule.onNodeWithTag("pid").assertTextContains(pid)
        row("Birth").assertTextContains("Jun 18", substring = true)
        assertTrue(isPending("PARENT", parentName))

        // The name last: the person is created and the parent linked, without pressing anything.
        rule.onNodeWithTag("preferredName").performScrollTo().performTextInput(name)
        val person = saved(name)
        assertEquals(pid, person.fsPid)
        assertEquals("Notes typed first $tag", person.notes)
        assertEquals("Jun 18", person.birthDateText)
        rule.waitUntil(6_000) { graph().parentsOf(person.id).any { it.id == parentId } }
        rule.waitUntil(3_000) { !isPending("PARENT", parentName) }
        screenshot("03-out-of-order-created-and-linked")
        assertEquals(1, graph().people.count { it.fsPid == pid })
        // A finished entry is no longer a draft.
        rule.waitUntil(3_000) { drafts.state.value.drafts[draft.key] == null }
    }

    /** Workflow 2: the parent has only a PID when a new child is created from it; both finish without Save. */
    @Test
    fun addAChildWhileTheParentIsStillADraft() {
        val parentPid = pid()
        val childPid = pid()
        val parentName = name("Draft Parent")
        val childName = name("New Child")

        openNewPerson()
        rule.onNodeWithTag("pid").performTextInput(parentPid)
        addRelationship("CHILD", childName)
        screenshot("04-add-relationship-child")
        rule.onNodeWithTag("createRelative").performClick()

        // The child's own editor, named and linked back (pending: its parent is still a draft).
        rule.waitUntil(5_000) { runCatching { rule.onNodeWithText("New child of Unnamed person").assertIsDisplayed() }.isSuccess }
        rule.onNodeWithTag("preferredName").assertTextContains(childName)
        val child = saved(childName)
        rule.onNodeWithTag("pid").performTextInput(childPid)
        rule.waitUntil(3_000) { isPending("PARENT", "Unnamed person") }
        screenshot("05-child-editor-parent-pending")

        // Back returns to the parent with everything kept and the link waiting.
        back()
        rule.onNodeWithTag("pid").assertTextContains(parentPid)
        rule.waitUntil(3_000) { isPending("CHILD", childName) }
        screenshot("06-parent-with-pending-child")
        assertTrue(graph().people.none { it.fsPid == parentPid })

        rule.onNodeWithTag("preferredName").performScrollTo().performTextInput(parentName)
        val parent = saved(parentName)
        rule.waitUntil(6_000) { graph().childrenOf(parent.id).any { it.id == child.id } }
        rule.waitUntil(3_000) { !isPending("CHILD", childName) }
        screenshot("07-parent-saved-child-linked")
        assertEquals(childPid, graph().person(child.id)?.fsPid)
        assertEquals(1, peopleTagged().count { it.preferredName == parentName })
        assertEquals(1, peopleTagged().count { it.preferredName == childName })
        assertTrue(drafts.state.value.relationships.none { it.involves(PersonRef.Saved(child.id)) })
    }

    /** Workflow 3: a created person keeps being updated, through rotation, renaming and reopening: never twice. */
    @Test
    fun createThenKeepEditingWithoutDuplicates() {
        val first = name("Keep Editing")
        val renamed = name("Kept Editing")
        openNewPerson()
        rule.onNodeWithTag("preferredName").performTextInput(first)
        val person = saved(first)
        rule.waitUntil(3_000) { runCatching { rule.onNodeWithTag("saveStatus").assertTextContains("Saved") }.isSuccess }
        screenshot("08-created-saved")

        val pid = pid()
        rule.onNodeWithTag("pid").performTextInput(pid)
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("preferredName").performTextReplacement(renamed)
        saved { it.id == person.id && it.preferredName == renamed && it.fsPid == pid }

        // An edit that breaks a rule: shown, kept in the draft, and the saved record stays as it was.
        row("Birth").performClick()
        rule.onNodeWithText("Other").performClick()
        field("Date").performTextInput("1900")
        done()
        saved { it.id == person.id && it.birthDateText == "1900" }
        row("Death").performClick()
        rule.onNodeWithText("Other").performClick()
        field("Date").performTextInput("bef 1850")
        done()
        rule.waitUntil(4_000) { runCatching { rule.onNodeWithTag("saveError").assertIsDisplayed() }.isSuccess }
        rule.onNodeWithTag("saveError").assertTextContains("Death year cannot be earlier than birth year.", substring = true)
        row("Death").assertTextContains("Death year cannot be earlier", substring = true)
        screenshot("09-invalid-edit-kept")
        Thread.sleep(800)
        assertNull(graph().person(person.id)?.deathDateText)
        rule.onNodeWithText("Show").performClick()
        field("Date").performTextReplacement("1950")
        done()
        saved { it.id == person.id && it.deathDateText == "1950" }
        rule.waitUntil(3_000) { runCatching { rule.onNodeWithTag("saveError").assertIsDisplayed() }.isFailure }

        // Leave and reopen the person: still the one record, edits still saving into it.
        back()
        rule.onNodeWithTag("findPerson").performTextInput(renamed)
        rule.onNodeWithTag("person-${person.id}").performClick()
        rule.onNodeWithContentDescription("Edit").performClick()
        rule.onNodeWithTag("preferredName").assertTextContains(renamed)
        row("Notes").performClick()
        field("Notes").performTextInput("Added after reopening")
        done()
        saved { it.id == person.id && it.notes == "Added after reopening" }
        assertEquals(1, peopleTagged().size)
        assertEquals(1, graph().people.count { it.fsPid == pid })
    }

    @Test
    fun requiredOnlyNeedsNoScrollingAndTheKeyboardCoversNothing() {
        openNewPerson()
        val name = name("Quick Entry")
        rule.onNodeWithTag("preferredName").performClick()
        rule.onNodeWithTag("preferredName").performTextInput(name)
        runCatching { rule.waitUntil(3_000) { keyboardUp() } }
        val person = saved(name)
        screenshot("10-quick-entry-keyboard-open")
        // The name, the PID and Add relationship sit above the keyboard without scrolling.
        val free = freeBottomDp()
        val pidBounds = rule.onNodeWithTag("pid").getBoundsInRoot()
        assertTrue("PID (${pidBounds.bottom}) is under the keyboard ($free)", pidBounds.bottom.value <= free + 1)
        assertFalse(runCatching { rule.onNodeWithText("Save").assertExists() }.isSuccess)
        assertEquals(Sex.UNKNOWN, person.sex)
        assertEquals(false, person.isLiving)
    }

    @Test
    fun captureAPersonThenCorrectWhatItFound() {
        openNewPerson()
        val pid = pid()
        rule.onNodeWithContentDescription("Capture preferred name").performClick()
        val name = name("Mary Ann Capture")
        sendText(name.uppercase())
        sendText("https://www.familysearch.org/tree/person/details/$pid")
        sendText("14 June 1904")
        sendText("Copenhagen, Denmark")
        rule.onNodeWithTag("preferredName").assertTextContains(name)
        rule.onNodeWithTag("pid").assertTextContains(pid)
        // The optional fields capture filled show in their summaries straight away.
        row("Birth").assertTextContains("14 Jun 1904 · Copenhagen, Denmark", substring = true)
        screenshot("11-captured-summaries")
        session.stop()

        row("Birth").performClick()
        field("Copenhagen").performTextReplacement("Odense, Denmark")
        done()
        row("Birth").assertTextContains("14 Jun 1904 · Odense, Denmark", substring = true)

        val person = saved { it.preferredName == name && it.birthPlace == "Odense, Denmark" }
        assertEquals(pid, person.fsPid)
        assertEquals("14 Jun 1904", person.birthDateText)
        rule.waitUntil(5_000) { graph().externalLinksOf(person.id).any { it.site == ExternalSite.FAMILYSEARCH } }
        assertEquals(1, peopleTagged().size)
    }

    @Test
    fun livingAndAllCompleteSitTopRight() {
        openNewPerson()
        val name = name("Top Switch")
        rule.onNodeWithTag("preferredName").performTextInput(name)
        saved(name)
        row("Names, sex and living").performClick()
        rule.onNodeWithTag("livingSwitch").assertIsDisplayed().performClick()
        screenshot("20-identity-living-top-right")
        rule.waitUntil(6_000) { graph().people.any { it.preferredName == name && it.isLiving } }
        done()
        row("Status").performClick()
        rule.onNodeWithTag("allCompleteSwitch").assertIsDisplayed().performClick()
        screenshot("21-ordinances-all-complete")
        rule.waitUntil(6_000) {
            val p = graph().people.first { it.preferredName == name }
            graph().ordinances(p.id).let { o -> OrdinanceKind.personal.all { o[it].choice == StatusChoice.COMPLETE } }
        }
        // Off again: back to how they were.
        rule.onNodeWithTag("allCompleteSwitch").performClick()
        rule.waitUntil(6_000) {
            val p = graph().people.first { it.preferredName == name }
            graph().ordinances(p.id).let { o -> OrdinanceKind.personal.all { o[it].choice == StatusChoice.UNKNOWN } }
        }
    }

    @Test
    fun everyFieldIsReachableAndSaves() {
        openNewPerson()
        val name = name("Every Field")
        val pid = pid()
        rule.onNodeWithTag("preferredName").performTextInput(name)
        rule.onNodeWithTag("pid").performTextInput(pid)
        screenshot("12-main-form")

        row("Names, sex and living").performClick()
        // Filled in from the preferred name; the surname is then corrected.
        field("Given names").assertTextContains("Every Field")
        field("Surname").assertTextContains(tag)
        field("Given names").performTextReplacement("Every")
        field("Surname").performTextReplacement("Field $tag")
        rule.onNodeWithText("Female").performClick()
        done()
        row("Names, sex and living").assertTextContains("Every Field $tag · Female", substring = true)

        row("Birth").performClick()
        rule.onNodeWithText("Other").performClick()
        field("Date").performTextInput("abt 1850")
        field("Birth place").performTextInput("Ribe, Denmark")
        done()

        row("Death").performClick()
        rule.onNodeWithText("About").performClick()
        field("Year").performTextInput("1910")
        field("Death place").performTextInput("Aarhus, Denmark")
        done()
        row("Death").assertTextContains("abt 1910 · Aarhus, Denmark", substring = true)

        row("Status").performClick()
        rule.onNodeWithText("Baptism").performClick()
        rule.onNode(hasContentDescription("Complete")).performClick()
        rule.waitForIdle()
        field("Ordinance notes").performTextInput("Seen on the 1850 record")
        done()
        row("Status").assertTextContains("1 complete · 4 unknown · Notes", substring = true)

        // Review, stewardship and the flags share one Research row and one sheet.
        row("Research").performClick()
        rule.onNodeWithText("Stewardship").assertDoesNotExist()
        // Opening Research starts the review and the search for children: no Not started or Not checked to choose.
        rule.onNodeWithText("Not started").assertDoesNotExist()
        rule.onNodeWithText("Not checked").assertDoesNotExist()
        rule.onNodeWithTag("reviewInProgress").assertIsSelected()
        rule.onNodeWithTag("childrenMore").assertIsSelected()
        val inProgress = rule.onNodeWithTag("reviewInProgress").getBoundsInRoot()
        assertTrue("review pictures on one line", inProgress.top == rule.onNodeWithTag("reviewDone").getBoundsInRoot().top)
        rule.onNodeWithTag("childrenNone").performScrollTo().performClick()
        rule.onNodeWithTag("childrenNone").assertIsSelected()
        rule.onNodeWithTag("childrenMore").assertIsNotSelected()
        listOf("Confirmed no spouse", "Non-blood relative", "No more findable").forEach {
            rule.onNodeWithText(it).performScrollTo().performClick()
        }
        screenshot("22-research-sheet")
        // The sheet has its own Done, bottom right of the sheet.
        rule.onNodeWithTag("researchClose").performScrollTo().performClick()
        row("Research").assertTextContains("Review in progress · Confirmed no children", substring = true)

        rule.onNodeWithText("Add record").performScrollTo().performClick()
        rule.onNodeWithText("Find a Grave").performClick()
        rule.onNodeWithTag("recordValue").performTextInput("123456")
        rule.onNodeWithText("Add record").performClick()
        rule.onNodeWithText("123456").performScrollTo().assertIsDisplayed()

        row("Notes").performClick()
        field("Notes").performTextInput("Found in the parish register.")
        done()
        screenshot("13-main-form-filled")

        val person = saved { it.preferredName == name && it.notes == "Found in the parish register." }
        assertEquals(pid, person.fsPid)
        assertEquals("Every", person.givenNames)
        assertEquals("Field $tag", person.surname)
        assertEquals(Sex.FEMALE, person.sex)
        assertEquals("abt 1850", person.birthDateText)
        assertEquals("Ribe, Denmark", person.birthPlace)
        assertEquals("abt 1910", person.deathDateText)
        assertEquals("Aarhus, Denmark", person.deathPlace)
        assertEquals(ReviewedStatus.IN_PROGRESS, person.reviewedStatus)
        assertEquals(StewardshipStatus.UNASSIGNED, person.stewardshipStatus)
        assertTrue(person.confirmedNoChildren && person.confirmedNoSpouse && person.nonBloodRelative && person.noMoreFindable)
        // "None" is Confirmed no children, and the list counts as complete.
        assertEquals(balling.family.descendancytracker.core.model.ChildrenListed.ALL, person.childrenListed)
        rule.waitUntil(5_000) { graph().externalLinksOf(person.id).any { it.site == ExternalSite.FIND_A_GRAVE && it.value == "123456" } }
        rule.waitUntil(5_000) { graph().ordinances(person.id).notes == "Seen on the 1850 record" }
        assertEquals(OrdinanceStatus.COMPLETE, graph().ordinances(person.id)[OrdinanceKind.BAPTISM].status)
        assertEquals(1, peopleTagged().size)
    }

    @Test
    fun birthPlacesAreSuggestedFromOtherPeople() {
        val place = "Zealandia $tag, Denmark"
        runBlocking {
            repository.savePerson(Person(preferredName = name("Place One"), birthPlace = place))
            repository.savePerson(Person(preferredName = name("Place Two"), birthPlace = place, deathPlace = "Odense $tag, Denmark"))
        }
        val name = name("Place Picker")
        openNewPerson()
        rule.onNodeWithTag("preferredName").performTextInput(name)
        row("Birth").performClick()
        rule.onNodeWithTag("place-BIRTH_PLACE").performClick()
        rule.onNodeWithTag("place-BIRTH_PLACE").performTextInput("zeal")
        rule.onNodeWithTag("placeSuggestion-$place").assertIsDisplayed().assertTextContains("Used 2×", substring = true)
        screenshot("16-place-suggestions")
        rule.onNodeWithTag("placeSuggestion-$place").performClick()
        rule.onNodeWithTag("place-BIRTH_PLACE").assertTextContains(place)
        rule.onNodeWithTag("placeSuggestion-$place").assertDoesNotExistSafely()
        done()
        row("Birth").assertTextContains(place, substring = true)
        saved { it.preferredName == name && it.birthPlace == place }
    }

    @Test
    fun relationshipsCanBeCorrectedAndRemovedWithoutDeletingAnyone() {
        val otherName = name("Other Person")
        val otherId = runBlocking { repository.savePerson(Person(preferredName = otherName, birthDateText = "1880")) }
        val name = name("Fixing Links")
        openNewPerson()
        rule.onNodeWithTag("preferredName").performTextInput(name)
        val person = saved(name)
        addRelationship("PARENT", otherName)
        rule.onNodeWithTag("candidate-$otherId").performClick()
        rule.waitUntil(6_000) { graph().parentsOf(person.id).any { it.id == otherId } }

        // Linking the same person again is refused by the existing rules.
        addRelationship("PARENT", otherName)
        rule.onNodeWithTag("candidate-$otherId").assertDoesNotExistSafely()
        rule.onNodeWithContentDescription("Back to the form").performClick()

        // Correct Parent to Spouse.
        rule.onNodeWithContentDescription("Change or remove parent $otherName").performScrollTo().performClick()
        rule.onNodeWithText("Change to spouse").performClick()
        rule.waitUntil(6_000) { graph().spousesOf(person.id).any { it.id == otherId } && graph().parentsOf(person.id).isEmpty() }
        relationshipRow("SPOUSE", otherName).assertIsDisplayed()
        screenshot("14-relationship-corrected")

        rule.onNodeWithContentDescription("Change or remove spouse $otherName").performScrollTo().performClick()
        rule.onNodeWithText("Remove relationship").performClick()
        rule.waitUntil(6_000) { graph().spousesOf(person.id).isEmpty() }
        assertNotNull(graph().person(otherId))
        assertNotNull(graph().person(person.id))
    }

    private fun SemanticsNodeInteraction.assertDoesNotExistSafely() {
        rule.waitForIdle()
        assertDoesNotExist()
    }
}
