package id.artago.mobile

import org.junit.Assert.*
import org.junit.Test

class QuickEntryTest {
    private val a = Account(1, "Tunai", "Tunai", 200000)
    private val b = Account(2, "Bank", "Bank", 100000)
    private val e = Entry(1, 2, null, Kind.OUT, 5000, 0, "", "", 1)

    @Test fun shortcutAndCorrection() {
        assertEquals("25000", listOf("2", "5", "000").fold("", ::keypad))
        assertEquals("2500", keypad("25000", "hapus"))
        assertEquals("", keypad("2500", "reset"))
        assertEquals("", keypad("", "000"))
        assertEquals("1234567890", keypad("1234567890", "000"))
    }

    @Test fun editAtCursor() {
        val middle = AmountEdit("20000").at(1).press("5")
        assertEquals(AmountEdit("250000", 2), middle)
        assertEquals(AmountEdit("20000", 1), middle.press("hapus"))
        assertEquals(AmountEdit("7"), AmountEdit("12000", replace = true).press("7"))
        assertEquals(AmountEdit("0"), AmountEdit().press("0", allowZero = true))
        assertEquals(AmountEdit("9"), AmountEdit("0").press("9", allowZero = true))
        assertEquals(AmountEdit("500", 0), AmountEdit("10500", 1).press("hapus"))
        assertEquals(AmountEdit("500", 0), AmountEdit("500", 0).press("hapus"))
        assertEquals(AmountEdit(), middle.press("reset"))
    }

    @Test fun preferRecentManualExpense() {
        val recent = e.copy(source = 1, origin = "test")
        assertEquals(b, preferred(listOf(a,b), listOf(recent,e)))
        assertEquals(a, preferred(listOf(a,b.copy(active = false)), listOf(e)))
        assertNull(preferred(emptyList(), emptyList()))
    }

    @Test fun noDoubleCount() {
        val transfer = payout(1).copy(target = 2, amount = 100000, fee = 1000)
        val balances = balancesOf(listOf(a,b), listOf(e, transfer))
        assertEquals(99000L, balances[1L])
        assertEquals(195000L, balances[2L])
        assertEquals(294000L, balances.values.filterNotNull().sum())
    }

    @Test fun unknownOpeningIsNotZero() {
        val balances = balancesOf(listOf(a,b.copy(opening = null)), listOf(e))
        assertNull(balances[2L])
        assertEquals(200000L, balances[1L])
    }
}
