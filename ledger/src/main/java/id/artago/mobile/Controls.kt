package id.artago.mobile

import androidx.compose.foundation.*
import androidx.compose.animation.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.*

val LocalConceal = compositionLocalOf { false }
@Composable fun visibleAmount(value: String) = if (LocalConceal.current) "••••••" else value

@Composable
fun AccountOverview(accounts: List<Account>) {
    val active = accounts.filter { it.active }
    Panel(Modifier.liquid(passive = true, radius = 24), padding = 12.dp, gap = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(ink, androidx.compose.foundation.shape.CircleShape),
                contentAlignment = Alignment.Center) {
                Image(androidx.compose.ui.res.painterResource(R.drawable.artago_logo), null, Modifier.size(26.dp))
            }
            Text("Rekening saya", Modifier.padding(start = 10.dp), fontWeight = FontWeight.Medium, fontSize = 18.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Aktif" to active.size, "Terhubung" to active.count { it.appId != null },
                "Manual" to active.count { it.appId == null }).forEach { (label, count) ->
                Column(Modifier.weight(1f).liquid(passive = true, radius = 16).frost(16, true)
                    .padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, color = muted, fontSize = 12.sp)
                    Text(count.toString(), fontWeight = FontWeight.Medium, fontSize = 19.sp)
                }
            }
        }
    }
    Spacer(Modifier.height(18.dp))
}

@Composable
fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Section(title)
    Spacer(Modifier.height(9.dp))
    Column(Modifier.fillMaxWidth().frost(26).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Smoke { content() }
    }
    Spacer(Modifier.height(18.dp))
}

@Composable
fun SettingRow(icon: ImageVector, title: String, accent: Color, detail: String = "",
               end: @Composable () -> Unit = { Icon(Icons.Outlined.KeyboardArrowRight, null, tint = muted) },
               click: () -> Unit) {
    Row(Modifier.fillMaxWidth().liquid(radius = 24).background(smoke, androidx.compose.foundation.shape.RoundedCornerShape(24.dp)).clickable(interactionSource = null, indication = null, onClick = click)
        .heightIn(min = 56.dp).padding(start = 8.dp, end = 12.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).background(accent, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color(0xFFD9EBE6), modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (detail.isNotBlank()) Text(detail, color = muted, fontSize = 13.sp)
        }
        end()
    }
}


