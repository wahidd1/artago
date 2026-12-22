package id.artago.mobile

import android.app.Application
import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.room.Room
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow


class Artago : Application() {
    val options by lazy { LocalOptions(this) }
    val alerts by lazy { SpendingAlerts(this) }

    override fun onCreate() {
        super.onCreate()
        alerts.start()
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

class Capture : NotificationListenerService() {
    companion object {
        val connected = MutableStateFlow(false)
        val failed = MutableStateFlow(false)
        val last = MutableStateFlow(0L)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    override fun onListenerConnected() { connected.value = true }
    override fun onListenerDisconnected() {
        connected.value = false
        requestRebind(ComponentName(this, Capture::class.java))
    }
    override fun onDestroy() {
        connected.value = false
        scope.cancel()
        super.onDestroy()
    }
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        scope.launch {
            try {
                val store = (application as Artago).database.store()
                val account = store.linked(sbn.packageName) ?: return@launch
                val extras = sbn.notification.extras
                val fields = listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT)
                    .map { extras.getCharSequence(it)?.toString().orEmpty() }
                val options = (application as Artago).options
                options.last = sbn.postTime
                last.value = sbn.postTime
                val candidate = recognize(account, fields, options.aliases, sbn.key, sbn.postTime) ?: return@launch
                val target = if (candidate.kind == Kind.MOVE && candidate.own == true && account.type != MERCHANT)
                    destination(account.id, fields, options.aliases, store.allAccounts()) else null
                store.accept(candidate.copy(destinationId = target), options.automatic)
                failed.value = false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed.value = true
            }
        }
    }
}
