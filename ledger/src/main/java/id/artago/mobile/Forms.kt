package id.artago.mobile

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import java.time.*

@Composable
fun Choice(label: String, value: String, options: List<String>, select: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, color = muted, fontSize = 13.sp)
        Box {
            OutlinedButton({ expanded = true }, Modifier.fillMaxWidth(), enabled = options.isNotEmpty(), shape = corners) {
                Text(value, Modifier.weight(1f))
                Icon(Icons.Outlined.ArrowDropDown, null)
            }
            DropdownMenu(expanded, { expanded = false }) {
                options.forEachIndexed { i, name ->
                    DropdownMenuItem({ Text(name) }, { expanded = false; select(i) })
                }
            }
        }
    }
}

@Composable
fun DateButton(label: String, day: LocalDate, set: (LocalDate) -> Unit) {
    val context = LocalContext.current
    OutlinedButton({
        DatePickerDialog(context, { _, y, m, d -> set(LocalDate.of(y, m + 1, d)) },
            day.year, day.monthValue - 1, day.dayOfMonth).show()
    }, shape = corners) { Text(label + day.format(dateFmt)) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodPicker(mode: Int, range: Period, close: () -> Unit, apply: (Int, Period) -> Unit) {
    var manual by remember { mutableStateOf(mode == 3) }
    var start by remember { mutableStateOf(range.from) }
    var end by remember { mutableStateOf(range.to) }
    ModalBottomSheet(onDismissRequest = close, containerColor = paper) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text("Pilih periode", fontSize = 22.sp, fontWeight = FontWeight.Medium)
            periods.forEachIndexed { i, title ->
                Row(Modifier.fillMaxWidth().clickable {
                    if (i == 3) manual = true else apply(i, range)
                }.padding(vertical = 16.dp)) {
                    Text(title, Modifier.weight(1f))
                    if (i == (if (manual) 3 else mode)) Icon(Icons.Outlined.Check, null, tint = green)
                }
                HorizontalDivider(color = line)
            }
            if (manual) {
                DateButton("Dari  ", start) { start = it }
                DateButton("Sampai  ", end) { end = it }
                if (end < start) Text("Tanggal akhir mendahului tanggal awal.", color = MaterialTheme.colorScheme.error)
                Action("Terapkan", end >= start) { apply(3, Period(start, end)) }
            }
        }
    }
}

@Composable
fun Form(book: Book, title: String, body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ book.open(null) }, enabled = !book.busy) {
                Icon(Icons.Outlined.ArrowBack, "Kembali")
            }
            Text(title, fontSize = 21.sp, fontWeight = FontWeight.Medium)
        }
        body()
        if (book.error.isNotBlank()) Text(book.error, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
fun Field(label: String, value: String, money: Boolean = false, update: (String) -> Unit) {
    OutlinedTextField(value, {
        if (!money || (it.length <= 12 && it.all { c -> c in '0'..'9' })) update(it.trimStartIfMoney(money))
    }, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, shape = corners,
        keyboardOptions = KeyboardOptions(keyboardType = if (money) KeyboardType.Number else KeyboardType.Text))
}

private fun String.trimStartIfMoney(money: Boolean) =
    if (money && isNotEmpty()) trimStart('0').ifEmpty { "0" } else this

@Composable
fun AccountForm(book: Book, a: Account, accounts: List<Account>) {
    var name by remember { mutableStateOf(a.name) }
    var type by remember { mutableStateOf(a.type) }
    var opening by remember { mutableStateOf(a.opening?.toString().orEmpty()) }
    var active by remember { mutableStateOf(a.active) }
    var appId by remember { mutableStateOf(a.appId) }
    val types = listOf("Bank", "Dompet digital", MERCHANT, "Tunai")
    val duplicate = accounts.any { it.id != a.id && it.name.equals(name.trim(), true) }
    Form(book, if (a.id == 0L) "Tambah sumber dana" else "Ubah sumber dana") {
        Field("Nama rekening atau dompet", name) { name = it.take(40) }
        if (duplicate) Text("Nama sudah digunakan.", color = MaterialTheme.colorScheme.error)
        Choice("Jenis", type, types) { type = types[it] }
        if (type == MERCHANT) Text("Catat penjualan di sini. Saat dana cair ke rekening sendiri, pilih Transfer.", color = muted)
        if (type != "Tunai") {
            LinkPicker(appId, accounts.filter { it.id != a.id }.mapNotNull { it.appId }) { appId = it }
        }
        Field("Saldo awal (Rp, opsional)", opening, true) { opening = it }
        Text("Gunakan saldo sebelum transaksi pertama yang dicatat. Kosongkan jika belum tahu.", color = muted)
        if (a.id != 0L) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Aktif", Modifier.weight(1f))
            Switch(active, { active = it })
        }
        Action("Simpan", name.isNotBlank() && !duplicate && !book.busy) {
            book.commit(a.copy(name = name.trim(), type = type, opening = opening.toLongOrNull(),
                active = active, appId = if (type == "Tunai") null else appId))
        }
    }
}

