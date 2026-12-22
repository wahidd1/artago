package id.artago.mobile

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class ReportTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private val day = LocalDate.of(2026,12,22)
    private val range = Period(day,day)
    private fun payment(n: Long, date: LocalDate = day, hour: Int = 12) =
        Entry(0, 1, null, Kind.OUT, n, 0, "Makan", "", date.atTime(hour,0).atZone(zone).toInstant().toEpochMilli())

    @Test fun feesAndAdjustments() {
        val items = listOf(payment(12000), payment(50000).copy(kind = Kind.MOVE, fee = 1000, target = 2, category = ""),
            payment(90000).copy(kind = Kind.IN, fee = 500, category = QRIS),
            payment(30000).copy(adjustment = true, category = ""))
        val result = report(items,0,day,range,zone)
        assertEquals(13500L,result.expense)
        assertEquals(76500L,result.net)
        assertEquals(89500L,result.gross - result.fees)
        assertEquals(result.expense,result.groups.sumOf { it.amount })
        assertEquals(result.expense,result.bars.sumOf { it.amount })
        assertEquals("Makan",result.groups.first().title)
        assertNull(result.priorExpense)
    }

    @Test fun partialWeek() {
        val result = report(listOf(payment(10000), payment(6000, day.minusWeeks(1)), payment(3000, day.plusDays(1))),1,day,range,zone)
        assertEquals(5000L,result.average)
        assertEquals(6000L,result.priorExpense)
        assertEquals(2,result.bars.size)
    }

    @Test fun months() {
        val result = reportPeriods(2,LocalDate.of(2024,3,31),range)
        assertEquals(LocalDate.of(2024,2,29),result.second.to)
        assertEquals(day.minusMonths(1), reportPeriods(2,day,range).second.to)
        assertEquals(day, reportPeriods(2,day,range).first.to)
    }

    @Test fun hoursAndTimeZone() {
        val result = report(listOf(payment(50,day,0), payment(30,day,23), payment(10,day.plusDays(1),0)),0,day,range,zone)
        assertEquals(50L,result.bars.first().amount)
        assertEquals(30L,result.bars.last().amount)
        assertEquals(80L,result.expense)
    }

    @Test fun customAndEmptyDays() {
        val custom = Period(day.minusDays(99),day)
        val result = report(listOf(payment(5000),payment(5000,custom.from),payment(9000,custom.from.minusDays(1))),3,day,custom,zone)
        assertEquals(9000L,result.priorExpense)
        assertEquals(100L,result.average)
        assertTrue(result.bars.size <= 12)
        assertEquals(10000L,result.bars.sumOf { it.amount })
        assertTrue(report(emptyList(),3,day,custom,zone).groups.isEmpty())
    }
}
