package id.artago.inspector

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val green = Color(0xFF1F4D3A)
private val paper = Color(0xFFFAFAF7)

class MainActivity : ComponentActivity() {
    private var access by mutableStateOf(false)
    override fun onResume() {
        super.onResume()
        access = getSystemService(NotificationManager::class.java)
            .isNotificationListenerAccessGranted(ComponentName(this, Listener::class.java))
        if (!access) Session.recording.value = false
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = green, surface = paper, background = paper)) {
                Inspector()
            }
        }
    }

    @Composable
    private fun Inspector() {
        val selected by Session.sources.collectAsState()
        val samples by Session.samples.collectAsState()
        val running by Session.recording.collectAsState()
        val connected by Session.connected.collectAsState()
        var picking by remember { mutableStateOf(false) }
        var message by remember { mutableStateOf("") }
        val export = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
            if (uri != null) message = runCatching {
                check(Session.samples.value.isNotEmpty())
                requireNotNull(contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use {
                    it.write(Session.export())
                }
                "Ekspor selesai."
            }.getOrElse { "Ekspor gagal. Coba simpan di folder lokal." }
        }
        if (picking) Sources { picking = false }
        LazyColumn(Modifier.fillMaxSize().background(paper).safeDrawingPadding(),
            contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Text("ARTAGO   /   UJI PERANGKAT", color = green, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                Text("Uji notifikasi", fontSize = 32.sp, fontWeight = FontWeight.Medium)
            }
            item {
                Text("Android memberi akses luas ke notifikasi. Saat uji berjalan, hanya aplikasi pilihan yang diproses. Pilih aplikasi keuangan saja.")
                TextButton(onClick = {
                    runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                        .onFailure { message = "Buka Akses notifikasi di Pengaturan Android." }
                }) { Text(when {
                    !access -> "Buka akses notifikasi"
                    !connected -> "Izin aktif · layanan terputus"
                    else -> "Terhubung · kelola izin"
                }) }
                HorizontalDivider()
            }
            item {
                Text("Sumber terpilih (" + selected.size + ")", fontWeight = FontWeight.Medium)
                selected.forEach { Text(it, fontSize = 13.sp) }
                OutlinedButton(onClick = { picking = true }, enabled = !running) { Text("Pilih aplikasi") }
            }
            item {
                Text("Hanya pola tersamarkan dari notifikasi baru. Sampel hilang saat proses aplikasi berhenti.", fontSize = 14.sp)
                Spacer(Modifier.height(10.dp))
                Button(onClick = {
                    message = ""
                    Session.recording.value = !running
                }, enabled = running || (access && connected && selected.isNotEmpty() && samples.size < 100),
                    modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small) {
                    Text(if (running) "Hentikan uji" else "Mulai uji")
                }
            }
            item {
                Text("Sampel · " + samples.size + " / 100", fontSize = 21.sp)
                if (samples.isEmpty()) Text("Belum ada pola transaksi yang dikenali.")
                else {
                    Text("Periksa isi sebelum ekspor. Berkas memuat nama paket dan pola di bawah.", fontSize = 14.sp)
                    Row {
                        TextButton(enabled = !running, onClick = { export.launch("artago-pola.json") }) { Text("Ekspor JSON") }
                        TextButton(enabled = !running, onClick = { Session.clear(); message = "Sampel dihapus." }) { Text("Hapus semua") }
                    }
                }
                if (message.isNotBlank()) Text(message, color = green)
            }
            items(samples) { sample ->
                HorizontalDivider()
                Text(sample.source, color = green, fontWeight = FontWeight.Medium)
                if (sample.updated) Text("Kunci notifikasi pernah muncul", fontSize = 13.sp)
                sample.fields.forEachIndexed { i, value ->
                    if (value.isNotBlank()) Text(listOf("Judul", "Teks", "Teks panjang")[i] + " · " + value)
                }
            }
        }
    }

    @Composable
    private fun Sources(close: () -> Unit) {
        var query by remember { mutableStateOf("") }
        val selected by Session.sources.collectAsState()
        val apps by produceState(initialValue = emptyList<Pair<String, String>>()) {
            value = withContext(Dispatchers.IO) {
                packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                    .map { it.loadLabel(packageManager).toString() to it.activityInfo.packageName }
                    .filter { it.second != packageName }.distinctBy { it.second }.sortedBy { it.first.lowercase() }
            }
        }
        AlertDialog(onDismissRequest = close, title = { Text("Pilih sumber") },
            confirmButton = { TextButton(onClick = close) { Text("Selesai") } },
            text = {
                Column {
                    OutlinedTextField(query, { query = it }, label = { Text("Cari aplikasi") }, singleLine = true)
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(apps.filter { it.first.contains(query, true) || it.second.contains(query, true) }) { (label, id) ->
                            Row(Modifier.fillMaxWidth().clickable {
                                Session.sources.value = if (id in selected) selected - id else selected + id
                            }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(id in selected, null)
                                Column(Modifier.padding(start = 10.dp)) {
                                    Text(label)
                                    Text(id, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            })
    }
}
