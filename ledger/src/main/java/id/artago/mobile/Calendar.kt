package id.artago.mobile

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter

private val calendarMonth = DateTimeFormatter.ofPattern("MMMM yyyy", indonesia)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarSheet(close: () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = close, containerColor = paper.copy(alpha = .97f),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        dragHandle = { Box(Modifier.padding(vertical = 12.dp).size(42.dp, 4.dp).background(line, CircleShape)) }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp), content = body)
    }
}

@Composable
fun PeriodPicker(mode: Int, range: Period, close: () -> Unit, apply: (Int, Period) -> Unit) {
    var manual by remember { mutableStateOf(mode == 3) }
    if (manual) {
        CustomDates(range, close) { apply(3, it) }
        return
    }
    CalendarSheet(close) {
        Section("Pilih periode")
        Column(Modifier.fillMaxWidth().frost()) {
            periods.forEachIndexed { i, title ->
                Row(Modifier.fillMaxWidth().liquid().clickable(interactionSource = null, indication = null) {
                    if (i == 3) manual = true else apply(i, range)
                }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f))
                    if (i == mode) Icon(Icons.Outlined.Check, null, tint = green)
                    if (i == 3) Icon(Icons.Outlined.DateRange, null, tint = muted)
                }
                if (i < 3) HorizontalDivider(color = line)
            }
        }
    }
}

@Composable
fun DateButton(label: String, day: LocalDate, set: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    GlassButton({ open = true }) { Text(label + day.format(dateFmt)) }
    if (open) CalendarSheet({ open = false }) {
        Section("Tanggal transaksi")
        var month by remember { mutableStateOf(YearMonth.from(day)) }
        MonthGrid(month, Period(day, day), { month = it }) {
            open = false
            set(it)
        }
    }
}

internal fun selectDate(range: Period, day: LocalDate, editingEnd: Boolean): Period =
    if (!editingEnd) Period(day, day)
    else Period(minOf(day, range.from), maxOf(day, range.from))

@Composable
fun CustomDates(range: Period, close: () -> Unit, apply: (Period) -> Unit) {
    var dates by remember { mutableStateOf(range) }
    var end by remember { mutableStateOf(false) }
    var month by remember { mutableStateOf(YearMonth.from(range.from)) }
    CalendarSheet(close) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Periode custom", Modifier.weight(1f), fontSize = 23.sp, fontWeight = FontWeight.Medium)
            GlassIcon(close) { Icon(Icons.Outlined.Close, "Tutup kalender") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(false, true).forEach { last ->
                val day = if (last) dates.to else dates.from
                val active = last == end
                Column(Modifier.weight(1f).liquid().bounceOnChange(active).frost(18, active)
                    .clickable(interactionSource = null, indication = null) {
                        end = last
                        month = YearMonth.from(day)
                    }.padding(13.dp)) {
                    Text(if (last) "Sampai" else "Dari", color = if (active) green else muted, fontSize = 13.sp)
                    Text(day.format(dateFmt), fontWeight = FontWeight.Medium, fontSize = 16.sp)
                }
            }
        }
        MonthGrid(month, dates, { month = it }) {
            dates = selectDate(dates, it, end)
            end = !end
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (end) "Pilih akhir atau terapkan satu hari" else "Pilih tanggal awal",
                Modifier.weight(1f), fontSize = 13.sp, color = muted)
            GlassButton({
                val today = LocalDate.now()
                dates = Period(today, today)
                month = YearMonth.from(today)
                end = false
            }) { Text("Ke hari ini") }
        }
        Action("Terapkan · " + (dates.to.toEpochDay() - dates.from.toEpochDay() + 1) + " hari") { apply(dates) }
    }
}

@Composable
private fun MonthGrid(month: YearMonth, range: Period, move: (YearMonth) -> Unit, choose: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    Column(Modifier.fillMaxWidth().frost(24).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIcon({ move(month.minusMonths(1)) }) { Icon(Icons.Outlined.KeyboardArrowLeft, "Bulan sebelumnya") }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(month.format(calendarMonth).replaceFirstChar { it.titlecase(indonesia) },
                    Modifier.bounceOnChange(month), fontSize = 18.sp, fontWeight = FontWeight.Medium)
            }
            GlassIcon({ move(month.plusMonths(1)) }) { Icon(Icons.Outlined.KeyboardArrowRight, "Bulan berikutnya") }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text(it, color = muted, fontSize = 12.sp) }
            }
        }
        AnimatedContent(month, modifier = Modifier.testTag("calendar-grid").pointerInput(month) {
            var dx = 0f
            detectHorizontalDragGestures(onDragStart = { dx = 0f }, onDragEnd = {
                if (kotlin.math.abs(dx) > size.width * .16f) move(month.plusMonths(if (dx < 0) 1 else -1))
            }) { _, change -> dx += change }
        }, transitionSpec = {
            val direction = if (targetState > initialState) 1 else -1
            (slideInHorizontally(tween(205)) { direction * it / 3 } + fadeIn(tween(170))) togetherWith
                (slideOutHorizontally(tween(170)) { -direction * it / 3 } + fadeOut(tween(130)))
        }, label = "calendar") { shown ->
            val offset = shown.atDay(1).dayOfWeek.value - 1
            Column {
                repeat(6) { week ->
                    Row(Modifier.fillMaxWidth().height(43.dp)) {
                        repeat(7) { weekday ->
                            val number = week * 7 + weekday - offset + 1
                            if (number !in 1..shown.lengthOfMonth()) Spacer(Modifier.weight(1f))
                            else {
                                val day = shown.atDay(number)
                                val edge = day == range.from || day == range.to
                                val inside = day in range.from..range.to
                                Box(Modifier.weight(1f).fillMaxHeight().liquid(radius = 24, gap = 3.dp).testTag("day-$day")
                                    .semantics { contentDescription = day.format(dateFmt); selected = inside }
                                    .clickable(interactionSource = null, indication = null) { choose(day) },
                                    contentAlignment = Alignment.Center) {
                                    if (inside && range.from != range.to) Box(Modifier.fillMaxWidth()
                                        .padding(start = if (day == range.from) 18.dp else 0.dp,
                                            end = if (day == range.to) 18.dp else 0.dp)
                                        .height(34.dp).background(green.copy(alpha = .13f)))
                                    val style = when {
                                        edge -> Modifier.clip(CircleShape).polished(22).background(green)
                                        day == today -> Modifier.border(1.dp, green, CircleShape)
                                        else -> Modifier
                                    }
                                    Box(Modifier.size(37.dp).bounceOnChange(edge).then(style), contentAlignment = Alignment.Center) {
                                        Text(number.toString(), color = if (edge) ink else Color.White,
                                            fontSize = 15.sp, fontWeight = if (edge) FontWeight.Medium else FontWeight.Normal)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
