package id.artago.mobile

import android.app.Application
import android.database.sqlite.SQLiteConstraintException
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.combine

val green = Color(0xFF1F4D3A)
val paper = Color(0xFFFAFAF7)
val muted = Color(0xFF6F6E68)
val line = Color(0xFFE5E3DC)
val tint = Color(0xFFF3F1EB)
val corners = RoundedCornerShape(8.dp)
val dateFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", indonesia)
val clockFmt = DateTimeFormatter.ofPattern("HH.mm")
val periods = listOf("Hari ini", "Minggu ini", "Bulan ini", "Pilih tanggal")
val categories = listOf("Makan", "Transportasi", "Belanja", "Tagihan", QRIS, "Gaji", "Lainnya")

class Book(app: Application) : AndroidViewModel(app) {
    private val db = (app as Artago).database
    private val store = db.store()
    val pending = store.pending()
    var reviewing: Suggestion? = null
    val data = combine(store.accounts(), store.entries()) { a, e -> a to e }
    var edit by mutableStateOf<Any?>(null)
    var busy by mutableStateOf(false)
    var error by mutableStateOf("")
    fun open(value: Any?, suggestion: Suggestion? = null) {
        error = ""
        reviewing = suggestion
        edit = value
    }
    fun commit(value: Any, remove: Boolean = false) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                when (value) {
                    is Account -> store.save(value)
                    is Entry -> if (remove) store.delete(value) else {
                        require(value.valid())
                        val token = reviewing?.token
                        if (token != null) store.resolve(token, value) else store.save(value)
                    }
                    is Suggestion -> store.resolve(value.token, null)
                }
                open(null)
            } catch (e: SQLiteConstraintException) {
                error = "Periksa nama sumber dana dan rekening tujuan."
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                error = "Perubahan gagal disimpan. Periksa data dan ruang penyimpanan."
            } finally { busy = false }
        }
    }
}

class MainActivity : ComponentActivity() {
    private val book by viewModels<Book>()
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setContent {
            val font = FontFamily(Font(R.font.plex_regular), Font(R.font.plex_medium, FontWeight.Medium))
            MaterialTheme(colorScheme = lightColorScheme(primary = green, background = paper,
                surface = paper, onSurface = Color(0xFF1A1A17), onBackground = Color(0xFF1A1A17),
                primaryContainer = Color(0xFFE2EFE8), outline = Color(0xFFD4D1C7))) {
                Surface(Modifier.fillMaxSize()) {
                    ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = font, fontSize = 15.sp,
                        fontFeatureSettings = "tnum")) {
                        val data by book.data.collectAsState(null)
                        data?.let { Dashboard(book, it.first, it.second) }
                    }
                }
            }
        }
    }
}

@Composable
fun Action(text: String, enabled: Boolean = true, click: () -> Unit) {
    Button(click, Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled, shape = corners) {
        Text(text, fontSize = 16.sp)
    }
}

