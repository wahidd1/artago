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
        }, 19, if (sign && amount != null && amount < 0) coral else green, Modifier.widthIn(max = 180.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlySheet(accounts: List<Account>, rows: List<Entry>, today: LocalDate, dismiss: () -> Unit,
                 open: (Account?) -> Unit) {
    val current = YearMonth.from(today)
    var chosen by remember(current) { mutableStateOf(current) }
    val data = remember(accounts, rows, today, chosen) { monthly(accounts, rows, today, chosen) }
    ModalBottomSheet(onDismissRequest = dismiss, containerColor = paper,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton({ chosen = chosen.minusMonths(1) }) {
                    Icon(Icons.Outlined.KeyboardArrowLeft, "Bulan sebelumnya")
                }
                Section(chosen.format(monthFmt))
                IconButton({ chosen = chosen.plusMonths(1) }, enabled = chosen < current) {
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
            if (data.missing.isNotEmpty()) {
                Section("Belum dihitung")
                data.missing.forEach { account ->
                    OutlinedButton({ open(account) }, shape = corners) { Text("Isi saldo awal · " + account.name) }
                }
            }
            if (chosen != current) TextButton({ chosen = current }) { Text("Kembali ke bulan ini") }
            Action("Lihat sumber dana") { open(null) }
        }
    }
}

@Composable
fun PlanShortcut(plans: List<Plan>, data: ReportData, today: LocalDate, open: () -> Unit) {
    val warn = plans.filter { it.warning(data) }.maxByOrNull { it.used(data).toDouble() / it.amount }
    val due = plans.count { it.type == PlanType.BILL && it.used(data) == 0L && it.dueDate(today) <= today }
    val limit = plans.find { it.type == PlanType.LIMIT && it.name == ALL }
    Row(Modifier.fillMaxWidth().frost().clickable(onClick = open).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Anggaran & target", fontWeight = FontWeight.Medium)
            if (warn != null) Text(warn.name + if (warn.used(data) >= warn.amount) " · Batas tercapai" else " · Sudah terpakai ≥80%",
                color = coral, fontSize = 14.sp)
            else if (limit != null) Text(visibleAmount("Sisa bulan ini " + rupiah(limit.amount - limit.used(data))), color = green, fontSize = 14.sp)
            if (due > 0) Text("$due tagihan jatuh tempo", color = coral, fontSize = 14.sp)
        }
        Icon(Icons.Outlined.KeyboardArrowRight, "Buka rencana", tint = green)
    }
}

@Composable
fun PlansScreen(book: Book, plans: List<Plan>, data: ReportData, today: LocalDate, close: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(close) { Icon(Icons.Outlined.ArrowBack, "Kembali") }
                Text("Anggaran & target", fontSize = 22.sp, fontWeight = FontWeight.Medium)
            }
            Text(today.format(monthFmt), color = green)
        }
        PlanType.entries.forEach { type ->
            val group = plans.filter { it.type == type }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(type.label, Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Medium)
                    TextButton({ book.open(Plan(type = type, name = "", amount = 0)) }) { Text("+ Tambah") }
                }
                Text(when (type) {
                    PlanType.LIMIT -> "Batas berlaku setiap bulan. Peringatan muncul mulai 80%."
                    PlanType.GOAL -> "Perbarui jumlah terkumpul secara manual. Saldo tidak berubah."
                    PlanType.BILL -> "Tandai status tiap bulan. Catat pembayaran terpisah di Transaksi."
                }, fontSize = 13.sp, color = muted)
            }
            items(group, key = { it.id }) { p ->
                val used = p.used(data)
                val alert = p.warning(data)
                Glass(Modifier.clickable { book.open(p) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.name, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                        Icon(Icons.Outlined.Edit, "Ubah " + p.name, tint = muted, modifier = Modifier.size(18.dp))
                    }
                    if (type == PlanType.BILL) {
                        Money(rupiah(p.amount), 22)
                        val paid = used > 0
                        Text("Jatuh tempo " + p.dueDate(today).format(dateFmt),
                            color = if (!paid && p.dueDate(today) <= today) coral else muted)
                        TextButton({
                            book.commit(p.copy(paidMonth = if (paid) null else data.period.from.toString()))
                        }, enabled = !book.busy) { Text(if (paid) "Sudah dibayar · Batalkan" else "Tandai sudah dibayar") }
                    } else {
                        val ratio = used.toFloat() / p.amount
                        Money(rupiah(used) + " / " + rupiah(p.amount), 18, if (alert) coral else green,
                            Modifier.fillMaxWidth())
                        LinearProgressIndicator(progress = { ratio.coerceIn(0f,1f) },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            color = if (alert) coral else green, trackColor = line)
                        val label = when {
                            type == PlanType.GOAL && used >= p.amount -> "Target tercapai"
                            used > p.amount -> "Melebihi batas " + rupiah(used - p.amount)
                            used == p.amount -> "Batas tercapai"
                            type == PlanType.GOAL -> "Kurang " + rupiah(p.amount - used)
                            else -> "Sisa " + rupiah(p.amount - used)
                        }
                        Text(visibleAmount(label), fontSize = 14.sp, color = if (alert) coral else muted)
                    }
                }
            }
        }
        if (book.error.isNotBlank()) item { Text(book.error, color = coral) }
    }
}

