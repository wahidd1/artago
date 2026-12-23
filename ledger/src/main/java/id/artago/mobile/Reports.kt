package id.artago.mobile

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Reports(modifier: Modifier, book: Book, rows: List<Entry>, names: Map<Long,String>, today: LocalDate,
            mode: Int, custom: Period, listPadding: PaddingValues, change: (Int, Period) -> Unit) {
    val zone = ZoneId.systemDefault()
    val data = remember(rows, today, mode, custom, zone) { report(rows, mode, today, custom, zone) }
    var picker by remember { mutableStateOf(false) }
    var detail by remember(data) { mutableStateOf<SpendGroup?>(null) }
    val list = rememberLazyListState()
    LazyColumn(modifier.fillMaxWidth().testTag("report-list"), state = list, contentPadding = listPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            PageHeading("Laporan")
            val choose: (Int) -> Unit = { if (it == 3) picker = true else change(it, custom) }
            LensRow(mode, 4, choose) { preview, _ ->
                listOf("Hari ini", "Minggu", "Bulan", "Custom").forEachIndexed { i, label ->
                    Box(Modifier.weight(1f).clip(corners)
                        .clickable(interactionSource = null, indication = null) { choose(i) }
                        .heightIn(min = 44.dp), contentAlignment = Alignment.Center) {
                        Text(label, fontSize = 14.sp, color = if (i == preview) ink else primaryAccent)
                    }
                }
            }
        }
        item {
            Panel(padding = 16.dp, gap = 8.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Total pengeluaran", Modifier.weight(1f), fontSize = 14.sp, color = muted)
                    Text(data.period.caption(), Modifier.widthIn(max = 164.dp), color = muted, fontSize = 12.sp)
                }
                Money(rupiah(data.expense), 36, modifier = Modifier.fillMaxWidth())
                if (data.expense > 0L) SpendChart(data)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Summary(Modifier.weight(1f), "Pemasukan", rupiah(data.income), ink)
                Summary(Modifier.weight(1f), "Arus kas bersih", signed(data.net),
                    if (data.net < 0) Color(0xFF642C17) else ink)
            }
        }
        if (data.expense == 0L) item {
            Glass {
                Section("Belum ada pengeluaran")
                Text("Coba pilih periode lain untuk melihat tren dan kategori.", color = muted)
            }
        } else {
            item { Distribution(data) { detail = it } }
        }
    }
    if (picker) CustomDates(data.period, { picker = false }) { p -> picker = false; change(3, p) }
    detail?.let { group ->
        PanelSheet({ detail = null }) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Section(group.title)
                Text(data.period.caption(), color = muted)
                Money(rupiah(group.amount), 28, primaryAccent)
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), contentPadding = PaddingValues(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(group.entries, key = { it.id }) { entry ->
                        Glass(Modifier.liquid(radius = 22, rim = true).clickable(interactionSource = null, indication = null) { detail = null; book.open(entry) }) {
                            Metric(entry.note.ifBlank { names[entry.source].orEmpty() }, entry.outgoing, coral)
                            Text(names[entry.source].orEmpty() + " · " + entry.local().format(dateFmt) + " · " +
                                entry.local().format(clockFmt), color = muted, fontSize = 13.sp)
                        }
                    }
                }
                GlassButton({ detail = null }) { Text("Tutup") }
            }
        }
    }
}