@Composable
fun EntryForm(book: Book, e: Entry, accounts: List<Account>) {
    val context = LocalContext.current
    var kind by remember { mutableStateOf(e.kind) }
    var source by remember { mutableLongStateOf(e.source) }
    var target by remember { mutableStateOf(e.target) }
    var amount by remember { mutableStateOf(if (e.amount == 0L) "" else e.amount.toString()) }
    var fee by remember { mutableStateOf(if (e.fee == 0L) "" else e.fee.toString()) }
    var category by remember { mutableStateOf(e.category) }
    var note by remember { mutableStateOf(e.note) }
    var date by remember { mutableStateOf(e.local()) }
    var confirm by remember { mutableStateOf(false) }
    val sources = accounts.filter { it.active || it.id == e.source }
    val targets = accounts.filter { (it.active || it.id == e.target) && it.id != source }
    val move = kind == Kind.MOVE
    val merchant = sources.any { it.id == source && it.type == MERCHANT }
    val sale = kind == Kind.IN && category == QRIS
    val draft = e.copy(source = source, target = if (move) target else null,
        amount = amount.toLongOrNull() ?: 0, fee = if (move || sale) fee.toLongOrNull() ?: 0 else 0,
        kind = kind, note = note.trim(), category = if (move) "" else category, time = date.toInstant().toEpochMilli())
    Form(book, if (book.reviewing != null) "Tinjau transaksi" else if (e.id == 0L) "Tambah transaksi" else "Ubah transaksi") {
        e.origin?.let { Text("Dari notifikasi $it · Periksa jenis, rekening, waktu, dan nominal.", color = green) }
        Row(Modifier.fillMaxWidth().background(tint, corners).padding(4.dp)) {
            Kind.entries.forEach { item ->
                Box(Modifier.weight(1f).background(if (item == kind) green else tint, corners)
                    .clickable { if (item != kind) { kind = item; category = ""; fee = "" } }.padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center) {
                    Text(item.label, color = if (item == kind) paper else muted)
                }
            }
        }
        Text(rupiah(draft.amount), fontSize = 32.sp, fontWeight = FontWeight.Medium)
        Field(when {
            sale -> "Total dibayar pelanggan (Rp)"
            move -> "Diterima tujuan (Rp)"
            else -> "Nominal (Rp)"
        }, amount, true) { amount = it }
        Choice(if (move) "Dari" else "Sumber dana", sources.first { it.id == source }.name, sources.map { it.name }) {
            source = sources[it].id
            if (target == source) target = null
        }
        if (move) {
            Choice("Ke rekening sendiri", targets.find { it.id == target }?.name ?: "Pilih tujuan", targets.map { it.name }) {
                target = targets[it].id
            }
            if (targets.isEmpty()) Text("Tambahkan rekening kedua di Pengaturan terlebih dahulu.", color = muted)
            Field("Biaya admin (Rp, opsional)", fee, true) { fee = it }
            if (merchant) Text("Pencairan tidak menambah pemasukan. Isi hanya biaya pencairan baru.", color = muted)
            else Text("Hanya biaya admin yang masuk pengeluaran.", color = muted)
            Text("Saldo asal berkurang " + rupiah(draft.amount + draft.fee), color = green)
        } else {
            val options = listOf("Tanpa kategori") + categories.filter {
                if (kind == Kind.IN) it in listOf("Gaji", QRIS, "Lainnya") else it != "Gaji" && it != QRIS
            }
            Choice("Kategori", category.ifEmpty { options.first() }, options) { category = if (it == 0) "" else options[it] }
            if (sale) {
                Field("Biaya layanan (Rp, opsional)", fee, true) { fee = it }
                if (draft.fee > 0 && draft.fee >= draft.amount)
                    Text("Biaya harus lebih kecil dari penjualan.", color = MaterialTheme.colorScheme.error)
                else Text("Saldo bertambah " + rupiah(draft.amount - draft.fee), color = green)
            }
            if (kind == Kind.IN && !merchant && accounts.any { it.type == MERCHANT && it.active })
                Text("Jika ini pencairan dari saldo usaha yang sudah dicatat, pilih Transfer dari rekening usaha.", color = muted)
        }
        Field("Catatan (opsional)", note) { note = it.take(160) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DateButton("", date.toLocalDate()) { date = date.with(it) }
            OutlinedButton({
                TimePickerDialog(context, { _, h, m -> date = date.withHour(h).withMinute(m).withSecond(0).withNano(0) },
                    date.hour, date.minute, true).show()
            }, shape = corners) { Text(date.format(clockFmt)) }
        }
        Action("Simpan", !book.busy && draft.valid()) { book.commit(draft) }
        if (e.id != 0L) TextButton({ confirm = true }) {
            Text("Hapus transaksi", color = MaterialTheme.colorScheme.error)
        }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Hapus transaksi?") },
        text = { Text("Saldo dan laporan akan dihitung kembali. Tindakan ini tidak bisa dibatalkan.") },
        confirmButton = { TextButton({ confirm = false; book.commit(e, true) }) { Text("Hapus") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Batal") } })
}
