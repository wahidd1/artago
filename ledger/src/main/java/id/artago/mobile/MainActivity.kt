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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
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
val periods = listOf("Hari ini", "Minggu ini", "Bulan ini", "Custom")
val categories = listOf("Makan", "Transportasi", "Belanja", "Tagihan", QRIS, "Gaji", "Lainnya")

class Book(app: Application) : AndroidViewModel(app) {
    val options = (app as Artago).options
    val alerts = (app as Artago).alerts
    val planning = mutableStateOf(false)
    var totalHidden by mutableStateOf(options.totalHidden)
        private set
    fun toggleTotal() {
        totalHidden = !totalHidden
        options.totalHidden = totalHidden
    }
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
                    is Account -> {
                        val pkg = value.appId
                        val newLink = pkg != null && value.active && store.linked(pkg)?.id != value.id
                        val started = System.currentTimeMillis()
                        store.save(value)
                        if (newLink) options.linkStarted(pkg, started)
                    }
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
        Capture.reconnect(this)
        book.alerts.refresh()
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (state == null && intent.action == OPEN_LIMITS) book.planning.value = true
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            val font = FontFamily(Font(R.font.jakarta_regular), Font(R.font.jakarta_medium, FontWeight.Medium),
                Font(R.font.jakarta_bold, FontWeight.Bold))
            GlassTheme(font) {
                val data by book.data.collectAsState(null)
                data?.let { Dashboard(book, it.first, it.second) }
            }
        }
    }
}