@Composable
fun Preferences(book: Book, accounts: List<Account>) {
    var identity by remember { mutableStateOf(false) }
    var alias by remember { mutableStateOf(book.options.aliases) }
    var stored by remember { mutableStateOf(alias.isNotBlank()) }
    var auto by remember { mutableStateOf(book.options.automatic) }
    fun change(value: Boolean) {
        auto = value
        book.options.automatic = value
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    var showGuide by remember { mutableStateOf(false) }
    SettingsGroup("Keuangan & data") {
        SettingRow(Icons.Outlined.DateRange, "Target pengeluaran", primaryAccent) { book.planning.value = true }
        if (accounts.any { it.active }) {
            SettingRow(Icons.Outlined.CheckCircle, "Cocokkan saldo", Color(0xFF153F3C)) { book.open(Reconcile) }
        }
        SettingRow(Icons.Outlined.Lock, "Cadangan & pemulihan", Color(0xFF173B39)) { book.open(BackupPage) }
        SettingRow(Icons.Outlined.Home, "Tambah widget", primaryAccent, "Arus kas di layar utama") {
            val manager = android.appwidget.AppWidgetManager.getInstance(context)
            showGuide = !runCatching {
                manager.isRequestPinAppWidgetSupported && manager.requestPinAppWidget(
                    android.content.ComponentName(context, CashWidget::class.java), null, null)
            }.getOrDefault(false)
        }
        if (showGuide) Text("Tekan lama area kosong di layar utama, pilih Widget, lalu cari Artago.",
            Modifier.background(smoke, corners).padding(16.dp), color = muted, fontSize = 14.sp)
    }
    SettingsGroup("Pencatatan pintar") {
        SettingRow(Icons.Outlined.Refresh, "Pencatatan otomatis", primaryAccent,
            if (auto) "Simpan pembayaran dan transfer yang cocok" else "Tinjau dulu setiap transaksi", end = { GlassSwitch(auto, ::change) }) { change(!auto) }
        SettingRow(Icons.Outlined.Person, "Pemilik rekening", Color(0xFF153F3C),
            if (stored) "Nama tersimpan" else "Atur nama untuk transfer sendiri") { identity = true }
        AccessPanel(accounts)
    }
    if (identity) ArtagoDialog(onDismissRequest = { identity = false }, title = { Text("Nama pemilik rekening") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Masukkan nama lengkap seperti di notifikasi. Pisahkan variasi dengan tanda titik koma. Data hanya di HP ini.")
                OutlinedTextField(alias, { alias = it.take(240) }, Modifier.liquid(nativeDrag = true), shape = corners, colors = glassFields(), label = { Text("Nama dan variasi") })
                Text("Nama dan tujuan harus cocok dengan satu rekening aktif agar transfer dicatat otomatis.", fontSize = 14.sp)
            }
        }, confirmButton = {
            GlassButton({
                book.options.aliases = alias
                stored = alias.isNotBlank()
                identity = false
            }, enabled = alias.split(';', '\n').all { it.isBlank() || it.trim().length >= 4 }) { Text("Simpan") }
        }, dismissButton = { GlassButton({ alias = book.options.aliases; identity = false }) { Text("Batal") } })
}

object Reconcile

@Composable
fun ReconcileScreen(book: Book, accounts: List<Account>, balances: Map<Long,Long?>) {
    var index by remember { mutableIntStateOf(0) }
    val account = accounts[index.coerceIn(accounts.indices)]
    val balance = balances[account.id]
    var input by remember(account.id) { mutableStateOf(AmountEdit()) }
    val actual = input.digits
    val diff = actual.toLongOrNull()?.let { if (balance == null) null else it - balance }
    Form(book, "Cocokkan saldo") {
        Choice("Rekening", account.name, accounts.map { it.name }) { index = it }
        if (balance == null) Text("Isi saldo awal rekening terlebih dahulu di Pengaturan.")
        else {
            Text("Tercatat " + rupiah(balance))
            Text("Saldo aktual", color = muted)
            AmountInput(input, 34, Modifier.fillMaxWidth(), empty = "Rp—") { input = it }
            if (diff != null) Text(if (diff == 0L) "Sudah sesuai" else "Selisih " + signed(diff), color = primaryAccent)
            Text("Penyesuaian mengubah saldo tanpa menambah pemasukan atau pengeluaran.", color = muted)
            Pad(48.dp) { k ->
                input = input.press(k, allowZero = true)
            }
            Action("Catat penyesuaian", diff != null && diff != 0L && !book.busy) {
                if (diff != null) book.commit(correction(account.id, diff))
            }
        }
    }
}

@Composable
fun CorrectionDetails(book: Book, entry: Entry, name: String) {
    Form(book, "Penyesuaian saldo") {
        Text(name)
        Money(signed(entry.delta(entry.source)), 32)
        Text("Penyesuaian ini hanya memengaruhi saldo. Hapus untuk membatalkan perubahan.")
        var confirm by remember { mutableStateOf(false) }
        GlassButton({ confirm = true }) { Text("Hapus penyesuaian", color = coral) }
        if (confirm) ArtagoDialog(onDismissRequest = { confirm = false },
            title = { Text("Batalkan penyesuaian?") },
            confirmButton = { GlassButton({ book.commit(entry, true) }) { Text("Hapus") } },
            dismissButton = { GlassButton({ confirm = false }) { Text("Batal") } })
    }
}
