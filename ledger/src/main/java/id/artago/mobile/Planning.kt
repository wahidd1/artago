package id.artago.mobile

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter

private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", indonesia)

@Composable
private fun BalanceLine(title: String, amount: Long?, sign: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontSize = 15.sp)
        Money(when {
            amount == null -> "Rp—"
            sign || amount < 0 -> signed(amount)
            else -> rupiah(amount)
        }, 19, if (sign && amount != null && amount < 0) coral else primaryAccent, Modifier.widthIn(max = 180.dp))
    }
}

@Composable
fun BalanceSheet(accounts: List<Account>, balances: Map<Long, Long?>, rows: List<Entry>,
                 today: LocalDate, dismiss: () -> Unit, open: (Account?) -> Unit) {
    var history by remember { mutableStateOf(false) }
    val active = accounts.filter { it.active }
    GlassSheet(dismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (history) "Riwayat bulanan" else "Saldo seluruh waktu",
                Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Medium)
            GlassIcon(dismiss) { Icon(Icons.Outlined.Close, "Tutup rincian saldo") }
        }
        if (history) {
            MonthlyDetails(accounts, rows, today)
            GlassButton({ history = false }, Modifier.fillMaxWidth()) { Text("Kembali ke seluruh waktu") }
        } else {
            Glass {
                Text("Semua transaksi sampai " + today.format(dateFmt), color = muted, fontSize = 13.sp)
                val total = totalBalance(active, balances)
                Money(when {
                    total == null -> "Rp—"
                    total < 0 -> signed(total)
                    else -> rupiah(total)
                }, 34, modifier = Modifier.fillMaxWidth())
            }
            active.forEach { account ->
                val amount = balances[account.id]
                Row(Modifier.fillMaxWidth().liquidFrost(18)
                    .clickable(interactionSource = null, indication = null) { open(account) }
                    .padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    FinanceIcon(sourceIcon(account.type))
                    Text(account.name, Modifier.weight(1f).padding(horizontal = 10.dp))
                    if (amount == null) Text("Isi saldo awal", fontSize = 13.sp)
                    else Money(if (amount < 0) signed(amount) else rupiah(amount), 16,
                        modifier = Modifier.widthIn(max = 154.dp))
                    Icon(Icons.Outlined.KeyboardArrowRight, null)
                }
            }
            if (active.any { balances[it.id] == null })
                Text("Rekening tanpa saldo awal belum dihitung.", color = muted, fontSize = 13.sp)
            GlassButton({ history = true }, Modifier.fillMaxWidth()) {
                FinanceIcon(R.drawable.artago_calendar)
                Spacer(Modifier.width(8.dp))
                Text("Lihat riwayat bulanan")
            }
        }
        Action("Lihat sumber dana") { open(null) }
    }
}

@Composable
private fun MonthlyDetails(accounts: List<Account>, rows: List<Entry>, today: LocalDate) {
    val current = YearMonth.from(today)
    var chosen by remember(current) { mutableStateOf(current) }
    val data = remember(accounts, rows, today, chosen) { monthly(accounts, rows, today, chosen) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween) {
        GlassIcon({ chosen = chosen.minusMonths(1) }) {
            Icon(Icons.Outlined.KeyboardArrowLeft, "Bulan sebelumnya")
        }
        Section(chosen.format(monthFmt))
        GlassIcon({ chosen = chosen.plusMonths(1) }, enabled = chosen < current) {
            Icon(Icons.Outlined.KeyboardArrowRight, "Bulan berikutnya")
        }
    }
    Glass {
        Text(Period(data.dates.from, data.through).caption(), color = muted)
        BalanceLine("Saldo awal bulan", data.opening)
        BalanceLine("Pemasukan", data.income, true)
        BalanceLine("Pengeluaran", -data.spending, true)
        if (data.corrections != 0L) BalanceLine("Penyesuaian", data.corrections, true)
        if (data.externalMoves != 0L) BalanceLine("Transfer lintas rekening yang dihitung", data.externalMoves, true)
        HorizontalDivider(color = line)
        BalanceLine(if (chosen == current) "Saldo terkini" else "Saldo akhir bulan", data.total)
    }
    Text("Hanya rekening aktif dengan saldo awal yang diketahui. Transfer antar rekening ini hanya mengurangi saldo sebesar biaya admin.", color = muted, fontSize = 14.sp)
    if (chosen != current) GlassButton({ chosen = current }) { Text("Kembali ke bulan ini") }

}

