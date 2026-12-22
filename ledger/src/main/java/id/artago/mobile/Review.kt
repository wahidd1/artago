package id.artago.mobile

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.time.*

private fun Suggestion.title(names: Map<Long, String>): String {
    val source = names[account] ?: appId
    return when {
        destinationId != null -> source + " → " + names[destinationId].orEmpty()
        merchantKey != null -> "$merchantKey · $source"
        kind == Kind.MOVE -> "$source · Transfer"
        else -> source + " · " + kind.label
    }
}

@Composable
fun InboxStack(items: List<Suggestion>, names: Map<Long,String>, open: () -> Unit) {
    val depth = (items.size - 1).coerceIn(0, 2)
    val first = items.first()
    Box(Modifier.fillMaxWidth().liquid(radius = 22).clickable(interactionSource = null, indication = null, onClick = open)) {
        for (layer in depth downTo 1) {
            Box(Modifier.align(Alignment.BottomCenter).padding(horizontal = (layer * 13).dp,
                vertical = ((depth - layer) * 7).dp).fillMaxWidth().height(44.dp)
                .frost(20).background(Color(0xFF203C53)))
        }
        Row(Modifier.padding(bottom = (depth * 7).dp).fillMaxWidth().frost(22, true)
            .background(Color(0xFF174753).copy(alpha = .87f)).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(green, CircleShape), contentAlignment = Alignment.Center) {
                Text(items.size.toString(), color = ink, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Perlu ditinjau", fontWeight = FontWeight.Medium, fontSize = 17.sp)
                Text(first.title(names), maxLines = 1, overflow = TextOverflow.Ellipsis, color = muted, fontSize = 13.sp)
            }
            Text("Lihat semua", color = green, fontSize = 14.sp)
            Icon(Icons.Outlined.KeyboardArrowRight, null, tint = green)
        }
    }
}

@Composable
fun ReviewList(book: Book, pending: List<Suggestion>, names: Map<Long,String>, rows: List<Entry>,
               active: List<Account>, state: LazyListState, close: () -> Unit) {
    var expanded by remember { mutableStateOf<String?>(null) }
    var selecting by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf(setOf<String>()) }
    var target by remember { mutableStateOf<Long?>(null) }
    var confirm by remember { mutableStateOf<ReviewBatch?>(null) }
    val selected = pending.filter { it.token in chosen }
    val targetOptions = active.filter { a -> selected.none { it.account == a.id } }
    val destination = targetOptions.firstOrNull { it.id == target }?.id
    val requiresTarget = selected.any { it.kind == Kind.MOVE && it.destinationId == null }
    val allMoves = selected.all { it.kind == Kind.MOVE }
    val compatible = !requiresTarget || selected.all { it.destinationId == null || it.destinationId == destination }
    val allowed = compatible && selected.isNotEmpty() && (!requiresTarget || (allMoves && destination != null)) &&
        selected.none { s -> s.kind == Kind.IN && s.own == true || active.none { it.id == s.account } } &&
        selected.none { s -> s.pairWith(pending) != null || rows.any { s.matchesTransfer(it) } }
    fun reset() {
        selecting = false
        expanded = null
        chosen = emptySet()
        target = null
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassIcon(close) { Icon(Icons.Outlined.ArrowBack, "Kembali") }
            Text("Tinjauan · " + pending.size, Modifier.weight(1f), fontSize = 21.sp, fontWeight = FontWeight.Medium)
            if (pending.isNotEmpty()) GlassButton({
                if (selecting) reset() else { selecting = true; expanded = null }
            }) { Text(if (selecting) "Batal" else "Pilih") }
        }
        if (pending.isEmpty()) {
            Glass {
                Section("Semua sudah ditinjau")
                GlassButton(close) { Text("Kembali ke Beranda") }
            }
        } else {
            if (selecting) Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${selected.size} dipilih", Modifier.weight(1f), color = muted)
                GlassButton({
                    chosen = if (selected.size == pending.size) emptySet() else pending.map { it.token }.toSet()
                    target = null
                }) { Text(if (selected.size == pending.size) "Kosongkan" else "Pilih semua") }
            }
            LazyColumn(Modifier.weight(1f), state = state, verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 6.dp)) {
                items(pending, key = { it.token }) { s ->
                    val opened = expanded == s.token
                    val checked = s.token in chosen
                    val time = Instant.ofEpochMilli(s.time).atZone(ZoneId.systemDefault())
                    val color = when (s.kind) { Kind.IN -> green; Kind.MOVE -> Color(0xFFB7C7FF); Kind.OUT -> coral }
                    Column(Modifier.fillMaxWidth().bounceOnChange(checked).frost(22, checked || opened).animateContentSize()) {
                        Row(Modifier.fillMaxWidth().liquid().clickable(interactionSource = null, indication = null) {
                            if (selecting) {
                                chosen = if (checked) chosen - s.token else chosen + s.token
                                target = null
                            } else expanded = if (opened) null else s.token
                        }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (selecting) Checkbox(checked, null, Modifier.bounceOnChange(checked).frost(12),
                                colors = CheckboxDefaults.colors(checkedColor = green, uncheckedColor = muted, checkmarkColor = ink))
                            else Box(Modifier.size(36.dp).background(color.copy(alpha = .15f), CircleShape),
                                contentAlignment = Alignment.Center) {
                                Text(when(s.kind) { Kind.IN -> "↙"; Kind.MOVE -> "⇄"; Kind.OUT -> "↗" }, color = color)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1.35f)) {
                                Text(s.title(names), maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                Text(time.format(dateFmt) + " · " + time.format(clockFmt), color = muted, fontSize = 12.sp)
                                if (s.own == true) Text("Nama pemilik cocok", color = green, fontSize = 12.sp)
                            }
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Money(rupiah(s.amount), 16, color)
                                if (!selecting) Icon(if (opened) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown, "Detail", tint = muted)
                            }
                        }
                        if (s.own == true && !selecting && active.any { it.id == s.account }) {
                            QuickConfirm(book, s, pending, active, rows)
                        }
                        if (opened && !selecting) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
                            HorizontalDivider(color = line)
                            ReviewActions(book, s, pending, names, rows, active)
                        }
                    }
                }
            }
            if (selecting && selected.isNotEmpty()) {
                if (allMoves && requiresTarget) Choice("Tujuan untuk semua transfer",
                    names[destination] ?: "Pilih rekening", targetOptions.map { it.name }) { target = targetOptions[it].id }
                if (!allowed) Text(if (requiresTarget && allMoves && destination == null) "Pilih tujuan yang sama untuk transfer ini."
                    else "Tinjau terpisah jika ada pasangan, rekening belum jelas, atau transfer sudah dicatat.",
                    fontSize = 13.sp, color = muted)
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton({ confirm = ReviewBatch(selected, true) }, Modifier.weight(1f), enabled = !book.busy) {
                        Text("Buang (${selected.size})", color = coral)
                    }
                    GlassButton({ confirm = ReviewBatch(selected, false, if (requiresTarget) destination else null) },
                        Modifier.weight(1f), primary = true, enabled = allowed && !book.busy) { Text("Simpan (${selected.size})") }
                }
                if (book.error.isNotEmpty()) Text(book.error, color = coral)
            }
        }
    }
    confirm?.let { batch ->
        val verb = if (batch.discard) "Buang" else "Simpan"
        AlertDialog(modifier = Modifier.frost(28), containerColor = paper.copy(alpha = .94f), onDismissRequest = { confirm = null }, title = { Text("$verb ${batch.items.size} saran?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (batch.discard) Text("Catatan yang sudah disimpan tidak berubah. Saran yang dibuang tidak dapat dipulihkan.")
                    else {
                        Text("Periksa rekening, jenis, dan nominal. Biaya tidak ditambahkan otomatis.")
                        batch.items.forEach { s ->
                            val e = requireNotNull(batch.entry(s))
                            Text(e.kind.label + " · " + names[e.source] + (e.target?.let { " → " + names[it] } ?: "") +
                                " · " + visibleAmount(rupiah(e.amount)), Modifier.padding(top = 8.dp))
                        }
                    }
                }
            },
            confirmButton = { GlassButton({
                confirm = null
                book.commit(batch) { reset() }
            }) { Text(verb) } },
            dismissButton = { GlassButton({ confirm = null }) { Text("Batal") } })
    }
}

