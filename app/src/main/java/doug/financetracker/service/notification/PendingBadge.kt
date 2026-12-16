package doug.financetracker.service.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import doug.financetracker.FinanceTrackerApp
import doug.financetracker.MainActivity
import doug.financetracker.R
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

object PendingBadge {
    const val ACTION = "doug.financetracker.PENDING"
    private const val CHANNEL = "pending"
    private const val ID = 314

    fun observe(app: FinanceTrackerApp) {
        val manager = app.getSystemService(NotificationManager::class.java)
        val c = app.container
        combine(c.appSettings.badgeEnabled, c.pendingCount) { enabled, count ->
            if (enabled) count else 0
        }.distinctUntilChanged().onEach { count ->
            if (count == 0 || (Build.VERSION.SDK_INT >= 33 &&
                    app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            ) {
                manager.cancel(ID)
                return@onEach
            }
            manager.createNotificationChannel(NotificationChannel(
                CHANNEL, app.getString(R.string.nav_tab_pending), NotificationManager.IMPORTANCE_LOW
            ).apply { setShowBadge(true) })
            val intent = Intent(app, MainActivity::class.java).setAction(ACTION)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val notification = Notification.Builder(app, CHANNEL)
                .setSmallIcon(R.drawable.ic_home)
                .setContentTitle(app.getString(R.string.badge_title, count))
                .setNumber(count).setOnlyAlertOnce(true).setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_SECRET)
                .setContentIntent(PendingIntent.getActivity(app, ID, intent, PendingIntent.FLAG_IMMUTABLE))
                .build()
            try {
                manager.notify(ID, notification)
            } catch (_: SecurityException) {
                // Permission may have been revoked between the check and posting.
            }
        }.launchIn(CoroutineScope(SupervisorJob() + Dispatchers.IO))
    }
}