@Composable
fun PlanForm(book: Book, plan: Plan, plans: List<Plan>) {
    val type = plan.type
    val scopes = listOf(ALL) + categories.filter { it != QRIS && it != "Gaji" } +
        listOf("Tanpa kategori", "Biaya QRIS", "Biaya transfer")
    val options = scopes.filter { choice -> plans.none { it.type == type && it.id != plan.id && it.name == choice } }
    var name by remember { mutableStateOf(if (type == PlanType.LIMIT && plan.name.isBlank()) options.firstOrNull().orEmpty() else plan.name) }
    var amount by remember { mutableStateOf(if (plan.amount > 0) plan.amount.toString() else "") }
    var saved by remember { mutableStateOf(if (plan.saved > 0) plan.saved.toString() else "") }
    var day by remember { mutableIntStateOf(plan.due) }
    var confirm by remember { mutableStateOf(false) }
    Form(book, type.label) {
        if (type == PlanType.LIMIT) {
            if (options.isEmpty()) Text("Semua kategori sudah memiliki batas. Ubah salah satu anggaran yang ada.")
            else Choice("Batas bulanan", name, options) { name = options[it] }
        } else Field("Nama", name) { name = it.take(48) }
        Field(when(type) {
            PlanType.LIMIT -> "Batas pengeluaran (Rp)"
            PlanType.GOAL -> "Target (Rp)"
            PlanType.BILL -> "Tagihan per bulan (Rp)"
        }, amount, true) { amount = it }
        Money(rupiah(amount.toLongOrNull() ?: 0L), 28, green)
        if (type == PlanType.GOAL) Field("Sudah terkumpul (Rp)", saved, true) { saved = it }
        if (type == PlanType.BILL) {
            Choice("Tanggal jatuh tempo", day.toString(), (1..31).map { it.toString() }) { day = it + 1 }
            Text("Jika tanggal tidak tersedia, jatuh tempo pada hari terakhir bulan itu.", color = muted)
        }
        Action("Simpan", name.isNotBlank() && (amount.toLongOrNull() ?: 0) > 0 && !book.busy) {
            book.commit(plan.copy(name = name.trim(), amount = amount.toLong(), saved = saved.toLongOrNull() ?: 0, due = day))
        }
        if (plan.id != 0L) TextButton({ confirm = true }) { Text("Hapus rencana", color = coral) }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Hapus rencana ini?") },
        text = { Text("Transaksi yang sudah dicatat tetap tersimpan.") },
        confirmButton = { TextButton({ book.commit(plan, true) }) { Text("Hapus") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Batal") } })
}