@Composable
private fun Summary(modifier: Modifier, title: String, value: String, color: Color) {
    Panel(modifier.liquid(passive = true, radius = 24), padding = 16.dp, gap = 4.dp) {
        Text(title, fontSize = 14.sp, color = muted)
        Money(value, 20, color, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Metric(label: String, amount: Long, color: Color = foreground) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Money(rupiah(amount), 17, color, Modifier.widthIn(max = 160.dp))
    }
}

@Composable
private fun SpendChart(data: ReportData) {
    val bars = data.bars
    val peak = bars.indices.maxBy { bars[it].amount }
    var selected by remember(data) { mutableIntStateOf(peak) }
    val growth = remember(data) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(growth) { growth.animateTo(1f, androidx.compose.animation.core.spring(.82f, 230f)) }
    val top = bars[peak].amount.coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider(color = line)
        Text("Tren pengeluaran", fontWeight = FontWeight.Medium, fontSize = 16.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(bars[selected].range, Modifier.weight(1f), color = muted, fontSize = 14.sp)
            Money(rupiah(bars[selected].amount), 18, primaryAccent, Modifier.widthIn(max = 160.dp))
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val minWidth = if (bars.any { it.label.length > 3 }) 68.dp else 44.dp
            val visible = (maxWidth / minWidth).toInt().coerceIn(1, minOf(7, bars.size))
            val width = maxWidth / visible
            val scroll = rememberScrollState()
            val density = androidx.compose.ui.platform.LocalDensity.current
            LaunchedEffect(data, width, visible, density) {
                // Align to a whole column even when the peak is near the end.
                val first = (peak - visible / 2).coerceIn(0, bars.size - visible)
                scroll.scrollTo(first * with(density) { width.roundToPx() })
            }
            Row(Modifier.horizontalScroll(scroll)) {
                bars.forEachIndexed { index, bar ->
                    val highlight = index == selected
                    val selection = androidx.compose.animation.core.animateFloatAsState(
                        if (highlight) 1f else 0f, androidx.compose.animation.core.spring(.78f, 520f),
                        label = "selected bar")
                    Column(Modifier.width(width).liquid(radius = 12).clip(RoundedCornerShape(12.dp))
                        .clickable(interactionSource = null, indication = null) { selected = index }
                        .semantics { contentDescription = bar.range + " " + rupiah(bar.amount) }
                        .padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        // Animate the paint only. The touch columns never change size.
                        Canvas(Modifier.height(136.dp).fillMaxWidth().padding(horizontal = 4.dp)) {
                            repeat(4) { tick ->
                                val y = size.height * (1f - tick / 3f)
                                drawLine(ink.copy(alpha = .09f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                            }
                            val ratio = bar.amount.toFloat() / top
                            val h = (size.height * ratio * growth.value.coerceIn(0f, 1f)).coerceAtLeast(2.dp.toPx())
                            val w = minOf(size.width, 40.dp.toPx())
                            val pos = Offset((size.width - w) * .5f, size.height - h)
                            val radius = CornerRadius(minOf(h / 2f, w * .28f))
                            val factor = selection.value.coerceIn(0f, 1f)
                            val fill = Brush.horizontalGradient(listOf(
                                lerp(Color(0xFF91A9A7), Color(0xFF133F40), factor),
                                lerp(Color(0xFFC8D6D3), Color(0xFF104444), factor),
                                lerp(Color(0xFFDFE7E4), Color(0xFF0D3D3D), factor),
                                lerp(Color(0xFFB3C5C2), Color(0xFF0A3031), factor)),
                                pos.x, pos.x + w)
                            drawRoundRect(fill, pos, Size(w, h), radius)
                            drawRoundRect(ink.copy(alpha = .18f), pos, Size(w, h), radius, style = Stroke(1.dp.toPx()))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(bar.label, color = if (highlight) ink else muted, fontSize = 12.sp,
                            fontWeight = if (highlight) FontWeight.Medium else FontWeight.Normal)
                    }
                }
            }
        }
        HorizontalDivider(color = line)
        Metric("Rata-rata per hari", data.average)
    }
}

@Composable
private fun Distribution(data: ReportData, select: (SpendGroup) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Section("Kategori pengeluaran")
        Glass {
            data.groups.forEachIndexed { index, group ->
                val fraction = group.amount.toFloat() / data.expense
                val share = String.format(indonesia, "%.0f%%", fraction * 100)
                Row(Modifier.fillMaxWidth().liquid(radius = 16)
                    .clickable(interactionSource = null, indication = null) { select(group) }
                    .heightIn(min = 64.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FinanceIcon(movementIcon(Kind.OUT, group.title), primaryAccent, Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(group.title, Modifier.weight(1f), fontSize = 15.sp)
                            Text(share, Modifier.padding(horizontal = 8.dp), color = muted, fontSize = 12.sp)
                            Money(rupiah(group.amount), 16, modifier = Modifier.widthIn(max = 120.dp))
                        }
                        Box(Modifier.fillMaxWidth().height(4.dp).background(line, CircleShape)) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f))
                                .background(if (index == 0) Color(0xFFF0B284) else muted, CircleShape))
                        }
                    }
                    Icon(Icons.Outlined.KeyboardArrowRight, null, Modifier.padding(start = 8.dp).size(20.dp), tint = muted)
                }
            }
        }
    }
}
