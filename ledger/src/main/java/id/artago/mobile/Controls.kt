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
fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(title, Modifier.padding(start = 6.dp, bottom = 8.dp), color = muted, fontWeight = FontWeight.Medium,
        fontSize = 14.sp, letterSpacing = .4.sp)
    Column(Modifier.fillMaxWidth().frost(24), content = content)
    Spacer(Modifier.height(20.dp))
}

@Composable
fun SettingRow(icon: ImageVector, title: String, accent: Color, detail: String = "",
               end: @Composable () -> Unit = { Icon(Icons.Outlined.KeyboardArrowRight, null, tint = muted) },
               click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(interactionSource = null, indication = null, onClick = click)
        .liquid(passive = true)
        .heightIn(min = 62.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).frost(14).background(accent.copy(alpha = .13f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, fontWeight = FontWeight.Medium)
            if (detail.isNotBlank()) Text(detail, color = muted, fontSize = 13.sp)
        }
        end()
    }
}

@Composable
fun SettingDivider() = HorizontalDivider(Modifier.padding(start = 64.dp, end = 16.dp), color = line)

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
        SettingRow(Icons.Outlined.DateRange, "Target pengeluaran", green) { book.planning.value = true }
        if (accounts.any { it.active }) {
            SettingDivider()
            SettingRow(Icons.Outlined.CheckCircle, "Cocokkan saldo", Color(0xFF93DFFF)) { book.open(Reconcile) }
        }
        SettingDivider()
        SettingRow(Icons.Outlined.Lock, "Cadangan & pemulihan", Color(0xFFD0BEFF)) { book.open(BackupPage) }
        SettingDivider()
        SettingRow(Icons.Outlined.Home, "Tambah widget", green, "Arus kas di layar utama") {
            val manager = android.appwidget.AppWidgetManager.getInstance(context)
            showGuide = !runCatching {
                manager.isRequestPinAppWidgetSupported && manager.requestPinAppWidget(
                    android.content.ComponentName(context, CashWidget::class.java), null, null)
            }.getOrDefault(false)
        }
        if (showGuide) Text("Tekan lama area kosong di layar utama, pilih Widget, lalu cari Artago.",
            Modifier.padding(16.dp), color = muted, fontSize = 14.sp)
    }
    SettingsGroup("Pencatatan pintar") {
        SettingRow(Icons.Outlined.Refresh, "Pencatatan otomatis", green,
            if (auto) "Simpan pembayaran dan transfer yang cocok" else "Tinjau dulu setiap transaksi", end = { GlassSwitch(auto, ::change) }) { change(!auto) }
        SettingDivider()
        SettingRow(Icons.Outlined.Person, "Pemilik rekening", Color(0xFF93DFFF),
            if (stored) "Nama tersimpan" else "Atur nama untuk transfer sendiri") { identity = true }
        SettingDivider()
        AccessPanel(accounts)
    }
    if (identity) AlertDialog(modifier = Modifier.frost(28), containerColor = paper.copy(alpha = .94f), onDismissRequest = { identity = false }, title = { Text("Nama pemilik rekening") },
        text = {
            Column {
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
            if (diff != null) Text(if (diff == 0L) "Sudah sesuai" else "Selisih " + signed(diff), color = green)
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
        if (confirm) AlertDialog(modifier = Modifier.frost(28), containerColor = paper.copy(alpha = .94f), onDismissRequest = { confirm = false },
            title = { Text("Batalkan penyesuaian?") },
            confirmButton = { GlassButton({ book.commit(entry, true) }) { Text("Hapus") } },
            dismissButton = { GlassButton({ confirm = false }) { Text("Batal") } })
    }
}
