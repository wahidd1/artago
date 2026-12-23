package id.artago.mobile

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import java.time.*

@Composable
fun OptionSheet(title: String, options: List<String>, selected: Int, close: () -> Unit, select: (Int) -> Unit) {
    GlassSheet(close) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Medium)
            GlassIcon(close) { Icon(Icons.Outlined.Close, "Tutup pilihan") }
        }
        options.forEachIndexed { index, option ->
            val active = index == selected
            Row(Modifier.fillMaxWidth().liquidFrost(18, strong = active)
                .clickable(interactionSource = null, indication = null) { select(index) }
                .heightIn(min = 50.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(option, Modifier.weight(1f), color = if (active) primaryAccent else foreground)
                if (active) Icon(Icons.Outlined.Check, "Terpilih", tint = primaryAccent)
            }
        }
    }
}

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
            if (expanded) OptionSheet(label, options, options.indexOf(value), { expanded = false }) {
                expanded = false
                select(it)
            }
        }
    }
}

@Composable
fun Form(book: Book, title: String, body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIcon({ book.open(null) }, enabled = !book.busy) {
                Icon(Icons.Outlined.ArrowBack, "Kembali")
            }
            Text(title, Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontSize = 20.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(54.dp))
        }
        Panel(gap = 14.dp) {
            body()
            if (book.error.isNotBlank()) Text(book.error, color = coral)
        }
    }
}

@Composable
fun Field(label: String, value: String, money: Boolean = false, update: (String) -> Unit) {
    OutlinedTextField(value, {
        if (!money || (it.length <= 12 && it.all { c -> c in '0'..'9' })) update(it.trimStartIfMoney(money))
    }, Modifier.fillMaxWidth().liquid(nativeDrag = true), colors = glassFields(), label = { Text(label) }, singleLine = true, shape = corners,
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIcon({ book.open(null) }, enabled = !book.busy) { Icon(Icons.Outlined.ArrowBack, "Kembali") }
            Text(if (a.id == 0L) "Tambah sumber dana" else "Ubah sumber dana",
                Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Medium)
            FinanceIcon(sourceIcon(type), modifier = Modifier.size(28.dp))
        }
        Panel {
            Field("Nama rekening atau dompet", name) { name = it.take(40) }
            if (duplicate) Text("Nama sudah digunakan.", color = coral)
            Choice("Jenis", type, types) { type = types[it] }
            if (type == MERCHANT) Text("Gunakan Transfer saat mencairkan dana ke rekening sendiri.", color = muted, fontSize = 13.sp)
            Field("Saldo awal (Rp, opsional)", opening, true) { opening = it }
            Text("Saldo sebelum transaksi pertama. Kosongkan jika belum tahu.", color = muted, fontSize = 13.sp)
        }
        if (type != "Tunai") {
            Section("Aplikasi sumber")
            LinkPicker(appId, accounts.filter { it.id != a.id }.mapNotNull { it.appId }) { appId = it }
        }
        if (a.id != 0L) Row(Modifier.fillMaxWidth().frost(20).padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("Rekening aktif", Modifier.weight(1f))
            GlassSwitch(active) { active = it }
        }
        if (book.error.isNotBlank()) Text(book.error, color = coral)
        Action("Simpan", name.isNotBlank() && !duplicate && !book.busy) {
            book.commit(a.copy(name = name.trim(), type = type, opening = opening.toLongOrNull(),
                active = active, appId = if (type == "Tunai") null else appId))
        }
    }
}

@Composable
private fun Options(values: List<String>, selected: Int, change: (Int) -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEachIndexed { i, value ->
            val chosen = selected == i
            val fill by androidx.compose.animation.animateColorAsState(if (chosen) primaryAccent else tint, label = "choice")
            Box(Modifier.liquid(gap = 6.dp, radius = 16, rim = true).clip(corners).background(fill)
                .clickable(interactionSource = null, indication = null) { change(i) }
                .heightIn(min = 42.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                Text(value, color = if (chosen) onAccent else foreground, fontSize = 15.sp)
            }
        }
    }
}

