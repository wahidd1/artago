package id.artago.mobile

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class MonthTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private val today = LocalDate.of(2024, 3, 3)
    private val accounts = listOf(Account(1, "Tunai", "Tunai", 500000), Account(2, "Usaha", MERCHANT, 0))
    private fun stamp(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli()
    private val sale = Entry(1, 2, null, Kind.IN, 100000, 1000, QRIS, "", stamp(today))
    private val move = payout(2).copy(target = 1, time = stamp(today), amount = 99000)
    @Test fun combinesMerchantAndPersonalFundsOnce() {
        assertEquals(599000L, monthly(accounts, listOf(sale), today, zone = zone).total)
        val result = monthly(accounts, listOf(sale, move), today, zone = zone)
        assertEquals(599000L, result.total)
        assertEquals(100000L, result.income)
        assertEquals(1000L, result.spending)
        assertEquals(0L, result.externalMoves)
    }
    @Test fun lifetimeBalanceIncludesOlderYearsAndOnlyKnownActiveAccounts() {
        val all = accounts + Account(3, "Arsip", "Bank", 800000, active = false) +
            Account(4, "Baru", "Bank", null)
        val history = listOf(sale.copy(time = stamp(today.minusYears(2))), move.copy(amount = 98500, fee = 500),
            correction(1, -10000).copy(time = stamp(today)), sale.copy(time = stamp(today.plusDays(1))))
        val balances = balancesThrough(all, history, today, zone)
        assertEquals(588500L, totalBalance(all, balances))
        assertEquals(monthly(all, history, today, zone = zone).total, totalBalance(all, balances))
        assertNull(totalBalance(all.drop(2), balances))
        assertEquals(0L, totalBalance(listOf(accounts[1]), balances))
    }

    @Test fun carryForwardAndExcludeFuture() {
        val first = today.withDayOfMonth(1)
        val rows = listOf(sale.copy(time = stamp(first) - 1), sale.copy(time = stamp(first)),
            sale.copy(time = stamp(today.plusDays(1))), correction(1,-10000).copy(time = stamp(today)))
        val previous = monthly(accounts, rows, today, YearMonth.of(2024,2), zone)
        val current = monthly(accounts, rows, today, zone = zone)
        assertEquals(29, previous.through.dayOfMonth)
        assertEquals(599000L, previous.total)
        assertEquals(previous.total, current.opening)
        assertEquals(688000L, current.total)
        assertEquals(1000L, current.spending)
        assertEquals(31, current.dates.to.dayOfMonth)
    }
    @Test fun customDatesSupportSingleDayAndReversedLeapDayRange() {
        val start = LocalDate.of(2024,3,1)
        val one = selectDate(Period(today,today), start, false)
        assertEquals(Period(start,start), one)
        val leap = LocalDate.of(2024,2,29)
        assertEquals(Period(leap,start), selectDate(one, leap, true))
    }
    @Test fun missingAndInactive() {
        val missing = accounts[1].copy(opening = null)
        val result = monthly(listOf(accounts[0], missing), listOf(sale,move), today, zone = zone)
        assertEquals(listOf(missing), result.missing)
        assertEquals(99000L, result.externalMoves)
        assertEquals(599000L, result.total)
        assertNull(monthly(listOf(missing), listOf(sale), today, zone = zone).total)
        assertEquals(500000L, monthly(listOf(accounts[0],accounts[1].copy(active = false)), listOf(sale), today, zone = zone).total)
    }
    @Test fun thresholdsAndMonthlyReset() {
        val data = report(listOf(sale,move),2,today,Period(today,today),zone)
        val limit = Plan(type = PlanType.LIMIT, name = ALL, amount = 1250)
        assertEquals("Sisa Rp250", limit.status(limit.used(data)))
        assertFalse(limit.exceeded(data))
        assertFalse(limit.copy(amount = 1000).exceeded(data))
        val lower = limit.copy(amount = 999)
        assertTrue(lower.exceeded(data))
        assertEquals("Melebihi batas Rp1", lower.status(lower.used(data)))
        assertTrue(lower.copy(name = "Biaya QRIS").exceeded(data))
        assertFalse(lower.copy(name = "Makan").exceeded(data))
        assertFalse(lower.copy(type = PlanType.BILL).exceeded(data))
        assertFalse(lower.copy(type = PlanType.GOAL).exceeded(data))
        val next = today.plusMonths(1)
        val reset = report(listOf(sale,move), 2, next, preset(2, next), zone)
        assertEquals(0L, lower.used(reset))
        assertFalse(lower.exceeded(reset))
    }
}