@Composable
private fun QuickConfirm(book: Book, s: Suggestion, pending: List<Suggestion>, active: List<Account>, rows: List<Entry>) {
    val pair = remember(s, pending, active) { s.partnerIn(pending, active) }
    val accounts = active.filter { it.id != s.account }
    val incoming = s.kind == Kind.IN
    val similar = rows.firstOrNull { s.matchesTransfer(it) ||
        (it.amount == s.amount && kotlin.math.abs(it.time - s.time) <= 3600000 &&
            (it.source == s.account || it.target == s.account)) }
    val preselected = s.destinationId ?: pair?.account ?: accounts.singleOrNull()?.id
    var choice by remember(s.token, preselected) { mutableStateOf(preselected) }
    val account = accounts.find { it.id == choice }
    val matching = pair?.takeIf { it.account == choice }
    var menu by remember { mutableStateOf(false) }
    var warn by remember { mutableStateOf(false) }
    val action = account?.let { QuickTransfer(s, it.id, matching) }
    Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
        if (accounts.isEmpty()) {
            Text("Tambahkan rekening kedua di Pengaturan.", color = muted, fontSize = 13.sp)
            return@Column
        }
        if (matching != null) Text("Gabungkan dua notifikasi jadi satu transfer.", color = green, fontSize = 13.sp)
        if (similar != null) Text("Ada transaksi serupa. Periksa sebelum menyimpan.", color = coral, fontSize = 13.sp)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                GlassButton({ menu = true }, Modifier.fillMaxWidth(), shape = corners,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
                    Text((if (incoming) "Dari " else "Ke ") + (account?.name ?: "Pilih rekening"), Modifier.weight(1f))
                    Icon(Icons.Outlined.ArrowDropDown, null)
                }
                DropdownMenu(menu, { menu = false }, shape = corners, containerColor = paper.copy(alpha = .97f)) {
                    accounts.forEach { a ->
                        DropdownMenuItem({ Text(a.name) }, { choice = a.id; menu = false }, modifier = Modifier.liquid())
                    }
                }
            }
            GlassButton({
                if (similar != null) warn = true else if (action != null) book.commit(action)
            }, Modifier.weight(1f), primary = true, enabled = action != null && !book.busy, shape = corners,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
                Text("Konfirmasi transfer")
            }
        }
        if (book.error.isNotBlank()) Text(book.error, color = coral)
    }
    if (warn && action != null && similar != null) {
        AlertDialog(modifier = Modifier.frost(28), containerColor = paper.copy(alpha = .94f), onDismissRequest = { warn = false }, title = { Text("Transaksi berbeda?") },
            text = { Text("Ada catatan " + visibleAmount(rupiah(similar.amount)) + " pada " +
                similar.local().format(dateFmt) + " pukul " + similar.local().format(clockFmt) +
                ". Simpan hanya jika ini transfer lain.") },
            confirmButton = { GlassButton({ warn = false; book.commit(action) }) { Text("Simpan transfer baru") } },
            dismissButton = { GlassButton({ warn = false }) { Text("Batal") } })
    }
}