@Composable
fun Pad(keyHeight: Dp, press: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().frost(28).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("1","2","3","4","5","6","7","8","9","000","0","hapus").chunked(3).forEach { keys ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                keys.forEach { k ->
                    Box(Modifier.weight(1f).height(keyHeight).liquid(radius = 30, gap = 6.dp).background(smoke, androidx.compose.foundation.shape.CircleShape)
                        .semantics { if (k == "hapus") contentDescription = "Hapus digit" }
                        .combinedClickable(interactionSource = null, indication = null, onClick = { press(k) },
                            onLongClick = if (k == "hapus") ({ press("reset") }) else ({ })), contentAlignment = Alignment.Center) {
                        if (k == "hapus") FinanceIcon(R.drawable.artago_backspace, ink)
                        else Text(k, color = ink, fontSize = if (k == "000") 20.sp else 25.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryForm(book: Book, e: Entry, accounts: List<Account>) {
    var kind by remember { mutableStateOf(e.kind) }
    var source by remember { mutableLongStateOf(e.source) }
    var target by remember { mutableStateOf(e.target) }
    var main by remember { mutableStateOf(AmountEdit(if (e.amount == 0L) "" else e.amount.toString(), replace = e.amount > 0)) }
    var cost by remember { mutableStateOf(AmountEdit(if (e.fee == 0L) "" else e.fee.toString())) }
    val amount = main.digits
    val fee = cost.digits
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
    val hasFee = sale || move
    val height = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp().value.toInt() }
    val keyHeight = ((height - 640) / 4).coerceIn(48, 58).dp
    val padClick: (String) -> Unit = { key ->
        if (typingFee) cost = cost.press(key) else main = main.press(key)
    }
    val feeLabel = if (move) "Biaya admin" else "Biaya layanan"
    val title = if (book.reviewing != null) "Tinjau transaksi" else if (e.id == 0L) "Tambah transaksi" else "Ubah transaksi"
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            GlassIcon({ book.open(null) }, enabled = !book.busy) { Icon(Icons.Outlined.Close, "Tutup") }
            Text(title, Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontSize = 20.sp, fontWeight = FontWeight.Medium)
            if (e.id == 0L) Spacer(Modifier.width(54.dp))
            if (e.id != 0L) GlassIcon({ confirm = true }) { Icon(Icons.Outlined.Delete, "Hapus transaksi", tint = coral) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val chooseKind: (Int) -> Unit = { position ->
                val next = Kind.entries[position]
                if (next != kind) {
                    kind = next; category = ""; cost = AmountEdit(); typingFee = false
                }
            }
            LensRow(kind.ordinal, Kind.entries.size, chooseKind) { preview, _ ->
                Kind.entries.forEach { item ->
                    Box(Modifier.weight(1f).clip(corners).clickable(interactionSource = null, indication = null) { chooseKind(item.ordinal) }
                        .heightIn(min = 46.dp), contentAlignment = Alignment.Center) {
                        Text(item.label, color = if (item.ordinal == preview) ink else primaryAccent, fontWeight = FontWeight.Medium)
                    }
                }
            }
            if (book.partner != null) Text("Dua notifikasi akan disimpan sebagai satu transfer.", color = primaryAccent)
            if (e.merchantKey != null && kind == Kind.OUT) Text("Pilihan kategori dipakai lagi untuk " + e.merchantKey + ".", color = muted, fontSize = 13.sp)
            e.origin?.let { Text("Notifikasi · $it", color = primaryAccent, fontSize = 13.sp) }
            Panel(Modifier.liquid(passive = true, radius = 24), padding = 14.dp, gap = 2.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(when {
                        move -> "Diterima tujuan"
                        sale -> "Dibayar pelanggan"
                        else -> "Nominal"
                    }, Modifier.weight(1f).liquid().clickable(interactionSource = null, indication = null) {
                        typingFee = false; main = main.at(main.cursor)
                    }, color = if (typingFee) muted else primaryAccent, fontSize = 14.sp)
                    Text("Reset", Modifier.liquid(amount.isNotEmpty()).clickable(interactionSource = null, indication = null, enabled = amount.isNotEmpty()) {
                        main = AmountEdit(); typingFee = false
                    }.padding(6.dp), fontSize = 14.sp, color = if (amount.isNotEmpty()) primaryAccent else muted)
                }
                AmountInput(main, 42, Modifier.fillMaxWidth(), active = !typingFee) { main = it; typingFee = false }
                if (hasFee) {
                    HorizontalDivider(Modifier.padding(vertical = 6.dp), color = line)
                    Row(Modifier.fillMaxWidth().heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(feeLabel, Modifier.weight(1f).liquid().clickable(interactionSource = null, indication = null) {
                            typingFee = true; cost = cost.at(cost.cursor)
                        }.padding(vertical = 10.dp), color = if (typingFee) primaryAccent else muted)
                        AmountInput(cost, 19, Modifier.widthIn(max = 160.dp), active = typingFee,
                            color = if (typingFee) primaryAccent else muted) { cost = it; typingFee = true }
                    }
                    if (sale && draft.fee > 0 && draft.fee >= draft.amount) Text("Biaya harus lebih kecil dari penjualan.", color = coral)
                    else Text(if (move) "Saldo asal berkurang " + rupiah(draft.amount + draft.fee)
                        else "Saldo bertambah " + rupiah(draft.amount - draft.fee), color = muted, fontSize = 14.sp)
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 3.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val chooseSource: (Int) -> Unit = {
                    source = sources[it].id
                    if (target == source) target = null
                }
                val sourceIndex = sources.indexOfFirst { it.id == source }
                val targetIndex = targets.indexOfFirst { it.id == target }
                val compactTransfer = move && sources.size > 3
                if (compactTransfer) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f)) {
                            Choice("Dari", sources.getOrNull(sourceIndex)?.name ?: "Pilih rekening",
                                sources.map { it.name }, chooseSource)
                        }
                        Box(Modifier.weight(1f)) {
                            Choice("Ke rekening sendiri", targets.getOrNull(targetIndex)?.name ?: "Pilih rekening",
                                targets.map { it.name }) { target = targets[it].id }
                        }
                    }
                } else {
                    Text(if (move) "Dari" else "Sumber dana", color = muted, fontSize = 14.sp)
                    Options(sources.map { it.name }, sourceIndex, chooseSource)
                }
                if (move) {
                    if (!compactTransfer) {
                        Text(if (merchant) "Cairkan ke rekening sendiri" else "Ke rekening sendiri", color = muted, fontSize = 14.sp)
                        if (targets.isEmpty()) Text("Tambahkan rekening kedua di Pengaturan.", color = coral)
                        else Options(targets.map { it.name }, targetIndex) { target = targets[it].id }
                    }
                } else {
                    val options = categories.filter {
                        if (kind == Kind.IN) it in listOf("Gaji", QRIS, "Lainnya") else it != "Gaji" && it != QRIS
                    }
                    Text("Kategori · opsional", color = muted, fontSize = 14.sp)
                    Options(options, options.indexOf(category)) {
                        category = if (category == options[it]) "" else options[it]
                        typingFee = false; cost = AmountEdit()
                    }
                    if (book.reviewing != null && kind == Kind.IN && !merchant && accounts.any { it.type == MERCHANT && it.active })
                        Text("Untuk pencairan saldo usaha, pilih Transfer dari rekening usaha.", color = muted)
                }
                Row(Modifier.fillMaxWidth().liquidFrost(22).clickable(interactionSource = null, indication = null) { details = true }.padding(horizontal = 12.dp).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(note.ifBlank { "+ Catatan" }, Modifier.weight(1f), color = primaryAccent, maxLines = 1)
                    Text((if (date.toLocalDate() == LocalDate.now()) "Hari ini" else date.format(dateFmt)) +
                        " · " + date.format(clockFmt), fontSize = 14.sp)
                    Icon(Icons.Outlined.KeyboardArrowRight, "Ubah detail")
                }
            }
            Spacer(Modifier.height(1.dp))
            Pad(keyHeight, padClick)
        }
        if (book.error.isNotBlank()) Text(book.error, color = coral)
        Spacer(Modifier.height(8.dp))
        Action(if (typingFee) "Selesai isi biaya" else "Simpan",
            !book.busy && (typingFee || draft.valid())) {
            if (typingFee) { typingFee = false; main = main.at(main.cursor) }
            else book.commit(draft)
        }
    }
    if (details) GlassSheet({ details = false }) {
        Section("Detail transaksi")
        Field("Catatan", note) { note = it.take(160) }
        var timeOpen by remember { mutableStateOf(false) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DateButton("", date.toLocalDate()) { date = date.with(it) }
            GlassButton({ timeOpen = true }) { Text(date.format(clockFmt)) }
        }
        if (timeOpen) {
            val time = rememberTimePickerState(date.hour, date.minute, is24Hour = true)
            ArtagoDialog(onDismissRequest = { timeOpen = false }, title = { Text("Waktu transaksi") },
                text = { TimeInput(time) },
                confirmButton = { GlassButton({
                    date = date.withHour(time.hour).withMinute(time.minute).withSecond(0).withNano(0)
                    timeOpen = false
                }, primary = true) { Text("Terapkan") } },
                dismissButton = { GlassButton({ timeOpen = false }) { Text("Batal") } })
        }
        Action("Selesai") { details = false }
    }
    if (confirm) ArtagoDialog(onDismissRequest = { confirm = false }, title = { Text("Hapus transaksi?") },
        text = { Text("Saldo dan laporan akan dihitung kembali. Tindakan ini tidak bisa dibatalkan.") },
        confirmButton = { GlassButton({ confirm = false; book.commit(e, true) }) { Text("Hapus") } },
        dismissButton = { GlassButton({ confirm = false }) { Text("Batal") } })
}