@Composable
fun Dashboard(book: Book, accounts: List<Account>, rows: List<Entry>) {
    var tab by remember { mutableIntStateOf(0) }
    var mode by remember { mutableIntStateOf(0) }
    var custom by remember { mutableStateOf(preset(0, LocalDate.now())) }
    var picking by remember { mutableStateOf(false) }
    var source by remember { mutableStateOf<Account?>(null) }
    var category by remember { mutableStateOf("") }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) { while (true) { today = LocalDate.now(); delay(15000) } }
    val period = if (mode == 3) custom else preset(mode, today)
    val names = accounts.associate { it.id to it.name }
    val active = accounts.filter { it.active }
    val filtered = period.select(rows).filter {
        tab == 0 || ((source == null || it.source == source?.id || it.target == source?.id) &&
            (category.isEmpty() || it.category == category))
    }
    val tabs = listOf("Beranda", "Transaksi", "Pengaturan")
    val icons = listOf(Icons.Outlined.Home, Icons.Outlined.List, Icons.Outlined.Settings)
    val editing = book.edit
    val pending by book.pending.collectAsState(emptyList())
    BackHandler(editing != null || tab != 0) {
        if (editing != null) { if (!book.busy) book.open(null) } else tab = 0
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        if (editing is Account) AccountForm(book, editing, accounts)
        else if (editing is Entry) EntryForm(book, editing, accounts)
        else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
                if (tab == 2) {
                    item {
                        Text("Pengaturan", fontSize = 28.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(28.dp))
                        AccessPanel(accounts)
                        Spacer(Modifier.height(22.dp))
                        Text("Sumber dana", fontSize = 18.sp, fontWeight = FontWeight.Medium)
                        Text("Ketuk rekening untuk memilih aplikasi sumber.", color = muted)
                    }
                    items(accounts, key = { it.id }) { a ->
                        val balance = a.opening?.plus(rows.sumOf { it.delta(a.id) })
                        Row(Modifier.fillMaxWidth().clickable { book.open(a) }.padding(vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(a.name, fontWeight = FontWeight.Medium)
                                Text(if (a.active) a.type + " · " + (a.appId ?: "Manual") else "Nonaktif", color = muted, fontSize = 13.sp)
                            }
                            Text(balance?.let(::rupiah) ?: "Saldo belum diisi", color = green)
                        }
                        HorizontalDivider(color = line)
                    }
                    item {
                        Spacer(Modifier.height(18.dp))
                        Action("+  Tambah sumber dana") { book.open(Account(name = "", type = "Bank", opening = null)) }
                        Spacer(Modifier.height(28.dp))
                        Text("ARTAGO 0.4  ·  Manual dan notifikasi", color = muted)
                        Text("Data hanya di HP ini. Menghapus aplikasi juga menghapus semua catatan.", color = muted)
                    }
                } else {
                    item {
                        if (tab == 1) Text("Transaksi", fontSize = 28.sp, fontWeight = FontWeight.Medium)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton({ picking = true }, shape = corners) {
                                Text(if (mode == 3) "Rentang tanggal" else periods[mode])
                                Icon(Icons.Outlined.ArrowDropDown, null)
                            }
                            Spacer(Modifier.weight(1f))
                            Text("ARTAGO", letterSpacing = 2.sp, color = green, fontWeight = FontWeight.Medium)
                        }
                        Text(period.from.format(dateFmt) + if (period.to != period.from) " – " + period.to.format(dateFmt) else "", color = muted)
                        Spacer(Modifier.height(20.dp))
                        if (tab == 0) {
                            val income = rupiah(filtered.sumOf { it.incoming })
                            val expense = rupiah(filtered.sumOf { it.outgoing })
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                if (maxWidth.value < maxOf(income.length, expense.length) * 30 * LocalDensity.current.fontScale) {
                                    Column { Total("Pemasukan", income, green); Total("Pengeluaran", expense, Color.Black) }
                                } else Row {
                                    Column(Modifier.weight(1f)) { Total("Pemasukan", income, green) }
                                    Column(Modifier.weight(1f)) { Total("Pengeluaran", expense, Color.Black) }
                                }
                            }
                            Spacer(Modifier.height(26.dp))
                            if (active.none { it.appId != null } && active.isNotEmpty()) {
                                OutlinedButton({ tab = 2 }, shape = corners) { Text("Hubungkan aplikasi keuangan") }
                            }
                            if (pending.isNotEmpty()) {
                                Inbox(book, pending, names, rows, active.filter { it.type == MERCHANT })
                                Spacer(Modifier.height(16.dp))
                            }
                            val sales = filtered.filter { it.kind == Kind.IN && it.category == QRIS }
                            if (sales.isNotEmpty()) {
                                val gross = sales.sumOf { it.amount }
                                val fees = sales.sumOf { it.fee }
                                Text("Penjualan QRIS · " + sales.size, fontWeight = FontWeight.Medium)
                                Text("Bruto " + rupiah(gross) + "  ·  Biaya " + rupiah(fees), color = muted)
                                Text("Setelah biaya layanan " + rupiah(gross - fees), color = green)
                                Spacer(Modifier.height(12.dp))
                            }
                            active.filter { it.type == MERCHANT }.forEach { a ->
                                Text(a.name, fontWeight = FontWeight.Medium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton({
                                        book.open(payout(a.id).copy(kind = Kind.IN, category = QRIS, note = ""))
                                    }, shape = corners) { Text("+ Penjualan") }
                                    OutlinedButton({ book.open(payout(a.id)) }, shape = corners) { Text("Catat pencairan") }
                                }
                                Spacer(Modifier.height(12.dp))
                            }
                            Text("Transaksi", fontSize = 18.sp, fontWeight = FontWeight.Medium)
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.weight(1f)) { Choice("Sumber", names[source?.id] ?: "Semua", listOf("Semua") + accounts.map { it.name }) {
                                    source = accounts.getOrNull(it - 1)
                                } }
                                Box(Modifier.weight(1f)) { Choice("Kategori", category.ifEmpty { "Semua" }, listOf("Semua") + categories) {
                                    category = categories.getOrNull(it - 1).orEmpty()
                                } }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        if (filtered.isEmpty()) {
                            HorizontalDivider(color = line)
                            Spacer(Modifier.height(24.dp))
                            Text(if (active.isEmpty()) "Mulai dengan sumber dana" else "Belum ada transaksi untuk periode ini.", fontSize = 17.sp)
                            if (active.isEmpty()) Text("Tambahkan rekening, dompet digital, atau tunai untuk mulai mencatat.", color = muted)
                        }
                    }
                    filtered.groupBy { it.local().toLocalDate() }.forEach { (day, group) ->
                        if (tab == 1) item {
                            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                Text(day.format(dateFmt), Modifier.weight(1f))
                                val net = group.sumOf { e -> source?.let { e.delta(it.id) } ?: (e.incoming - e.outgoing) }
                                Text((if (net < 0) "-" else if (net > 0) "+" else "") + rupiah(kotlin.math.abs(net)))
                            }
                        }
                        items(group, key = { it.id }) { e ->
                            HorizontalDivider(color = line)
                            Row(Modifier.fillMaxWidth().clickable { book.open(e) }.padding(vertical = 15.dp)) {
                                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(e.note.ifBlank { e.category.ifBlank { e.kind.label } }, fontWeight = FontWeight.Medium)
                                    Text(e.origin?.let { "Notifikasi · $it" } ?: "Manual", fontSize = 12.sp, color = muted)
                                    Text(names[e.source].orEmpty() + (e.target?.let { " → " + names[it] } ?: "") +
                                        " · " + e.local().format(clockFmt), fontSize = 13.sp, color = muted)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(when (e.kind) {
                                        Kind.IN -> "+" + rupiah(e.amount)
                                        Kind.OUT -> "-" + rupiah(e.amount)
                                        Kind.MOVE -> rupiah(e.amount)
                                    }, color = when (e.kind) { Kind.IN -> green; Kind.OUT -> Color.Black; Kind.MOVE -> muted })
                                    if (e.fee > 0) Text("Biaya -" + rupiah(e.fee), fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
            if (tab != 2) Box(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                Action(if (active.isEmpty()) "+  Tambah sumber dana" else "+  Tambah") {
                    if (active.isEmpty()) book.open(Account(name = "", type = "Bank", opening = null))
                    else book.open(Entry(source = active.first().id, target = null, kind = Kind.OUT, amount = 0,
                        fee = 0, category = "", note = "", time = System.currentTimeMillis()))
                }
            }
            HorizontalDivider(color = line)
            Row(Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { index, title ->
                    val color = if (tab == index) green else muted
                    Column(Modifier.weight(1f).clickable { tab = index }.padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(icons[index], null, tint = color)
                        Text(title, color = color, fontSize = 12.sp)
                    }
                }
            }
        }
    }
    if (picking) PeriodPicker(mode, period, { picking = false }) { m, range ->
        mode = m; custom = range; picking = false
    }
}

@Composable
fun Total(label: String, amount: String, color: Color) {
    Text(label, color = muted)
    Text(amount, color = color, fontSize = 26.sp, fontWeight = FontWeight.Medium)
}
