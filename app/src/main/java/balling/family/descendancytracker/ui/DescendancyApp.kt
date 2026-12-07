package balling.family.descendancytracker.ui

import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationBarItemColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import balling.family.descendancytracker.capture.CaptureOutcome
import balling.family.descendancytracker.ui.capture.AskWhereCard
import balling.family.descendancytracker.ui.capture.ReviewCard
import balling.family.descendancytracker.ui.editor.EditorScreen
import balling.family.descendancytracker.ui.lines.LineWorkbenchScreen
import balling.family.descendancytracker.ui.lines.LinesScreen
import balling.family.descendancytracker.ui.people.PeopleScreen
import balling.family.descendancytracker.ui.person.PersonScreen
import balling.family.descendancytracker.ui.person.AddRelativeScreen
import balling.family.descendancytracker.ui.map.FamilyMapScreen
import balling.family.descendancytracker.data.Relation
import balling.family.descendancytracker.ui.queue.WorkQueueScreen
import balling.family.descendancytracker.ui.search.SearchScreen
import balling.family.descendancytracker.ui.settings.AppearanceScreen
import balling.family.descendancytracker.ui.settings.FeedbackScreen
import balling.family.descendancytracker.ui.stats.StatsScreen
import balling.family.descendancytracker.ui.settings.SettingsScreen
import balling.family.descendancytracker.ui.tree.TreeScreen

/** Navigation routes. */
object Routes {
    const val PEOPLE = "people"
    const val QUEUE = "queue"
    const val LINES = "lines"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val APPEARANCE = "appearance"
    const val FEEDBACK = "feedback"
    const val STATS = "stats"
    fun person(id: Long) = "person/$id"
    fun tree(id: Long) = "tree/$id"
    fun line(id: Long) = "line/$id"

    /** The editor: an existing person, a new person, or a new relative of [relativeId]. */
    fun editor(
        personId: Long? = null,
        relation: String? = null,
        relativeId: Long? = null,
        mirror: List<Long> = emptyList(),
        copyChildren: Boolean = false,
        arm: Boolean = false,
        name: String? = null,
        section: String? = null,
    ) = buildString {
        append("editor?personId=${personId ?: -1}&relativeId=${relativeId ?: -1}&copyChildren=$copyChildren&arm=$arm")
        relation?.let { append("&relation=$it") }
        if (mirror.isNotEmpty()) append("&mirror=${mirror.joinToString(",")}")
        name?.trim()?.takeIf { it.isNotEmpty() }?.let { append("&name=${android.net.Uri.encode(it)}") }
        section?.let { append("&section=$it") }
    }

    /** The Family Map, centred on [personId]. Separate from Lines, with its own state. */
    fun familyMap(personId: Long) = "familyMap/$personId"

    /** Add a parent, child or spouse to [personId]. */
    fun addRelative(personId: Long, relation: String) = "addRelative/$personId/$relation"
    const val ADD_RELATIVE_PATTERN = "addRelative/{id}/{relation}"

    /** The editor on an unfinished entry. */
    fun draft(key: String) = editor() + "&draft=$key"

    const val EDITOR_PATTERN =
        "editor?personId={personId}&relativeId={relativeId}&relation={relation}&mirror={mirror}&copyChildren={copyChildren}&arm={arm}&draft={draft}&name={name}&section={section}"
}

/** App-wide actions screens need without each holding the navigation controller. */
class AppActions(
    val nav: NavHostController,
    val message: (String, String?, (() -> Unit)?) -> Unit,
) {
    fun openPerson(id: Long) = nav.navigate(Routes.person(id))
    fun back() = nav.popBackStack()

    /** Straight back to the People list, however many people deep the stack is. */
    fun home() {
        if (!nav.popBackStack(Routes.PEOPLE, inclusive = false)) nav.navigate(Routes.PEOPLE) { popUpTo(0) }
    }
}

val LocalAppActions = staticCompositionLocalOf<AppActions> { error("No AppActions") }

/** True on tablets and unfolded foldables, where lists and the person screen sit side by side. */
val LocalTwoPane = staticCompositionLocalOf { false }

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.PEOPLE, "People", Icons.Filled.People),
    Tab(Routes.QUEUE, "Work Queue", Icons.AutoMirrored.Filled.List),
    Tab(Routes.LINES, "Lines", Icons.Filled.AccountTree),
    Tab(Routes.SEARCH, "Search", Icons.Filled.Search),
)

