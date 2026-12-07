package balling.family.descendancytracker.capture

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import balling.family.descendancytracker.MainActivity
import balling.family.descendancytracker.R
import balling.family.descendancytracker.di.ApplicationScope
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shows the ongoing "Capturing for Mary Ann Jones · next: Birth date" notification while a field
 * is armed, with Undo, Skip and Stop actions. Capture still works when notifications are denied.
 */
@Singleton
class CaptureNotifier @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val session: CaptureSession,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val manager = NotificationManagerCompat.from(context)

    fun start() {
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Capture", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows which field is waiting for text while Capture is armed"
            }
        )
        scope.launch {
            session.state
                .map { s -> s?.takeIf { it.isArmed }?.let { Triple(it.targetLabel, it.armed, it.undo?.message) } }
                .distinctUntilChanged()
                .collect { shown -> if (shown == null) manager.cancel(ID) else post(shown.first, shown.second!!.label, shown.third) }
        }
    }

    private fun post(label: String, next: String, undoMessage: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_CAPTURE, true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_capture)
            .setContentTitle("Capturing for $label")
            .setContentText("Next: $next")
            .setSubText(undoMessage)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(open)
            .setTimeoutAfter(CaptureSession.TIMEOUT_MS)
        if (undoMessage != null) builder.addAction(0, "Undo", action(ACTION_UNDO))
        builder.addAction(0, "Skip", action(ACTION_SKIP))
        builder.addAction(0, "Stop", action(ACTION_STOP))
        try {
            manager.notify(ID, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked between the check and the call; Capture keeps working without it.
        }
    }

    private fun action(name: String) = PendingIntent.getBroadcast(
        context, name.hashCode(),
        Intent(context, CaptureActionReceiver::class.java).setAction(name),
        PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val CHANNEL = "capture"
        const val ID = 1
        const val ACTION_SKIP = "balling.family.descendancytracker.capture.SKIP"
        const val ACTION_STOP = "balling.family.descendancytracker.capture.STOP"
        const val ACTION_UNDO = "balling.family.descendancytracker.capture.UNDO"
    }
}

@AndroidEntryPoint
class CaptureActionReceiver : BroadcastReceiver() {
    @Inject lateinit var session: CaptureSession

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            CaptureNotifier.ACTION_SKIP -> session.skip()
            CaptureNotifier.ACTION_STOP -> session.stop()
            CaptureNotifier.ACTION_UNDO -> session.undo()?.let { Toast.makeText(context, "Undone: $it", Toast.LENGTH_SHORT).show() }
        }
    }
}
