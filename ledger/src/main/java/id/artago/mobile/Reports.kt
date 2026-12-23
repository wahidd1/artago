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

private val swatches = listOf(Color(0xFFDFEFEB), Color(0xFFEDA971), Color(0xFFFFBDA6), Color(0xFFD7CB92),
    Color(0xFF81B5AE), Color(0xFFD9BEC0), Color(0xFF7DA1A0), Color(0xFFE4C8B1))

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
                Text("Laporan", Modifier.weight(1f), fontSize = 23.sp, fontWeight = FontWeight.Medium)
                GlassButton({
                    book.toggleHidden()
                }) { Text(if (book.hidden) "Tampilkan saldo" else "Sembunyikan saldo") }
            }
            Spacer(Modifier.height(12.dp))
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
            Column(Modifier.fillMaxWidth().frost(28).padding(9.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Total pengeluaran", color = primaryAccent, fontSize = 14.sp)
                        Money(rupiah(data.expense), 34, modifier = Modifier.fillMaxWidth())
                    }
                    Text(data.period.caption(), Modifier.widthIn(max = 128.dp), color = primaryAccent, fontSize = 13.sp)
                }
                if (data.expense > 0L) SpendChart(data)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
    Panel(modifier.liquid(passive = true, radius = 24), padding = 15.dp, gap = 5.dp) {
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
    val hidden = LocalConceal.current
    Panel(padding = 14.dp, gap = 6.dp) {
        Section("Tren pengeluaran")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(bars[selected].range, Modifier.weight(1f), color = muted, fontSize = 14.sp)
            Money(rupiah(bars[selected].amount), 18, primaryAccent, Modifier.widthIn(max = 160.dp))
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
                    val fill by androidx.compose.animation.animateColorAsState(
                        if (highlight) ink else Color(0xFFCFDEDA), label = "selected bar")
                    Column(Modifier.width(width).liquid(radius = 12).clip(RoundedCornerShape(12.dp))
                        .clickable(interactionSource = null, indication = null) { selected = index }
                        .semantics { contentDescription = bar.range + if (hidden) "" else " " + rupiah(bar.amount) }
                        .padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.height(120.dp).fillMaxWidth().padding(horizontal = 4.dp),
                            contentAlignment = Alignment.BottomCenter) {
                            val ratio = if (hidden) .35f else bar.amount.toFloat() / top
                            val height = 12.dp + 104.dp * ratio * growth.value.coerceIn(0f, 1f)
                            Box(Modifier.widthIn(max = 46.dp).fillMaxWidth().height(height)
                                .bounceOnChange(highlight).background(Brush.verticalGradient(listOf(fill,
                                    if (highlight) Color(0xFF174948) else Color(0xFFADBFBC))), RoundedCornerShape(10.dp))
                                .border(1.dp, ink.copy(alpha = .22f), RoundedCornerShape(10.dp)))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(bar.label, color = if (highlight) ink else muted, fontSize = 12.sp,
                            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal)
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
    val first = data.groups.first()
    Glass {
        Section("Kategori pengeluaran")
        Row(Modifier.liquid().clickable(interactionSource = null, indication = null) { select(first) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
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
                Money(rupiah(first.amount), 20, primaryAccent)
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
