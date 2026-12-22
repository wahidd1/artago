package id.artago.mobile

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import java.time.*

@Composable
fun LinkPicker(id: String?, taken: List<String>, select: (String?) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    Column {
        Text("Aplikasi sumber", fontWeight = FontWeight.Medium)
        Text(id ?: "Manual · belum terhubung", color = muted)
        Row {
            OutlinedButton({ choosing = true }, shape = corners) { Text("Pilih aplikasi") }
            if (id != null) TextButton({ select(null) }) { Text("Lepaskan") }
        }
        Text("Simpan, lalu aktifkan akses notifikasi ARTAGO di Pengaturan.", fontSize = 13.sp, color = muted)
    }
    if (!choosing) return
    var query by remember { mutableStateOf("") }
    val apps by produceState<List<Pair<String,String>>?>(null) {
        value = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
                .filter { it.second != ctx.packageName && it.second != "id.artago.inspector" }
                .distinctBy { it.second }.sortedBy { it.first.lowercase() }
        }
    }
    AlertDialog(modifier = Modifier.frost(28), containerColor = paper.copy(alpha = .94f), onDismissRequest = { choosing = false }, title = { Text("Pilih aplikasi sumber") },
        confirmButton = { TextButton({ choosing = false }) { Text("Batal") } },
        text = {
            Column {
                Text("Pilih aplikasi keuangan resmi. Satu aplikasi dihubungkan ke satu rekening.", fontSize = 13.sp)
                OutlinedTextField(query, { query = it }, label = { Text("Cari nama atau paket") }, singleLine = true)
                val matches = apps.orEmpty().filter { it.first.contains(query,true) || it.second.contains(query,true) }
                if (matches.isEmpty()) Text(if (apps == null) "Memuat…" else "Aplikasi tidak ditemukan.")
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(matches) { (label, pkg) ->
                        Column(Modifier.fillMaxWidth().clickable(enabled = pkg !in taken) {
                            select(pkg)
                            choosing = false
                        }.padding(vertical = 12.dp)) {
                            Text(label, color = if (pkg in taken) muted else green, fontWeight = FontWeight.Medium)
                            Text(pkg, fontSize = 12.sp)
                            if (pkg in taken) Text("Sudah terhubung ke rekening lain", fontSize = 12.sp)
                        }
                        HorizontalDivider(color = line)
                    }
                }
            }
        })
}

@Composable
fun AccessPanel(accounts: List<Account>) {
    val context = LocalContext.current
    val service = remember { ComponentName(context, Capture::class.java) }
    val connected by Capture.connected.collectAsState()
    val failed by Capture.failed.collectAsState()
    val seen by Capture.last.collectAsState()
    val last = seen.takeIf { it > 0 } ?: (context.applicationContext as Artago).options.last
    val granted by produceState(false) {
        val manager = context.getSystemService(NotificationManager::class.java)
        while (true) {
            value = manager.isNotificationListenerAccessGranted(service)
            delay(1500)
        }
    }
    val count = accounts.count { it.active && it.appId != null }
    var fallback by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().frost().padding(16.dp)) {
        Text("Akses notifikasi", fontWeight = FontWeight.Medium, fontSize = 18.sp)
        Text(when {
            !granted -> "Izin belum aktif"
            !connected -> "Layanan belum terhubung"
            else -> "Terhubung · $count aplikasi aktif"
        }, color = green)
        if (last > 0) {
            val d = Instant.ofEpochMilli(last).atZone(ZoneId.systemDefault())
            Text("Notifikasi terakhir · " + d.format(dateFmt) + " " + d.format(clockFmt), color = muted)
        } else Text("Belum ada notifikasi sejak pembaruan.", color = muted)
        Text("Android memberi akses luas. ARTAGO hanya memeriksa isi notifikasi baru dari aplikasi pilihan.", fontSize = 14.sp)
        if (failed) Text("Ada notifikasi yang gagal diproses.", color = MaterialTheme.colorScheme.error)
        TextButton({
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, service.flattenToString())
            if (android.os.Build.VERSION.SDK_INT < 30 || runCatching { context.startActivity(intent) }.isFailure) {
                fallback = runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }.isFailure
            }
        }) { Text(if (granted) "Kelola izin ARTAGO" else "Aktifkan akses ARTAGO") }
        if (fallback) Text("Cari Akses notifikasi di pengaturan HP, lalu pilih ARTAGO.")
    }
}

