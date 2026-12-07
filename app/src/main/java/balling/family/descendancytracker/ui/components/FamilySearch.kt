package balling.family.descendancytracker.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import balling.family.descendancytracker.core.rules.Pids

/** The FamilySearch Tree app. */
const val FAMILYSEARCH_PACKAGE = "org.familysearch.mobile"

/** The last FamilySearch address asked for, for tests. */
@Volatile
var lastFamilySearchUrl: String? = null

/**
 * Opens FamilySearch: the person with [pid] when there is one, else the app's start. The FamilySearch app is used
 * when it is installed; otherwise the web site opens in the browser.
 */
fun openFamilySearch(context: Context, pid: String? = null) {
    fun start(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
    val url = pid?.trim()?.takeIf { it.isNotEmpty() }?.let(Pids::familySearchUrl)
    lastFamilySearchUrl = url
    if (url != null) {
        if (start(Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(FAMILYSEARCH_PACKAGE))) return
    }
    context.packageManager.getLaunchIntentForPackage(FAMILYSEARCH_PACKAGE)?.let { if (start(it)) return }
    start(Intent(Intent.ACTION_VIEW, Uri.parse(url ?: "https://www.familysearch.org/tree/")))
}