@Composable
fun DescendancyApp(vm: AppViewModel) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val actions = remember(nav) { AppActions(nav) { text, label, action -> vm.message(text, label, action) } }
    val pendingCapture by vm.pendingCapture.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        vm.messages.collect { msg ->
            // A timed message (the paste Undo bubble) is taken down when its time is up.
            val result = msg.durationMillis?.let { ms ->
                withTimeoutOrNull(ms) { snackbar.showSnackbar(msg.text, msg.actionLabel, duration = SnackbarDuration.Indefinite) }
            } ?: if (msg.durationMillis == null) {
                snackbar.showSnackbar(msg.text, msg.actionLabel, withDismissAction = msg.actionLabel == null, duration = SnackbarDuration.Short)
            } else null
            if (result == SnackbarResult.ActionPerformed) msg.action?.invoke()
        }
    }
    LaunchedEffect(Unit) {
        vm.navigateTo.collect { route ->
            // Already in an editor: that is where the capture is going.
            if (nav.currentDestination?.route != Routes.EDITOR_PATTERN) nav.navigate(route) { launchSingleTop = true }
        }
    }

    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val onTab: (String) -> Unit = { route ->
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .onPreviewKeyEvent { event ->
            // Ctrl+K opens search, like the desktop command palette.
            if (event.type == KeyEventType.KeyDown && event.isCtrlPressed && event.key == Key.K) {
                onTab(Routes.SEARCH); true
            } else false
        }
    ) {
        val wide = maxWidth >= 600.dp
        val twoPane = maxWidth >= 840.dp
        val showNav = currentRoute in tabs.map { it.route }
        CompositionLocalProvider(LocalAppActions provides actions, LocalTwoPane provides twoPane) {
            Row(Modifier.fillMaxSize()) {
                if (wide && showNav) {
                    NavigationRail {
                        tabs.forEach { tab ->
                            NavigationRailItem(
                                colors = NavigationRailItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                ),
                                selected = currentRoute == tab.route,
                                onClick = { onTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
                Scaffold(
                    // Each screen handles its own system-bar insets; this padding covers only the tab bar.
                    contentWindowInsets = WindowInsets(0),
                    snackbarHost = { SnackbarHost(snackbar) },
                    bottomBar = {
                        if (!wide && showNav) {
                            NavigationBar {
                                tabs.forEach { tab ->
                                    NavigationBarItem(
                                        colors = selectedTabColors(),
                                        selected = currentRoute == tab.route,
                                        onClick = { onTab(tab.route) },
                                        icon = { Icon(tab.icon, contentDescription = null) },
                                        label = { Text(tab.label) },
                                    )
                                }
                            }
                        }
                    },
                ) { padding ->
                    Box(Modifier.padding(bottom = padding.calculateBottomPadding()).consumeWindowInsets(padding)) {
                        AppNavHost(nav)
                    }
                }
            }
        }
    }

    pendingCapture?.let { outcome ->
        Dialog(onDismissRequest = vm::dismissPendingCapture) {
            Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp), modifier = Modifier.widthIn(max = 560.dp)) {
                when (outcome) {
                    is CaptureOutcome.Review -> ReviewCard(outcome.plan, onApply = vm::applyReview, onCancel = vm::dismissPendingCapture)
                    is CaptureOutcome.AskWhere -> AskWhereCard(outcome.text, onPick = vm::applyTo, onCancel = vm::dismissPendingCapture)
                    else -> AlertDialog(onDismissRequest = vm::dismissPendingCapture, confirmButton = {}, text = { Text("Nothing to fill") })
                }
            }
        }
    }
}

/** The selected tab gets the theme's strongest colour: a filled pill behind the icon, and its label in the same colour. */
@Composable
fun selectedTabColors(): NavigationBarItemColors = NavigationBarItemDefaults.colors(
    indicatorColor = MaterialTheme.colorScheme.primary,
    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
    selectedTextColor = MaterialTheme.colorScheme.primary,
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun AppNavHost(nav: NavHostController) {
    NavHost(nav, startDestination = Routes.PEOPLE) {
        composable(Routes.PEOPLE) { PeopleScreen() }
        composable(Routes.QUEUE) { WorkQueueScreen() }
        composable(Routes.LINES) { LinesScreen() }
        composable(Routes.SEARCH) { SearchScreen() }
        composable(Routes.SETTINGS) { SettingsScreen() }
        composable(Routes.APPEARANCE) { AppearanceScreen() }
        composable(Routes.FEEDBACK) { FeedbackScreen() }
        composable(Routes.STATS) { StatsScreen() }
        composable("person/{id}", listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            PersonScreen(personId = entry.arguments!!.getLong("id"))
        }
        composable("familyMap/{id}", listOf(navArgument("id") { type = NavType.LongType })) { FamilyMapScreen() }
        composable(Routes.ADD_RELATIVE_PATTERN, listOf(navArgument("id") { type = NavType.LongType }, navArgument("relation") { type = NavType.StringType })) { entry ->
            AddRelativeScreen(entry.arguments!!.getLong("id"), Relation.of(entry.arguments!!.getString("relation")) ?: Relation.CHILD)
        }
        composable("tree/{id}", listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            TreeScreen(personId = entry.arguments!!.getLong("id"))
        }
        composable("line/{id}", listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            LineWorkbenchScreen(ancestorId = entry.arguments!!.getLong("id"))
        }
        composable(
            Routes.EDITOR_PATTERN,
            listOf(
                navArgument("personId") { type = NavType.LongType; defaultValue = -1L },
                navArgument("relativeId") { type = NavType.LongType; defaultValue = -1L },
                navArgument("relation") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("mirror") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("copyChildren") { type = NavType.BoolType; defaultValue = false },
                navArgument("arm") { type = NavType.BoolType; defaultValue = false },
                navArgument("draft") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("name") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("section") { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) { EditorScreen() }
    }
}
