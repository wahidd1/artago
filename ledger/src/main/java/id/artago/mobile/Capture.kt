package id.artago.mobile

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.room.Room
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow


class Artago : Application() {
    val options by lazy { LocalOptions(this) }
    internal val inbox by lazy { NotificationInbox(database.store(), options) }
    val alerts by lazy { SpendingAlerts(this) }

    override fun onCreate() {
        super.onCreate()
        alerts.start()
        CashWidget.observe(this)
    }

    val database by lazy { Room.databaseBuilder(this, Ledger::class.java, "artago.db").build() }
}

object Detect {
    private val skip = Regex("""otp|kode|sandi|\bpin\b|password|verifikasi|verification|passcode|rahasia|login|jangan bagikan|promo|voucher|diskon|penawaran|gratis|belum berhasil|tidak berhasil|ditolak|unsuccessful|gagal|pending|tertunda|diproses|dibatalkan|failed|refund|pengembalian|cashback|permintaan|tagihan jatuh tempo""")
    private val money = Regex("""\b(?:rp\.?|idr)[\s\u00a0]*(\d{1,3}(?:\.\d{3})+|\d+)(?:,00)?(?!\d|[.,]\d)""")
    private val credit = Regex("""\b(menerima|diterima|transfer masuk|uang masuk|received)\b""")
    private val debit = Regex("""\b(pembayaran|bayar|pembelian|paid|didebit)\b""")
    private val transfer = Regex("""\b(transfer|dikirim|mengirim|top ?up|isi ulang)\b""")
    fun parse(fields: List<String>, merchant: Boolean = false): Pair<Kind, Long>? {
        val words = fields.map { it.lowercase().trim() }.distinct().joinToString(" ")
        if (skip.containsMatchIn(words)) return null
        val amount = money.findAll(words).map { it.groupValues[1].replace(".", "") }
            .distinct().singleOrNull()?.toLongOrNull() ?: return null
        if (amount !in 1..999999999999L) return null
        val success = "berhasil" in words || "sukses" in words || "successful" in words
        val kind = when {
            merchant && ("pencairan" in words || "dicairkan" in words || "penarikan" in words) ->
                if (success || "telah dicairkan" in words) Kind.MOVE else return null
            merchant && "qris" in words && (success || credit.containsMatchIn(words)) -> Kind.IN
            merchant && debit.containsMatchIn(words) && credit.containsMatchIn(words) -> Kind.IN
            credit.containsMatchIn(words) && !debit.containsMatchIn(words) -> Kind.IN
            success && transfer.containsMatchIn(words) -> Kind.MOVE
            success && debit.containsMatchIn(words) -> Kind.OUT
            else -> return null
        }
        return kind to amount
    }
}

// Application-owned processing survives a listener rebind. Serialize the active
// snapshot and live posts so an alert cannot be processed twice concurrently.
internal class NotificationInbox(private val store: Store, private val options: LocalOptions) {
    private val lock = Mutex()

    suspend fun receive(sbn: StatusBarNotification, replay: Boolean) = lock.withLock {
        val note = sbn.notification
        if (note.flags and Notification.FLAG_GROUP_SUMMARY != 0) return@withLock
        val pkg = sbn.packageName
        val account = store.linked(pkg) ?: return@withLock
        val time = sbn.postTime
        if (time < options.linkedSince(pkg)) return@withLock
        if (replay && (time < options.listeningSince || time < System.currentTimeMillis() - 86_400_000L)) return@withLock
        if (time > options.last) {
            options.last = time
            Capture.last.value = time
        }
        val extras = note.extras ?: return@withLock
        val fields = listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT)
            .map { extras.getCharSequence(it)?.toString().orEmpty() }
        val aliases = options.aliases
        val candidate = recognize(account, fields, aliases, sbn.key, time) ?: return@withLock
        val target = if (candidate.kind == Kind.MOVE && candidate.own == true && account.type != MERCHANT)
            destination(account.id, fields, aliases, store.allAccounts()) else null
        // A recovered notification always goes to review, even with auto-save enabled.
        store.accept(candidate.copy(destinationId = target), !replay && options.automatic)
    }
}

class Capture : NotificationListenerService() {
    companion object {
        val connected = MutableStateFlow(false)
        val failed = MutableStateFlow(false)
        val last = MutableStateFlow(0L)
        private val worker = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun reconnect(context: Context) {
            val service = ComponentName(context, Capture::class.java)
            if (connected.value) return
            try {
                if (context.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(service)) {
                    requestRebind(service)
                } else {
                    (context.applicationContext as Artago).options.listeningSince = 0L
                }
            } catch (_: SecurityException) {
                failed.value = true
            }
        }
    }

    override fun onListenerConnected() {
        connected.value = true
        failed.value = false
        val app = application as Artago
        if (app.options.listeningSince == 0L) app.options.listeningSince = System.currentTimeMillis()
        // Only use the system snapshot while bound. Never keep a notification history.
        worker.launch {
            try {
                val packages = app.database.store().allAccounts().mapNotNull { it.appId }.toSet()
                if (packages.isEmpty() || !connected.value) return@launch
                for (item in activeNotifications.orEmpty().filter { it.packageName in packages }.sortedBy { it.postTime }) {
                    process(app, item, true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed.value = true
            }
        }
    }
    override fun onListenerDisconnected() {
        connected.value = false
        reconnect(this)
    }
    override fun onDestroy() {
        connected.value = false
        super.onDestroy()
    }
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val app = application as Artago
        worker.launch { process(app, sbn, false) }
    }
    private suspend fun process(app: Artago, sbn: StatusBarNotification, replay: Boolean) {
        try {
            app.inbox.receive(sbn, replay)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed.value = true
        }
    }
}
