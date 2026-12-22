package id.artago.mobile

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import android.provider.Settings
import java.time.LocalDate
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

const val OPEN_LIMITS = "id.artago.mobile.OPEN_LIMITS"
private const val OLD_CHANNEL = "spending_limits"
private const val POPUP_CHANNEL = "spending_limit_popups"


internal fun Plan.alertTitle(used: Long, hidden: Boolean): String {
    if (hidden) return "Target terlampaui"
    val prefix = if (name == ALL) "" else "$name · "
    return prefix + "Lewat batas " + rupiah(used - amount)
}

class SpendingAlerts(private val app: Artago) {
    private val manager = app.getSystemService(NotificationManager::class.java)
    // Android cannot raise the importance of the quiet channel created in 0.82.
    // Preserve an explicit user choice, including a blocked channel.
    private val channel = manager.getNotificationChannel(OLD_CHANNEL)?.takeIf {
        it.hasUserSetImportance() || it.importance == NotificationManager.IMPORTANCE_NONE
    }?.id ?: POPUP_CHANNEL
    private val sent = app.getSharedPreferences("limit_alerts", Context.MODE_PRIVATE)
    private val revision = MutableStateFlow(0)
    private val allowed = MutableStateFlow(false)
    val enabled = allowed.asStateFlow()

    fun refresh() {
        allowed.value = manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(channel)?.importance != NotificationManager.IMPORTANCE_NONE &&
            (Build.VERSION.SDK_INT < 33 || app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED)
        revision.update { it + 1 }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun start() {
        manager.createNotificationChannel(NotificationChannel(channel, "Target pengeluaran",
            NotificationManager.IMPORTANCE_HIGH))
        if (channel == POPUP_CHANNEL && manager.getNotificationChannel(OLD_CHANNEL) != null) {
            manager.deleteNotificationChannel(OLD_CHANNEL)
        }
        refresh()
        app.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                refresh()
                CashWidget.refresh(app)
            }
        }, IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        })
        val store = app.database.store()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            // Avoid reading transaction history while no spending target is configured.
            store.plans().flatMapLatest { plans ->
                if (plans.isEmpty()) flowOf(plans to emptyList<Entry>())
                else combine(store.entries(), revision) { rows, _ -> plans to rows }
            }.collect { (plans, rows) ->
                if (plans.isEmpty() && sent.all.isEmpty()) return@collect
                val today = LocalDate.now()
                sync(plans, report(rows, 2, today, preset(2, today)))
            }
        }
    }

    private fun sync(plans: List<Plan>, data: ReportData) {
        val over = plans.filter { it.exceeded(data) }.associateBy { "limit-" + it.id }
        for (tag in sent.all.keys - over.keys) {
            manager.cancel(tag, 1)
            sent.edit().remove(tag).apply()
        }
        if (!allowed.value) return
        for ((tag, plan) in over) {
            val used = plan.used(data)
            val period = data.period.from.toString() + "|" + plan.name + "|"
            val hidden = app.options.hidden
            val signature = period + plan.amount + "|" + used + "|" + hidden + "|compact"
            val previous = sent.getString(tag, null)
            if (previous == signature) continue
            // A new limit is a new alert even if the previous limit was already exceeded.
            val update = previous?.startsWith(period + plan.amount + "|") == true
            // Respect a dismissal for subsequent spending under the same limit.
            if (update && manager.activeNotifications.none { it.tag == tag }) continue
            val intent = Intent(app, MainActivity::class.java).setAction(OPEN_LIMITS)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val note = Notification.Builder(app, channel)
                .setSmallIcon(R.drawable.ic_artago)
                .setLargeIcon(android.graphics.drawable.Icon.createWithResource(app, R.drawable.artago_logo))
                .setColor(app.getColor(R.color.artago_blue))
                .setContentTitle(plan.alertTitle(used, hidden))
                .setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(app, 0, intent, PendingIntent.FLAG_IMMUTABLE))
                .setOnlyAlertOnce(update).build()
            try {
                manager.notify(tag, 1, note)
                sent.edit().putString(tag, signature).apply()
            } catch (_: SecurityException) {
                allowed.value = false
            }
        }
    }
}

@Composable
fun AlertPermission(alerts: SpendingAlerts) {
    val enabled by alerts.enabled.collectAsState()
    if (enabled) return
    val context = LocalContext.current
    var settings by remember { mutableStateOf(Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        alerts.refresh()
        settings = true
    }
    Glass {
        Text("Izinkan Artago memberi peringatan saat pengeluaran melebihi target.", color = muted)
        GlassButton({
            if (settings || Build.VERSION.SDK_INT < 33) context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            else request.launch(Manifest.permission.POST_NOTIFICATIONS)
        }) { Text(if (settings) "Buka pengaturan notifikasi" else "Aktifkan notifikasi") }
    }
}
