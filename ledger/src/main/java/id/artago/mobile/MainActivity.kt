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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.combine

val dateFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", indonesia)
val clockFmt = DateTimeFormatter.ofPattern("HH.mm")
val periods = listOf("Hari ini", "Minggu ini", "Bulan ini", "Pilih tanggal")
val categories = listOf("Makan", "Transportasi", "Belanja", "Tagihan", QRIS, "Gaji", "Lainnya")

class Book(app: Application) : AndroidViewModel(app) {
    val options = (app as Artago).options
    val alerts = (app as Artago).alerts
    val planning = mutableStateOf(false)
    var hidden by mutableStateOf(options.hidden)
    var partner: Suggestion? = null
    private val db = (app as Artago).database
    val store = db.store()
    val pending = store.pending()
    val plans = store.plans()
    var reviewing: Suggestion? = null
    val data = combine(store.accounts(), store.entries()) { a, e -> a to e }
    var edit by mutableStateOf<Any?>(null)
    var busy by mutableStateOf(false)
    var error by mutableStateOf("")
    fun open(value: Any?, suggestion: Suggestion? = null, other: Suggestion? = null) {
        partner = other
        error = ""
        reviewing = suggestion
        edit = value
    }
    fun commit(value: Any, remove: Boolean = false, done: () -> Unit = {}) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                when (value) {
                    is Account -> store.save(value)
                    is Plan -> if (remove) store.delete(value) else store.save(value)
                    is QuickTransfer -> store.confirmTransfer(value)
                    is ReviewBatch -> store.batch(value)
                    is Entry -> if (remove) store.delete(value) else {
                        require(value.valid())
                        val token = reviewing?.token
                        if (token != null) {
                            val pair = partner
                            if (pair != null && (value.kind != Kind.MOVE || value.source != pair.account ||
                                value.target != reviewing?.account || value.amount != pair.amount)) {
                                error = "Pasangan berubah. Kembali dan tinjau secara terpisah."
                                return@launch
                            }
                            store.resolve(token, value, pair?.token)
                        } else store.save(value)
                    }
                    is Suggestion -> store.resolve(value.token, null)
                }
                done()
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
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.action == OPEN_LIMITS) book.planning.value = true
    }
    override fun onResume() {
        super.onResume()
        book.alerts.refresh()
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (state == null && intent.action == OPEN_LIMITS) book.planning.value = true
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            val font = FontFamily(Font(R.font.plex_regular), Font(R.font.plex_medium, FontWeight.Medium))
            GlassTheme(font) {
                val data by book.data.collectAsState(null)
                CompositionLocalProvider(Conceal provides (book.hidden && book.edit == null)) {
                    data?.let { Dashboard(book, it.first, it.second) }
                }
            }
        }
    }
}

@Composable
fun Action(text: String, enabled: Boolean = true, click: () -> Unit) {
    val shine = Brush.linearGradient(listOf(Color(0xFFADFFE4), green, Color(0xFF64D8E0)))
    val style = if (enabled) Modifier.background(shine, corners).border(1.dp, Color(0xA0DCFFFA), corners)
        else Modifier.frost(18)
    Button(click, Modifier.fillMaxWidth().heightIn(min = 52.dp).then(style), enabled, shape = corners,
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = ink)) {
        Text(text, fontSize = 16.sp)
    }
}

