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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

private val swatches = listOf(green, Color(0xFFA9B5FF), coral, Color(0xFFFFD38B),
    Color(0xFF7FD4FF), Color(0xFFE9ACFA), Color(0xFF9CE7AB), Color(0xFFFF93C3))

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
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Laporan", Modifier.weight(1f), fontSize = 28.sp, fontWeight = FontWeight.Medium)
                GlassButton({
                    book.hidden = !book.hidden
                    book.options.hidden = book.hidden
                }) { Text(if (book.hidden) "Tampilkan saldo" else "Sembunyikan saldo") }
            }
            Spacer(Modifier.height(12.dp))
            val choose: (Int) -> Unit = { if (it == 3) picker = true else change(it, custom) }
            LensRow(mode, 4, choose) { preview, _ ->
                listOf("Hari ini", "Minggu", "Bulan", "Custom").forEachIndexed { i, label ->
                    Box(Modifier.weight(1f).clip(corners)
                        .clickable(interactionSource = null, indication = null) { choose(i) }
                        .heightIn(min = 44.dp), contentAlignment = Alignment.Center) {
                        Text(label, fontSize = 14.sp, color = if (i == preview) green else Color.White)
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().liquidFrost(26, strong = true, passive = true).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(data.period.caption(), color = green)
                Text("Total pengeluaran", color = Color.White)
                Money(rupiah(data.expense), 36, modifier = Modifier.fillMaxWidth())
                Compare(data)
                HorizontalDivider(color = line)
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Summary(Modifier.weight(1f), "Pemasukan", rupiah(data.income), green)
                    Summary(Modifier.weight(1f), "Arus kas bersih", signed(data.net), if (data.net < 0) coral else Color.White)
                }
            }
        }
        if (data.expense == 0L) item {
            Glass {
                Section("Belum ada pengeluaran")
                Text("Coba pilih periode lain untuk melihat tren dan kategori.", color = muted)
            }
        } else {
            item { SpendChart(data) }
            item { Distribution(data) { detail = it } }
        }
        item {
            Text("Semua rekening · Transfer internal dan penyesuaian saldo tidak masuk arus kas. Biaya layanan dan admin masuk pengeluaran.",
                color = muted, fontSize = 13.sp)
        }
    }
    if (picker) CustomDates(data.period, { picker = false }) { p -> picker = false; change(3, p) }
    detail?.let { group ->
        ModalBottomSheet(onDismissRequest = { detail = null }, containerColor = paper.copy(alpha = .95f)) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Section(group.title)
                Text(data.period.caption(), color = muted)
                Money(rupiah(group.amount), 28, green)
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
    Column(modifier) {
        Text(title, fontSize = 14.sp, color = muted)
        Money(value, 20, color, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Metric(label: String, amount: Long, color: Color = Color.White) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Money(rupiah(amount), 17, color, Modifier.widthIn(max = 160.dp))
    }
}

@Composable
private fun Compare(data: ReportData) {
    val prior = data.priorExpense
    if (prior == null) {
        Text("Belum ada catatan pembanding untuk " + data.previous.caption(), color = muted, fontSize = 14.sp)
    } else {
        val difference = data.expense - prior
        val percent = if (prior == 0L) "" else " (" +
            String.format(indonesia, "%.1f", abs(difference) * 100.0 / prior) + "%)"
        val label = when {
            difference == 0L -> "Sama dengan periode sebelumnya"
            difference > 0 -> "Naik " + rupiah(difference) + percent
            else -> "Turun " + rupiah(-difference) + percent
        }
        Text(visibleAmount(label), color = if (difference > 0) coral else green, fontSize = 15.sp)
        Text(data.previous.caption() + " · " + visibleAmount(rupiah(prior)), color = muted, fontSize = 13.sp)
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
    val hidden = Conceal.current
    Glass {
        Section("Tren pengeluaran")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(bars[selected].range, Modifier.weight(1f), color = muted, fontSize = 14.sp)
            Money(rupiah(bars[selected].amount), 18, green, Modifier.widthIn(max = 160.dp))
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val minWidth = if (bars.any { it.label.length > 3 }) 64.dp else 40.dp
            val width = maxOf(minWidth, maxWidth / bars.size)
            val scroll = rememberScrollState()
            val density = androidx.compose.ui.platform.LocalDensity.current
            LaunchedEffect(data, width) {
                scroll.scrollTo(with(density) { (width * peak - (maxWidth - width) / 2).roundToPx() }.coerceAtLeast(0))
            }
            Row(Modifier.horizontalScroll(scroll)) {
                bars.forEachIndexed { index, bar ->
                    val highlight = index == selected
                    val height = if (bar.amount == 0L) 3.dp else maxOf(7.dp, 98.dp * (bar.amount.toFloat() / top))
                    Column(Modifier.width(width).liquid(radius = 12).clip(RoundedCornerShape(12.dp))
                        .background(if (highlight) tint else Color.Transparent)
                        .clickable(interactionSource = null, indication = null) { selected = index }
                        .semantics { contentDescription = bar.range + if (hidden) "" else " " + rupiah(bar.amount) }
                        .padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.height(100.dp), contentAlignment = Alignment.BottomCenter) {
                            Box(Modifier.width(18.dp).height(height).bounceOnChange(highlight).graphicsLayer {
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 1f)
                                scaleY = growth.value
                            }.background(Brush.verticalGradient(
                                if (highlight) listOf(green, Color(0xFF28A8AF)) else listOf(Color(0xFF99B8EA), Color(0x664D72AD))
                            ), RoundedCornerShape(7.dp)))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(bar.label, color = if (highlight) green else muted, fontSize = 12.sp)
                    }
                }
            }
        }
        Text(if (bars.size > 8) "Geser grafik dan ketuk batang untuk rincian." else "Ketuk batang untuk melihat nominal.",
            fontSize = 12.sp, color = muted)
        HorizontalDivider(color = line)
        Metric("Rata-rata per hari", data.average)
    }
}

@Composable
private fun Distribution(data: ReportData, select: (SpendGroup) -> Unit) {
    val first = data.groups.first()
    Glass {
        Section("Kategori pengeluaran")
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(104.dp).bounceOnChange(data.period), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(88.dp)) {
                    var start = -90f
                    data.groups.forEachIndexed { index, group ->
                        val angle = group.amount.toFloat() / data.expense * 360f
                        drawArc(swatches[index % swatches.size], start,
                            if (data.groups.size == 1) 360f else angle - minOf(2f, angle * .1f),
                            useCenter = false, style = Stroke(13.dp.toPx()))
                        start += angle
                    }
                }
                Text(String.format(indonesia, "%.0f%%", first.amount * 100.0 / data.expense),
                    fontWeight = FontWeight.Medium, fontSize = 19.sp)
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text("Porsi terbesar", color = muted, fontSize = 13.sp)
                Text(first.title, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                Money(rupiah(first.amount), 20, green)
            }
        }
        data.groups.forEachIndexed { index, group ->
            HorizontalDivider(color = line)
            Row(Modifier.fillMaxWidth().liquid().clickable(interactionSource = null, indication = null) { select(group) }.heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(swatches[index % swatches.size], CircleShape))
                Spacer(Modifier.width(10.dp))
                Text(group.title, Modifier.weight(1f), fontSize = 15.sp)
                Money(rupiah(group.amount), 16, modifier = Modifier.widthIn(max = 150.dp))
                Text("  ›", color = muted, fontSize = 20.sp)
            }
        }
    }
}
