package id.artago.mobile

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import androidx.room.InvalidationTracker
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class CashWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as Artago
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
        val prefs = app.getSharedPreferences("cash_widgets", Context.MODE_PRIVATE)
        when (intent.action) {
            SELECT -> {
                val mode = intent.getIntExtra("period", -1)
                if (mode !in 0..2 || id !in ids(app)) return
                prefs.edit().putInt(id.toString(), mode).apply()
            }
            AppWidgetManager.ACTION_APPWIDGET_DELETED -> {
                prefs.edit().remove(id.toString()).apply()
                return
            }
            AppWidgetManager.ACTION_APPWIDGET_UPDATE,
            AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED,
            AppWidgetManager.ACTION_APPWIDGET_RESTORED -> Unit
            else -> return
        }
        val result = goAsync()
        refresh(app).invokeOnCompletion { result?.finish() }
    }

    companion object {
        private const val SELECT = "id.artago.mobile.WIDGET_PERIOD"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val lock = Mutex()
        private val buttons = listOf(R.id.cash_day, R.id.cash_week, R.id.cash_month)
        private fun ids(app: Context) = AppWidgetManager.getInstance(app)
            .getAppWidgetIds(ComponentName(app, CashWidget::class.java))

        fun observe(app: Artago) {
            app.database.invalidationTracker.addObserver(object : InvalidationTracker.Observer("Entry") {
                override fun onInvalidated(tables: Set<String>) { refresh(app) }
            })
        }

        fun refresh(app: Artago) = scope.launch {
            try {
                lock.withLock {
                    val widgets = ids(app)
                    if (widgets.isEmpty()) return@withLock
                    val manager = AppWidgetManager.getInstance(app)
                    val prefs = app.getSharedPreferences("cash_widgets", Context.MODE_PRIVATE)
                    val zone = ZoneId.systemDefault()
                    val today = LocalDate.now(zone)
                    val totals = mutableMapOf<Int, Pair<Long, Long>>()
                    for (id in widgets) {
                        val mode = prefs.getInt(id.toString(), 0).coerceIn(0, 2)
                        val period = Period(preset(mode, today).from, today)
                        val amounts = if (app.options.hidden) null else totals.getOrPut(mode) {
                            val rows = app.database.store().widgetRows(
                                period.from.atStartOfDay(zone).toInstant().toEpochMilli(),
                                today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
                            rows.sumOf { it.incoming } to rows.sumOf { it.outgoing }
                        }
                        manager.updateAppWidget(id, render(app, id, mode, period,
                            if (app.options.hidden) null else amounts))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("Artago", "Widget refresh failed: " + e.javaClass.simpleName)
            }
        }

        internal fun render(context: Context, id: Int, mode: Int, period: Period,
                            amounts: Pair<Long, Long>?) = RemoteViews(context.packageName, R.layout.cash_widget).apply {
            setTextViewText(R.id.cash_date, period.caption())
            setTextViewText(R.id.cash_in, amounts?.first?.let(::rupiah) ?: "••••••")
            setTextViewText(R.id.cash_out, amounts?.second?.let(::rupiah) ?: "••••••")
            val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            setOnClickPendingIntent(R.id.cash_open, PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
            buttons.forEachIndexed { index, button ->
                val action = Intent(context, CashWidget::class.java).setAction(SELECT)
                    .setIdentifier("$id-$index").putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra("period", index)
                setOnClickPendingIntent(button, PendingIntent.getBroadcast(context, 0, action, PendingIntent.FLAG_IMMUTABLE))
                setInt(button, "setBackgroundResource", if (index == mode) R.drawable.cash_active else 0)
                setTextColor(button, if (index == mode) Color.rgb(7, 33, 49) else Color.rgb(223, 236, 243))
            }
        }
    }
}
