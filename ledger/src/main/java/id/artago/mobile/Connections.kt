package id.artago.mobile

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.animation.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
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
            GlassButton({ choosing = true }, shape = corners) { Text("Pilih aplikasi") }
            if (id != null) GlassButton({ select(null) }) { Text("Lepaskan") }
        }
        Text("Simpan, lalu aktifkan akses notifikasi Artago di Pengaturan.", fontSize = 13.sp, color = muted)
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
        confirmButton = { GlassButton({ choosing = false }) { Text("Batal") } },
        text = {
            Column {
                Text("Pilih aplikasi keuangan resmi. Satu aplikasi dihubungkan ke satu rekening.", fontSize = 13.sp)
                OutlinedTextField(query, { query = it }, Modifier.liquid(nativeDrag = true), shape = corners, colors = glassFields(), label = { Text("Cari nama atau paket") }, singleLine = true)
                val matches = apps.orEmpty().filter { it.first.contains(query,true) || it.second.contains(query,true) }
                if (matches.isEmpty()) Text(if (apps == null) "Memuat…" else "Aplikasi tidak ditemukan.")
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(matches) { (label, pkg) ->
                        Column(Modifier.fillMaxWidth().liquid(pkg !in taken).clickable(interactionSource = null, indication = null, enabled = pkg !in taken) {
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
    var expanded by remember { mutableStateOf(false) }
    val status = when {
        failed -> "Ada notifikasi gagal diproses"
        !granted -> "Izin belum aktif"
        !connected -> "Layanan belum terhubung"
        else -> "Terhubung · $count aplikasi aktif"
    }
    SettingRow(Icons.Outlined.Notifications, "Akses notifikasi", if (granted && connected && !failed) green else coral,
        status, end = {
            val rotation = androidx.compose.animation.core.animateFloatAsState(if (expanded) 180f else 0f,
                androidx.compose.animation.core.spring(.55f, 450f), label = "details")
            Icon(Icons.Outlined.KeyboardArrowDown, null, Modifier.graphicsLayer { rotationZ = rotation.value }, tint = muted)
        }) { expanded = !expanded }
    AnimatedVisibility(expanded) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (last > 0) {
                val d = Instant.ofEpochMilli(last).atZone(ZoneId.systemDefault())
                Text("Terakhir " + d.format(dateFmt) + " · " + d.format(clockFmt), color = muted, fontSize = 13.sp)
            }
            Text("Android memberi akses luas. Artago hanya memeriksa aplikasi pilihan di latar belakang. Saat tersambung kembali, notifikasi yang masih aktif hingga 24 jam bisa masuk tinjauan.", fontSize = 14.sp)
            if (granted && !connected) GlassButton({ Capture.reconnect(context) }) { Text("Sambungkan ulang") }
            GlassButton({
                val opened = android.os.Build.VERSION.SDK_INT >= 30 && runCatching {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, service.flattenToString()))
                }.isSuccess
                fallback = !opened && runCatching {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }.isFailure
            }) { Text(if (granted) "Kelola izin Artago" else "Aktifkan akses Artago") }
            if (fallback) Text("Cari Akses notifikasi di pengaturan HP, lalu pilih Artago.")
        }
    }
}

@Composable
fun ReviewActions(book: Book, s: Suggestion, pending: List<Suggestion>, names: Map<Long,String>, rows: List<Entry>, active: List<Account>) {
    val merchants = active.filter { it.type == MERCHANT }
    var discard by remember { mutableStateOf<Suggestion?>(null) }
    val paired = s.partnerIn(pending, active)
    val match = rows.firstOrNull { s.matchesTransfer(it) }
    val merchant = merchants.any { it.id == s.account }
    val time = Instant.ofEpochMilli(s.time).atZone(ZoneId.systemDefault())
    val duplicate = rows.any { it.amount == s.amount && kotlin.math.abs(it.time - s.time) <= 3600000 &&
        (it.source == s.account || it.target == s.account) }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(s.appId + " · " + time.format(dateFmt) + " " + time.format(clockFmt), fontSize = 13.sp)
        s.reason?.let { Text(it, color = if (s.own == true) green else muted) }
        s.merchantKey?.let { Text(it + " · " + s.category.orEmpty()) }
        if (paired != null && match == null) {
            val sent = if (s.kind == Kind.MOVE) s else paired
            val received = if (s.kind == Kind.IN) s else paired
            Text("Kemungkinan satu transfer · " + names[sent.account] + " → " + names[received.account])
            GlassButton({
                book.open(sent.draft().copy(target = received.account, note = "Transfer internal"), received, sent)
            }, shape = corners) { Text("Tinjau sebagai satu transfer") }
        }
        if (match != null) {
            Text("Cek transfer " + names[match.source] + " → " + names[match.target] + " · " +
                visibleAmount(rupiah(match.amount)) + " · " + match.local().format(dateFmt) + " " + match.local().format(clockFmt),
                color = MaterialTheme.colorScheme.error)
            Text("Jika itu transfer yang sama, buang saran ini agar tidak tercatat dua kali.")
        } else if (duplicate) Text("Ada catatan serupa. Buang saran jika sudah tercatat.", color = MaterialTheme.colorScheme.error)
        if (s.kind == Kind.IN && !merchant && s.own != true) {
            val candidates = merchants
            var choosing by remember { mutableStateOf(false) }
            if (candidates.isNotEmpty()) GlassButton({ choosing = !choosing }) { Text("Transfer dari rekening sendiri") }
            if (choosing) candidates.forEach { account ->
                GlassButton({ book.open(payout(account.id, s).copy(note = if (account.type == MERCHANT) "Pencairan usaha" else "Transfer internal"), s) }, shape = corners) {
                    Text((if (account.type == MERCHANT) "Pencairan dari " else "Transfer dari ") + account.name)
                }
            }
        }
        if (merchant && s.kind == Kind.IN) Text("Periksa nilai bruto dan biaya layanan sebelum menyimpan.")
        if (s.kind != Kind.MOVE && s.own != true && !merchant && !duplicate && paired == null &&
            match == null && active.any { it.id == s.account } && s.draft().valid()) {
            Action("Konfirmasi " + if (s.kind == Kind.IN) "pemasukan" else "pengeluaran", !book.busy) {
                book.commit(ReviewBatch(listOf(s), discard = false))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassButton({
                book.open(s.draft().copy(
                    category = if (merchant && s.kind == Kind.IN) QRIS else s.category.orEmpty(),
                    note = if (merchant && s.kind == Kind.MOVE) "Pencairan usaha" else s.merchantKey.orEmpty(),
                    time = s.time, origin = s.appId), s)
            }, primary = true) { Text(if (s.own == true) "Ubah detail" else "Tinjau") }
            GlassButton({ discard = s }) { Text("Buang") }
        }

        if (book.error.isNotBlank()) Text(book.error)
    }
    discard?.let { item ->
        AlertDialog(modifier = Modifier.frost(28), containerColor = paper.copy(alpha = .94f), onDismissRequest = { discard = null },
            title = { Text("Buang saran " + visibleAmount(rupiah(item.amount)) + "?") },
            text = { Text("Catatan yang sudah disimpan tidak berubah.") },
            confirmButton = { GlassButton({ discard = null; book.commit(item) }) { Text("Buang") } },
            dismissButton = { GlassButton({ discard = null }) { Text("Batal") } })
    }
}