@Composable
fun Dashboard(book: Book, accounts: List<Account>, rows: List<Entry>) {
    var tab by remember { mutableIntStateOf(0) }
    var reportMode by remember { mutableIntStateOf(2) }
    var reportCustom by remember { mutableStateOf(preset(0, LocalDate.now())) }
    var planning by book.planning
    var monthDetails by remember { mutableStateOf(false) }
    val plans by book.plans.collectAsState(emptyList())
    var queue by remember { mutableStateOf(false) }
    val queueState = rememberLazyListState()
    var mode by remember { mutableIntStateOf(2) }
    var custom by remember { mutableStateOf(preset(0, LocalDate.now())) }
    var picking by remember { mutableStateOf(false) }
    var source by remember { mutableStateOf<Account?>(null) }
    var category by remember { mutableStateOf("") }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) { while (true) { today = LocalDate.now(); delay(15000) } }
    LaunchedEffect(today, book.hidden) { book.alerts.refresh() }
    val zone = ZoneId.systemDefault()
    val summary = remember(accounts, rows, today, zone) { monthly(accounts, rows, today, zone = zone) }
    val spending = remember(rows, today, zone) { report(rows, 2, today, summary.dates, zone) }
    val period = if (mode == 3) custom else if (mode == 2) spending.period else preset(mode, today)
    val names = accounts.associate { it.id to it.name }
    val active = accounts.filter { it.active }
    val balances = remember(accounts, rows, today, zone) { balancesOf(accounts, rows.filter { it.local(zone).toLocalDate() <= today }) }
    val filtered = period.select(rows).filter {
        tab == 0 || ((source == null || it.source == source?.id || it.target == source?.id) &&
            (category.isEmpty() || it.category == category))
    }
    val editing = book.edit
    val pending by book.pending.collectAsState(emptyList())
    BackHandler(editing != null || tab != 0 || queue || planning) {
        if (editing != null) { if (!book.busy) book.open(null) } else if (queue) queue = false else if (planning) planning = false else tab = 0
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        if (editing === BackupPage) BackupScreen(book, pending.size, accounts.isNotEmpty() || plans.isNotEmpty())
        else if (editing === Reconcile && active.isNotEmpty()) ReconcileScreen(book, active, balances)
        else if (editing is Plan) PlanForm(book, editing, plans)
        else if (editing is Account) AccountForm(book, editing, accounts)
        else if (editing is Entry && editing.adjustment == true) CorrectionDetails(book, editing, names[editing.source].orEmpty())
        else if (editing is Entry) EntryForm(book, editing, accounts)
        else if (planning) PlansScreen(book, plans, spending, today) { planning = false }
        else if (queue) ReviewList(book, pending, names, rows, active, queueState) { queue = false }
        else {
            if (tab == 3) {
                Reports(Modifier.weight(1f), book, rows, names, today, reportMode, reportCustom) { m, p ->
                    reportMode = m
                    reportCustom = p
                }
            } else key(tab) {
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (tab == 2) {
                        item {
                            PageHeading("Pengaturan")
                            TextButton({ planning = true }) { Text("Target pengeluaran  →") }
                            TextButton({ book.open(BackupPage) }) { Text("Cadangan & pemulihan  →") }
                            Preferences(book, active)
                            Spacer(Modifier.height(12.dp))
                            AccessPanel(accounts)
                            Spacer(Modifier.height(18.dp))
                            Section("Sumber dana")
                        }
                        items(accounts, key = { it.id }) { a ->
                            WalletRow(a, balances[a.id]) { book.open(a) }
                        }
                        item {
                            Action("+  Tambah sumber dana") { book.open(Account(name = "", type = "Bank", opening = null)) }
                            Spacer(Modifier.height(16.dp))
                            Text("ARTAGO 0.9   ·   Data lokal", color = muted)
                            Text("Menghapus aplikasi juga menghapus semua catatan.", color = muted, fontSize = 13.sp)
                        }
                    } else {
                        item {
                            if (tab == 0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Brand()
                                    Spacer(Modifier.weight(1f))
                                    TextButton({
                                        book.hidden = !book.hidden
                                        book.options.hidden = book.hidden
                                    }) { Text(if (book.hidden) "Tampilkan saldo" else "Sembunyikan saldo") }
                                }
                                Spacer(Modifier.height(16.dp))
                                BalanceCard(summary) { if (active.isEmpty()) tab = 2 else monthDetails = true }
                            } else PageHeading("Transaksi")
                            RangeControl(mode, period) { picking = true }
                            if (tab == 0) {
                                CashFlow(filtered)
                                if (active.none { it.appId != null } && active.isNotEmpty()) {
                                    TextButton({ tab = 2 }) { Text("Hubungkan aplikasi keuangan  →") }
                                }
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
                        }
                        if (tab == 0) {
                            if (pending.isNotEmpty()) item { InboxStack(pending, names) { queue = true } }
                            item { PlanShortcut(plans, spending) { planning = true } }
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Transaksi terbaru", Modifier.weight(1f), fontWeight = FontWeight.Medium, fontSize = 19.sp)
                                    TextButton({ tab = 1 }) { Text("Lihat semua") }
                                }
                            }
                        }
                        if (filtered.isEmpty()) item {
                            Glass {
                                Text(if (active.isEmpty()) "Tambahkan sumber dana pertama" else "Belum ada transaksi di periode ini.")
                                Text(if (active.isEmpty()) "Mulai dari rekening, dompet digital, atau tunai." else "Ketuk Tambah untuk mencatat transaksi.", color = muted, fontSize = 14.sp)
                            }
                        }
                        val visible = if (tab == 0) filtered.take(5) else filtered
                        visible.groupBy { it.local().toLocalDate() }.forEach { (day, group) ->
                            if (tab == 1) item {
                                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                    Text(day.format(dateFmt), Modifier.weight(1f), color = muted)
                                    val net = group.sumOf { e -> source?.let { e.delta(it.id) } ?: (e.incoming - e.outgoing) }
                                    Text(visibleAmount(signed(net)), color = if (net < 0) coral else green)
                                }
                            }
                            items(group, key = { it.id }) { e ->
                                Movement(e, names, day != today) { book.open(e) }
                            }
                        }
                    }
                }
            }
            Dock(tab, active.isEmpty(), { tab = it }) {
                val a = preferred(active, rows)
                if (a == null) book.open(Account(name = "", type = "Bank", opening = null))
                else book.open(Entry(source = a.id, target = null, kind = Kind.OUT, amount = 0,
                    fee = 0, category = "", note = "", time = System.currentTimeMillis()))
            }
        }
    }
    if (monthDetails) MonthlySheet(accounts, rows, today, { monthDetails = false }) { account ->
        monthDetails = false
        if (account != null) book.open(account) else tab = 2
    }
    if (picking) PeriodPicker(mode, period, { picking = false }) { m, range ->
        mode = m; custom = range; picking = false
    }
}
