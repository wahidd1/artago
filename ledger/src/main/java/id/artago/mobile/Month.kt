package id.artago.mobile

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

// Use the same lifetime ledger for the home total, account rows and reconciliation.
fun balancesThrough(accounts: List<Account>, entries: List<Entry>, today: LocalDate, zone: ZoneId): Map<Long, Long?> {
    val cutoff = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    return balancesOf(accounts, entries.filter { it.time < cutoff })
}

fun totalBalance(accounts: List<Account>, balances: Map<Long, Long?>): Long? =
    accounts.filter { it.active }.mapNotNull { balances[it.id] }.reduceOrNull(Long::plus)

data class MonthBalance(
    val month: YearMonth, val through: LocalDate, val missing: List<Account>,
    val opening: Long?, val income: Long, val spending: Long,
    val corrections: Long, val externalMoves: Long
) {
    val total get() = opening?.let { it + income - spending + corrections + externalMoves }
    val dates get() = Period(month.atDay(1), month.atEndOfMonth())
}

fun monthly(accounts: List<Account>, entries: List<Entry>, today: LocalDate,
            month: YearMonth = YearMonth.from(today), zone: ZoneId = ZoneId.systemDefault()): MonthBalance {
    require(month <= YearMonth.from(today))
    val active = accounts.filter { it.active }
    val known = active.filter { it.opening != null }.associateBy { it.id }
    val through = minOf(month.atEndOfMonth(), today)
    val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val end = through.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    var opening = known.values.sumOf { requireNotNull(it.opening) }
    var income = 0L
    var spending = 0L
    var corrections = 0L
    var moves = 0L
    for (entry in entries) {
        if (entry.time >= end) continue
        val from = entry.source in known
        val to = entry.target in known
        if (entry.time < start) {
            if (from) opening += entry.delta(entry.source)
            if (to) opening += entry.amount
        } else {
            if (from) {
                income += entry.incoming
                spending += entry.outgoing
                if (entry.adjustment == true) corrections += entry.delta(entry.source)
            }
            if (from != to && entry.kind == Kind.MOVE) moves += if (to) entry.amount else -entry.amount
        }
    }
    return MonthBalance(month, through, active.filter { it.opening == null }, opening.takeIf { known.isNotEmpty() },
        income, spending, corrections, moves)
}

// Retain the 0.8 enum values and columns so archived records survive the update.
enum class PlanType { LIMIT, GOAL, BILL }

const val ALL = "Semua pengeluaran"

@Entity
data class Plan(@PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: PlanType, val name: String, val amount: Long, val saved: Long = 0,
    val due: Int = 1, val paidMonth: String? = null) {
    fun used(data: ReportData) =
        if (name == ALL) data.expense else data.groups.find { it.title == name }?.amount ?: 0L

    fun exceeded(data: ReportData) = type == PlanType.LIMIT && used(data) > amount

    fun status(used: Long) = when {
        used > amount -> "Melebihi batas " + rupiah(used - amount)
        used == amount -> "Batas tercapai"
        else -> "Sisa " + rupiah(amount - used)
    }
}