@Composable
fun Inbox(book: Book, pending: List<Suggestion>, names: Map<Long,String>, rows: List<Entry>, merchants: List<Account>, active: List<Account>) {
    var discard by remember { mutableStateOf<Suggestion?>(null) }
    var index by remember(pending.size) { mutableIntStateOf(0) }
    val s = pending[index.coerceIn(pending.indices)]
    val paired = s.pairWith(pending)?.takeIf { p -> active.any { it.id == p.account } && active.any { it.id == s.account } }
    val match = rows.firstOrNull { s.matchesTransfer(it) }
    val merchant = merchants.any { it.id == s.account }
    val time = Instant.ofEpochMilli(s.time).atZone(ZoneId.systemDefault())
    val duplicate = rows.any { it.amount == s.amount && kotlin.math.abs(it.time - s.time) <= 3600000 &&
        (it.source == s.account || it.target == s.account) }
    Column(Modifier.fillMaxWidth().frost().padding(14.dp)) {
        Text("Perlu ditinjau · " + pending.size, fontWeight = FontWeight.Medium)
        Text(names[s.account].orEmpty() + " · " + s.kind.label + " · " + visibleAmount(rupiah(s.amount)), color = green)
        Text(s.appId + " · " + time.format(dateFmt) + " " + time.format(clockFmt), fontSize = 13.sp)
        s.reason?.let { Text(it, color = if (s.own == true) green else muted) }
        s.merchantKey?.let { Text(it + " · " + s.category.orEmpty()) }
        if (paired != null && match == null) {
            val sent = if (s.kind == Kind.MOVE) s else paired
            val received = if (s.kind == Kind.IN) s else paired
            Text("Kemungkinan satu transfer · " + names[sent.account] + " → " + names[received.account])
            OutlinedButton({
                book.open(sent.draft().copy(target = received.account, note = "Transfer internal"), received, sent)
            }, shape = corners) { Text("Tinjau sebagai satu transfer") }
        }
        if (match != null) {
            Text("Cek transfer " + names[match.source] + " → " + names[match.target] + " · " +
                visibleAmount(rupiah(match.amount)) + " · " + match.local().format(dateFmt) + " " + match.local().format(clockFmt),
                color = MaterialTheme.colorScheme.error)
            Text("Jika itu pencairan yang sama, buang saran ini agar tidak tercatat dua kali.")
        } else if (duplicate) Text("Ada catatan serupa. Buang saran jika sudah tercatat.", color = MaterialTheme.colorScheme.error)
        if (s.kind == Kind.IN && !merchant) {
            val candidates = if (s.own == true) active.filter { it.id != s.account } else merchants
            candidates.forEach { account ->
                OutlinedButton({ book.open(payout(account.id, s).copy(note = if (account.type == MERCHANT) "Pencairan usaha" else "Transfer internal"), s) }, shape = corners) {
                    Text((if (account.type == MERCHANT) "Pencairan dari " else "Transfer dari ") + account.name)
                }
            }
        }
        if (merchant && s.kind == Kind.IN) Text("Periksa nilai bruto dan biaya layanan sebelum menyimpan.")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button({
                book.open(s.draft().copy(
                    category = if (merchant && s.kind == Kind.IN) QRIS else s.category.orEmpty(),
                    note = if (merchant && s.kind == Kind.MOVE) "Pencairan usaha" else s.merchantKey.orEmpty(),
                    time = s.time, origin = s.appId), s)
            }, shape = corners) { Text("Tinjau") }
            TextButton({ discard = s }) { Text("Buang") }
        }
        if (pending.size > 1) TextButton({ index = (index + 1) % pending.size }) { Text("Berikutnya") }
        if (book.error.isNotBlank()) Text(book.error)
    }
    discard?.let { item ->
        AlertDialog(modifier = Modifier.frost(28), containerColor = paper.copy(alpha = .94f), onDismissRequest = { discard = null },
            title = { Text("Buang saran " + visibleAmount(rupiah(item.amount)) + "?") },
            text = { Text("Catatan yang sudah disimpan tidak berubah.") },
            confirmButton = { TextButton({ discard = null; book.commit(item) }) { Text("Buang") } },
            dismissButton = { TextButton({ discard = null }) { Text("Batal") } })
    }
}
