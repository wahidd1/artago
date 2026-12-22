package id.artago.mobile

import android.app.DatePickerDialog
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.ui.platform.LocalConfiguration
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
            GlassButton({ expanded = true }, Modifier.fillMaxWidth(), enabled = options.isNotEmpty(), shape = corners) {
                Text(value, Modifier.weight(1f))
                Icon(Icons.Outlined.ArrowDropDown, null)
            }
            DropdownMenu(expanded, { expanded = false }, shape = corners, containerColor = paper.copy(alpha = .97f)) {
                options.forEachIndexed { i, name ->
                    DropdownMenuItem({ Text(name) }, { expanded = false; select(i) }, modifier = Modifier.liquid())
                }
            }
        }
    }
}

@Composable
fun DateButton(label: String, day: LocalDate, set: (LocalDate) -> Unit) {
    val context = LocalContext.current
    GlassButton({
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
    ModalBottomSheet(onDismissRequest = close, containerColor = paper.copy(alpha = .96f)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp).frost().padding(16.dp)) {
            Text("Pilih periode", fontSize = 22.sp, fontWeight = FontWeight.Medium)
            periods.forEachIndexed { i, title ->
                Row(Modifier.fillMaxWidth().liquid().clickable(interactionSource = null, indication = null) {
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp).frost(26).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIcon({ book.open(null) }, enabled = !book.busy) {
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
    }, Modifier.fillMaxWidth().liquid(), colors = glassFields(), label = { Text(label) }, singleLine = true, shape = corners,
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
            GlassSwitch(active, { active = it })
        }
        Action("Simpan", name.isNotBlank() && !duplicate && !book.busy) {
            book.commit(a.copy(name = name.trim(), type = type, opening = opening.toLongOrNull(),
                active = active, appId = if (type == "Tunai") null else appId))
        }
    }
}

@Composable
private fun Options(values: List<String>, selected: Int, change: (Int) -> Unit) {
    val scroll = rememberScrollState()
    Row(Modifier.fillMaxWidth().horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEachIndexed { i, value ->
            val chosen = selected == i
            val bring = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
            LaunchedEffect(chosen) { if (chosen) bring.bringIntoView() }
            val fill by androidx.compose.animation.animateColorAsState(if (chosen) green else tint, label = "choice")
            Box(Modifier.bringIntoViewRequester(bring).liquid().clip(corners).background(fill)
                .border(1.dp, if (chosen) green else line, corners).clickable(interactionSource = null, indication = null) { change(i) }
                .heightIn(min = 46.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Text(value, color = if (chosen) ink else Color.White, fontSize = 15.sp)
            }
        }
    }
}

@Composable
fun Pad(keyHeight: Dp, press: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        listOf("1","2","3","4","5","6","7","8","9","000","0","hapus").chunked(3).forEach { keys ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                keys.forEach { k ->
                    Box(Modifier.weight(1f).height(keyHeight).liquid().frost(18)
                        .semantics { if (k == "hapus") contentDescription = "Hapus digit" }
                        .combinedClickable(interactionSource = null, indication = null, onClick = { press(k) },
                            onLongClick = if (k == "hapus") ({ press("reset") }) else ({ })), contentAlignment = Alignment.Center) {
                        Text(if (k == "hapus") "⌫" else k, fontSize = if (k == "000") 20.sp else 25.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
        automatic = if (category != e.category) false else e.automatic,
        kind = kind, note = note.trim(), category = if (move) "" else category, time = date.toInstant().toEpochMilli())
    var details by remember { mutableStateOf(false) }
    var typingFee by remember { mutableStateOf(false) }
    var replace by remember { mutableStateOf(e.amount > 0) }
    val hasFee = sale || move
    val height = LocalConfiguration.current.screenHeightDp
    val keyHeight = ((height - 620) / 4).coerceIn(48, 66).dp
    val padClick: (String) -> Unit = { key ->
        val old = if (typingFee) fee else amount
        val next = keypad(if (replace && key != "hapus") "" else old, key)
        replace = false
        if (typingFee) fee = next else amount = next
    }
    val feeLabel = if (move) "Biaya admin" else "Biaya layanan"
    val title = if (book.reviewing != null) "Tinjau transaksi" else if (e.id == 0L) "Tambah transaksi" else "Ubah transaksi"
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            GlassIcon({ book.open(null) }, enabled = !book.busy) { Icon(Icons.Outlined.Close, "Tutup") }
            Text(title, Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Medium)
            if (e.id != 0L) GlassIcon({ confirm = true }) { Icon(Icons.Outlined.Delete, "Hapus transaksi", tint = coral) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val chooseKind: (Int) -> Unit = { position ->
                val next = Kind.entries[position]
                if (next != kind) {
                    kind = next; category = ""; fee = ""; typingFee = false
                    replace = amount.isNotBlank()
                }
            }
            LensRow(kind.ordinal, Kind.entries.size, chooseKind) { preview, _ ->
                Kind.entries.forEach { item ->
                    Box(Modifier.weight(1f).clip(corners).clickable(interactionSource = null, indication = null) { chooseKind(item.ordinal) }
                        .heightIn(min = 46.dp), contentAlignment = Alignment.Center) {
                        Text(item.label, color = if (item.ordinal == preview) green else Color.White, fontWeight = FontWeight.Medium)
                    }
                }
            }
            if (book.partner != null) Text("Dua notifikasi akan disimpan sebagai satu transfer.", color = green)
            if (e.merchantKey != null && kind == Kind.OUT) Text("Pilihan kategori dipakai lagi untuk " + e.merchantKey + ".", color = muted, fontSize = 13.sp)
            e.origin?.let { Text("Notifikasi · $it", color = green, fontSize = 13.sp) }
            Column(Modifier.fillMaxWidth().liquid().frost(24, true).clickable(interactionSource = null, indication = null) {
                typingFee = false; replace = amount.isNotBlank()
            }.padding(horizontal = 18.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(when {
                        move -> "Diterima tujuan"
                        sale -> "Dibayar pelanggan"
                        else -> "Nominal"
                    }, Modifier.weight(1f), color = if (typingFee) muted else green, fontSize = 14.sp)
                    Text("Reset", Modifier.liquid().clickable(interactionSource = null, indication = null, enabled = amount.isNotEmpty()) {
                        amount = ""; typingFee = false; replace = false
                    }.padding(6.dp), fontSize = 14.sp, color = if (amount.isNotEmpty()) green else muted)
                }
                Money(rupiah(draft.amount), 42, modifier = Modifier.fillMaxWidth())
                if (hasFee) {
                    HorizontalDivider(Modifier.padding(vertical = 6.dp), color = line)
                    Row(Modifier.fillMaxWidth().liquid().clickable(interactionSource = null, indication = null) {
                        typingFee = true; replace = fee.isNotBlank()
                    }.heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(feeLabel, Modifier.weight(1f), color = if (typingFee) green else Color.White)
                        Money(rupiah(draft.fee), 19, if (typingFee) green else Color.White)
                    }
                    if (sale && draft.fee > 0 && draft.fee >= draft.amount) Text("Biaya harus lebih kecil dari penjualan.", color = coral)
                    else Text(if (move) "Saldo asal berkurang " + rupiah(draft.amount + draft.fee)
                        else "Saldo bertambah " + rupiah(draft.amount - draft.fee), color = muted, fontSize = 14.sp)
                }
            }
            Text((if (move) "Dari" else "Sumber dana") + if (sources.size > 3) "  ·  Geser untuk memilih" else "", color = muted, fontSize = 14.sp)
            Options(sources.map { it.name }, sources.indexOfFirst { it.id == source }) {
                source = sources[it].id
                if (target == source) target = null
            }
            if (move) {
                Text(if (merchant) "Cairkan ke rekening sendiri" else "Ke rekening sendiri", color = muted, fontSize = 14.sp)
                if (targets.isEmpty()) Text("Tambahkan rekening kedua di Pengaturan.", color = coral)
                else Options(targets.map { it.name }, targets.indexOfFirst { it.id == target }) { target = targets[it].id }
            } else {
                val options = categories.filter {
                    if (kind == Kind.IN) it in listOf("Gaji", QRIS, "Lainnya") else it != "Gaji" && it != QRIS
                }
                Text("Kategori · opsional", color = muted, fontSize = 14.sp)
                Options(options, options.indexOf(category)) {
                    category = if (category == options[it]) "" else options[it]
                    typingFee = false; fee = ""; replace = false
                }
                if (book.reviewing != null && kind == Kind.IN && !merchant && accounts.any { it.type == MERCHANT && it.active })
                    Text("Untuk pencairan saldo usaha, pilih Transfer dari rekening usaha.", color = muted)
            }
            Row(Modifier.fillMaxWidth().liquid().frost(16).clickable(interactionSource = null, indication = null) { details = true }.padding(horizontal = 12.dp).heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(note.ifBlank { "+ Catatan" }, Modifier.weight(1f), color = green, maxLines = 1)
                Text((if (date.toLocalDate() == LocalDate.now()) "Hari ini" else date.format(dateFmt)) +
                    " · " + date.format(clockFmt), fontSize = 14.sp)
                Icon(Icons.Outlined.KeyboardArrowRight, "Ubah detail")
            }
            if (height < 680) Pad(keyHeight, padClick)
            Spacer(Modifier.height(2.dp))
        }
        if (height >= 680) {
            Spacer(Modifier.height(8.dp))
            Pad(keyHeight, padClick)
        }
        if (book.error.isNotBlank()) Text(book.error, color = coral)
        Spacer(Modifier.height(8.dp))
        Action(if (typingFee) "Selesai isi biaya" else "Simpan",
            !book.busy && (typingFee || draft.valid())) {
            if (typingFee) { typingFee = false; replace = amount.isNotBlank() }
            else book.commit(draft)
        }
    }
    if (details) ModalBottomSheet(onDismissRequest = { details = false }, containerColor = paper.copy(alpha = .97f),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(18.dp).frost().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Section("Detail transaksi")
            Field("Catatan", note) { note = it.take(160) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DateButton("", date.toLocalDate()) { date = date.with(it) }
                GlassButton({
                    TimePickerDialog(context, { _, h, m -> date = date.withHour(h).withMinute(m).withSecond(0).withNano(0) },
                        date.hour, date.minute, true).show()
                }, shape = corners) { Text(date.format(clockFmt)) }
            }
            Action("Selesai") { details = false }
        }
    }
    if (confirm) AlertDialog(modifier = Modifier.frost(28), containerColor = paper.copy(alpha = .94f), onDismissRequest = { confirm = false }, title = { Text("Hapus transaksi?") },
        text = { Text("Saldo dan laporan akan dihitung kembali. Tindakan ini tidak bisa dibatalkan.") },
        confirmButton = { GlassButton({ confirm = false; book.commit(e, true) }) { Text("Hapus") } },
        dismissButton = { GlassButton({ confirm = false }) { Text("Batal") } })
}