@Composable
fun Action(text: String, enabled: Boolean = true, click: () -> Unit) {
    GlassButton(click, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled, primary = true) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun Dashboard(book: Book, accounts: List<Account>, rows: List<Entry>) {
    var tab by remember { mutableIntStateOf(0) }
    var reportMode by remember { mutableIntStateOf(2) }
    var reportCustom by remember { mutableStateOf(preset(0, LocalDate.now())) }
    var planning by book.planning
    var balanceDetails by remember { mutableStateOf(false) }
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
    LaunchedEffect(today) { book.alerts.refresh() }
    val zone = ZoneId.systemDefault()
    val spending = remember(rows, today, zone) { report(rows, 2, today, preset(2, today), zone) }
    val period = if (mode == 3) custom else if (mode == 2) spending.period else preset(mode, today)
    val names = accounts.associate { it.id to it.name }
    val active = accounts.filter { it.active }
    val balances = remember(accounts, rows, today, zone) { balancesThrough(accounts, rows, today, zone) }
    var query by remember(tab) { mutableStateOf("") }
    var focusSearch by remember { mutableStateOf(false) }
    LaunchedEffect(tab, book.edit) { if (tab != 1 || book.edit != null) focusSearch = false }
    val filtered = remember(rows, period, tab, source, category, query, names) {
        val term = query.trim()
        period.select(rows).filter { e ->
            tab == 0 || ((source == null || e.source == source?.id || e.target == source?.id) &&
                (category.isEmpty() || e.category == category) &&
                (term.isEmpty() || listOfNotNull(e.note, e.category, e.kind.label, names[e.source],
                    e.target?.let(names::get)).any { it.contains(term, ignoreCase = true) }))
        }
    }
    val editing = book.edit
    val pending by book.pending.collectAsState(emptyList())
    BackHandler(editing != null || tab != 0 || queue || planning) {
        if (editing != null) { if (!book.busy) book.open(null) } else if (queue) queue = false else if (planning) planning = false else tab = 0
    }
    val route = editing?.javaClass ?: if (planning) "targets" else if (queue) "queue" else "tabs"
    Column(Modifier.fillMaxSize().arrive(route).safeDrawingPadding().imePadding()) {
        if (editing === BackupPage) BackupScreen(book, pending.size, accounts.isNotEmpty() || plans.isNotEmpty())
        else if (editing === Reconcile && active.isNotEmpty()) ReconcileScreen(book, active, balances)
        else if (editing is Plan) PlanForm(book, editing, plans)
        else if (editing is Account) AccountForm(book, editing, accounts)
        else if (editing is Entry && editing.adjustment == true) CorrectionDetails(book, editing, names[editing.source].orEmpty())
        else if (editing is Entry) EntryForm(book, editing, accounts)
        else if (planning) PlansScreen(book, plans, spending, today) { planning = false }
        else if (queue) ReviewList(book, pending, names, rows, active, queueState) { queue = false }
        else Box(Modifier.fillMaxSize()) {
            val layer = rememberGraphicsLayer()
            val hardware = LocalView.current.isHardwareAccelerated && android.os.Build.VERSION.SDK_INT >= 31
            val density = LocalDensity.current
            var dockHeight by remember { mutableStateOf(88.dp) }
            val listPadding = PaddingValues(20.dp, 16.dp, 20.dp, dockHeight + 16.dp)
            // Record the list once. The floating dock reuses just the portion below it.
            Box(Modifier.fillMaxSize().drawWithCache {
                // Blend the list into the bottom of the backdrop. Keep the original
                // pixels in the dock's blur source without allocating a second layer.
                val start = (size.height - dockHeight.toPx() - 4.dp.toPx()).coerceAtLeast(0f)
                val fade = Brush.verticalGradient(
                    0f to Color.Transparent, .32f to Color(0xFF425F5E), 1f to Color(0xFF889C99),
                    startY = start, endY = size.height)
                onDrawWithContent {
                    if (hardware && drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                        layer.record { this@onDrawWithContent.drawContent() }
                        drawLayer(layer)
                    } else drawContent()
                    drawRect(fade, Offset(0f, start), Size(size.width, size.height - start))
                }
            }) {
                if (tab == 3) {
                    Reports(Modifier.fillMaxSize().arrive(tab, true), book, rows, names, today, reportMode, reportCustom, listPadding) { m, p ->
                        reportMode = m
                        reportCustom = p
                    }
                } else key(tab) {
                    LazyColumn(Modifier.fillMaxSize().arrive(tab, true), contentPadding = listPadding,
                        verticalArrangement = Arrangement.spacedBy(when (tab) { 1 -> 0.dp; 2 -> 8.dp; else -> 12.dp })) {
                        if (tab == 2) {
                            item {
                                PageHeading("Pengaturan")
                                Preferences(book, accounts)
                                Section("Sumber dana")
                            }
                            items(accounts, key = { it.id }) { a ->
                                WalletRow(a, balances[a.id]) { book.open(a) }
                            }
                            item {
                                AddAction("Tambah sumber dana") { book.open(Account(name = "", type = "Bank", opening = null)) }
                                Spacer(Modifier.height(16.dp))
                                Text("Artago ${BuildConfig.VERSION_NAME}   ·   Data lokal", color = muted, fontSize = 14.sp)
                                Text("Menghapus aplikasi juga menghapus semua catatan.", color = muted, fontSize = 12.sp)
                            }
                        } else {
                            item {
                                if (tab == 0) {
                                    OverviewHeader(today) { focusSearch = true; tab = 1 }
                                    Spacer(Modifier.height(8.dp))
                                    BalanceCard(totalBalance(accounts, balances), active.any { it.opening == null },
                                        book.totalHidden, book::toggleTotal) { if (active.isEmpty()) tab = 2 else balanceDetails = true }
                                    Spacer(Modifier.height(8.dp))
                                } else {
                                    PageHeading("Transaksi")
                                    SearchTransactions(query, focusSearch) { query = it }
                                    Spacer(Modifier.height(12.dp))
                                }
                                AddAction(if (active.isEmpty()) "Tambah sumber dana" else "Tambah transaksi") {
                                    val account = preferred(active, rows)
                                    if (account == null) book.open(Account(name = "", type = "Bank", opening = null))
                                    else book.open(Entry(source = account.id, target = null, kind = Kind.OUT, amount = 0,
                                        fee = 0, category = "", note = "", time = System.currentTimeMillis()))
                                }
                                RangeControl(mode, period) { picking = true }
                                if (tab == 0) {
                                    CashFlow(filtered)
                                    if (active.none { it.appId != null } && active.isNotEmpty()) {
                                        Spacer(Modifier.height(10.dp))
                                        GlassButton({ tab = 2 }) { Text("Hubungkan aplikasi keuangan  →") }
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
                                    RecentPanel(filtered.take(5), names, { tab = 1 }) { book.open(it) }
                                }
                            }
                            if (tab == 1 && filtered.isEmpty()) item {
                                Glass {
                                    Text(if (query.isNotBlank()) "Transaksi tidak ditemukan" else if (active.isEmpty()) "Tambahkan sumber dana pertama" else "Belum ada transaksi di periode ini.")
                                    Text(if (query.isNotBlank()) "Coba kata lain atau ubah periode dan filter." else if (active.isEmpty()) "Mulai dari rekening, dompet digital, atau tunai." else "Ketuk Tambah untuk mencatat transaksi.", color = muted, fontSize = 14.sp)
                                }
                            }
                            if (tab == 1) filtered.groupBy { it.local().toLocalDate() }.forEach { (day, group) ->
                                item {
                                    Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp)) {
                                        Text(day.format(dateFmt), Modifier.weight(1f), color = muted)
                                        val net = group.sumOf { e -> source?.let { e.delta(it.id) } ?: (e.incoming - e.outgoing) }
                                        Text(signed(net), color = if (net < 0) coral else primaryAccent)
                                    }
                                }
                                itemsIndexed(group, key = { _, e -> e.id }) { index, e ->
                                    Movement(e, names, recent = false, divider = index > 0, first = index == 0, last = index == group.lastIndex) { book.open(e) }
                                }
                            }
                        }
                    }
                }
            }
            Box(Modifier.align(Alignment.BottomCenter).onSizeChanged {
                dockHeight = with(density) { it.height.toDp() }
            }) {
                Dock(tab, if (hardware) layer else null) { tab = it }
            }
        }
    }
    if (balanceDetails) BalanceSheet(accounts, balances, rows, today, { balanceDetails = false }) { account ->
        balanceDetails = false
        if (account != null) book.open(account) else tab = 2
    }
    if (picking) PeriodPicker(mode, period, { picking = false }) { m, range ->
        mode = m; custom = range; picking = false
    }
}
