package id.artago.mobile

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class LedgerTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private val monday = LocalDate.of(2026, 12, 21)
    private val transfer = Entry(1, 1, 2, Kind.MOVE, 100000, 1000, "", "", 0)
    private fun at(day: LocalDate, hour: Int = 0) = transfer.copy(
        time = day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli())

    @Test fun ownTransferChargesOnlyFee() {
        assertTrue(transfer.valid())
        assertEquals(-101000L, transfer.delta(1))
        assertEquals(100000L, transfer.delta(2))
        assertEquals(0L, transfer.incoming)
        assertEquals(1000L, transfer.outgoing)
        assertEquals(0L, transfer.copy(fee = 0).outgoing)
    }

    @Test fun invalidTransfers() {
        assertFalse(transfer.copy(amount = 0).valid())
        assertFalse(transfer.copy(target = 1).valid())
        assertFalse(transfer.copy(target = null).valid())
        assertFalse(transfer.copy(fee = -1).valid())
    }

    @Test fun incomeAndExpenses() {
        val buy = transfer.copy(kind = Kind.OUT, fee = 0, target = null, amount = 15000)
        val pay = buy.copy(kind = Kind.IN, amount = 50000)
        val all = listOf(buy, buy.copy(id = 2), pay, transfer)
        assertEquals(50000L, all.sumOf { it.incoming })
        assertEquals(31000L, all.sumOf { it.outgoing })
        assertEquals(19000L, all.sumOf { it.delta(1) + it.delta(2) })
    }

    @Test fun mondayThroughSunday() {
        val days = listOf(-1L, 0L, 6L, 7L).map { at(monday.plusDays(it)) }
        assertEquals(days.subList(1, 3), preset(1, monday.plusDays(6)).select(days, zone))
    }

    @Test fun includesLastMillisecond() {
        val midnight = at(monday.plusDays(1))
        val before = midnight.copy(time = midnight.time - 1)
        assertEquals(listOf(before), preset(0, monday).select(listOf(before, midnight), zone))
    }

    @Test fun customAcrossYear() {
        val end = LocalDate.of(2027, 1, 1)
        val rows = listOf(at(monday), at(end, 23), at(end.plusDays(1)))
        assertEquals(rows.take(2), Period(monday, end).select(rows, zone))
    }

    @Test fun leapMonth() {
        assertEquals(29, preset(2, LocalDate.of(2024, 2, 3)).to.dayOfMonth)
    }

    @Test(expected = IllegalArgumentException::class)
    fun reversedRange() { Period(monday, monday.minusDays(1)) }

    @Test fun currency() { assertEquals("Rp64.500", rupiah(64500)) }
}