@Composable
fun PlanShortcut(plans: List<Plan>, data: ReportData, open: () -> Unit) {
    val focus = plans.filter { it.used(data) >= it.amount }.maxByOrNull { it.used(data) - it.amount }
        ?: plans.find { it.name == ALL } ?: plans.firstOrNull()
    Row(Modifier.fillMaxWidth().liquidFrost(20).clickable(interactionSource = null, indication = null, onClick = open).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).background(ink.copy(alpha = .48f), androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center) {
            FinanceIcon(R.drawable.artago_calendar, primaryAccent, Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Target pengeluaran", fontWeight = FontWeight.Medium)
            if (focus != null) {
                val used = focus.used(data)
                val prefix = if (focus.name == ALL) "" else focus.name + " · "
                Text(prefix + focus.status(used), color = if (used >= focus.amount) coral else primaryAccent,
                    fontSize = 14.sp)
                val fraction = androidx.compose.animation.core.animateFloatAsState(
                    (used.toFloat() / focus.amount).coerceIn(0f, 1f), label = "limit used")
                val color = if (used >= focus.amount) coral else primaryAccent
                Spacer(Modifier.height(8.dp))
                Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                    val radius = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
                    drawRoundRect(color.copy(alpha = .2f), cornerRadius = radius)
                    drawRoundRect(color, size = size.copy(width = size.width * fraction.value.coerceIn(0f, 1f)),
                        cornerRadius = radius)
                }
            }
        }
        Icon(Icons.Outlined.KeyboardArrowRight, "Buka target", tint = primaryAccent)
    }
}

private val scopes = listOf(ALL) + categories.filter { it != QRIS && it != "Gaji" } +
    listOf("Tanpa kategori", "Biaya QRIS", "Biaya transfer")

@Composable
fun PlansScreen(book: Book, plans: List<Plan>, data: ReportData, today: LocalDate, close: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassIcon(close) { Icon(Icons.Outlined.ArrowBack, "Kembali") }
                Text("Target pengeluaran", fontSize = 22.sp, fontWeight = FontWeight.Medium)
            }
            Text(today.format(monthFmt), color = primaryAccent)
            Text("Penghitungan dimulai lagi setiap tanggal 1.", color = muted, fontSize = 14.sp)
        }
        items(plans.sortedByDescending { it.used(data) - it.amount }, key = { it.id }) { p ->
            val used = p.used(data)
            val progress = androidx.compose.animation.core.animateFloatAsState(
                (used.toFloat() / p.amount).coerceIn(0f, 1f),
                androidx.compose.animation.core.spring(.76f, 420f), label = "target")
            Panel(Modifier.liquid(radius = 24).clickable(interactionSource = null, indication = null) { book.open(p) }, gap = 5.dp) {
                val color = if (used >= p.amount) coral else primaryAccent
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.name, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Icon(Icons.Outlined.Edit, "Ubah " + p.name, tint = muted, modifier = Modifier.size(18.dp))
                }
                Money(p.status(used), 22, color, Modifier.fillMaxWidth())
                LinearProgressIndicator(progress = { progress.value.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), color = color, trackColor = line)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Terpakai" to used, "Target" to p.amount).forEach { (label, value) ->
                        Column(Modifier.weight(1f).frost(16, true).padding(12.dp)) {
                            Text(label, color = muted, fontSize = 13.sp)
                            Money(rupiah(value), 18, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
        if (plans.size < scopes.size) item {
            Action("Tambah target") { book.open(Plan(type = PlanType.LIMIT, name = "", amount = 0)) }
        }
        item { AlertPermission(book.alerts) }
        if (book.error.isNotBlank()) item { Text(book.error, color = coral) }
    }
}

@Composable
fun PlanForm(book: Book, plan: Plan, plans: List<Plan>) {
    val options = scopes.filter { choice -> plans.none { it.id != plan.id && it.name == choice } }
    var name by remember { mutableStateOf(plan.name.ifBlank { options.firstOrNull().orEmpty() }) }
    var input by remember { mutableStateOf(AmountEdit(if (plan.amount > 0) plan.amount.toString() else "")) }
    val amount = input.digits
    var confirm by remember { mutableStateOf(false) }
    Form(book, "Target pengeluaran") {
        Choice("Kategori", name, options) { name = options[it] }
        Text("Batas per bulan", color = muted)
        AmountInput(input, 30, Modifier.fillMaxWidth(), color = primaryAccent) { input = it }
        Pad(48.dp) { input = input.press(it) }
        Action("Simpan", name in options && (amount.toLongOrNull() ?: 0) > 0 && !book.busy) {
            book.commit(plan.copy(name = name, amount = amount.toLong()))
        }
        if (plan.id != 0L) GlassButton({ confirm = true }) { Text("Hapus target", color = coral) }
    }
    if (confirm) ArtagoDialog(onDismissRequest = { confirm = false }, title = { Text("Hapus target ini?") },
        text = { Text("Transaksi yang sudah dicatat tetap tersimpan.") },
        confirmButton = { GlassButton({ book.commit(plan, true) }) { Text("Hapus") } },
        dismissButton = { GlassButton({ confirm = false }) { Text("Batal") } })
}
