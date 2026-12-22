package id.artago.mobile

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

data class SpendBar(val label: String, val range: String, val amount: Long)
data class SpendGroup(val title: String, val amount: Long, val entries: List<Entry>)
data class ReportData(
    val period: Period, val previous: Period,
    val income: Long, val expense: Long, val priorExpense: Long?,
    val average: Long, val bars: List<SpendBar>, val groups: List<SpendGroup>,
    val sales: List<Entry>
) {
    val net get() = income - expense
    val gross get() = sales.sumOf { it.amount }
    val fees get() = sales.sumOf { it.fee }
}

private val shortDay = DateTimeFormatter.ofPattern("d MMM", indonesia)
private val monthDay = DateTimeFormatter.ofPattern("d MMM yyyy", indonesia)
fun Period.caption() = when {
    from == to -> from.format(monthDay)
    from.year != to.year -> from.format(monthDay) + " – " + to.format(monthDay)
    from.month != to.month -> from.format(shortDay) + " – " + to.format(monthDay)
    else -> from.dayOfMonth.toString() + "–" + to.format(monthDay)
}

fun reportPeriods(mode: Int, today: LocalDate, custom: Period): Pair<Period, Period> {
    val current = if (mode == 3) custom else Period(preset(mode, today).from, today)
    val days = ChronoUnit.DAYS.between(current.from, current.to) + 1
    val prior = when (mode) {
        1 -> Period(current.from.minusWeeks(1), current.to.minusWeeks(1))
        2 -> Period(current.from.minusMonths(1), if (today.dayOfMonth == today.lengthOfMonth())
            current.from.minusDays(1) else today.minusMonths(1))
        else -> Period(current.from.minusDays(days), current.from.minusDays(1))
    }
    return current to prior
}

fun report(rows: List<Entry>, mode: Int, today: LocalDate, custom: Period,
           zone: ZoneId = ZoneId.systemDefault()): ReportData {
    val (current, previous) = reportPeriods(mode, today, custom)
    val entries = current.select(rows, zone)
    val days = ChronoUnit.DAYS.between(current.from, current.to) + 1
    val expense = entries.sumOf { it.outgoing }
    val groups = entries.filter { it.outgoing > 0 }.groupBy {
        when (it.kind) {
            Kind.MOVE -> "Biaya transfer"
            Kind.IN -> "Biaya QRIS"
            Kind.OUT -> it.category.ifBlank { "Tanpa kategori" }
        }
    }.map { (label, items) -> SpendGroup(label, items.sumOf { it.outgoing }, items) }
        .sortedByDescending { it.amount }
    val byHour = days == 1L
    val step = if (days <= 31) 1L else (days + 11) / 12
    val count = if (byHour) 6 else ((days + step - 1) / step).toInt()
    val values = LongArray(count)
    entries.forEach {
        val t = it.local(zone)
        val index = if (byHour) t.hour / 4 else (ChronoUnit.DAYS.between(current.from, t.toLocalDate()) / step).toInt()
        values[index] += it.outgoing
    }
    val bars = values.mapIndexed { i, amount ->
        if (byHour) {
            val label = (i * 4).toString().padStart(2, '0')
            SpendBar(label, label + ".00–" + (i * 4 + 3).toString().padStart(2, '0') + ".59", amount)
        } else {
            val date = current.from.plusDays(i * step)
            val last = minOf(current.to, date.plusDays(step - 1))
            val label = when {
                mode == 1 -> date.format(DateTimeFormatter.ofPattern("EEE", indonesia))
                step > 1 -> date.format(shortDay)
                else -> date.dayOfMonth.toString()
            }
            SpendBar(label, Period(date, last).caption(), amount)
        }
    }
    val prior = previous.select(rows, zone).filter { it.incoming > 0 || it.outgoing > 0 }
    return ReportData(current, previous, entries.sumOf { it.incoming }, expense,
        prior.takeIf { it.isNotEmpty() }?.sumOf { it.outgoing }, (expense.toDouble() / days).roundToLong(),
        bars, groups, entries.filter { it.kind == Kind.IN && it.category == QRIS && it.adjustment != true })
}
