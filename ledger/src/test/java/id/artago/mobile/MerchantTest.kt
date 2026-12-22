package id.artago.mobile

import org.junit.Assert.*
import org.junit.Test

class MerchantTest {
    private val receipt = Suggestion("example", 2, "example.wallet", 98000, Kind.IN, 100000000)
    private val withdrawal = payout(1, receipt).copy(fee = 1000)
    private val sale = Entry(0, 1, null, Kind.IN, 100000, 1000, QRIS, "", 0)

    @Test fun feesAndPayout() {
        assertTrue(sale.valid())
        assertTrue(withdrawal.valid())
        val ledger = listOf(sale, withdrawal)
        assertEquals(100000L, ledger.sumOf { it.incoming })
        assertEquals(2000L, ledger.sumOf { it.outgoing })
        assertEquals(0L, ledger.sumOf { it.delta(1) })
        assertEquals(98000L, ledger.sumOf { it.delta(2) })
    }

    @Test fun invalidFees() {
        assertFalse(sale.copy(fee = sale.amount).valid())
        assertFalse(sale.copy(fee = -1).valid())
        assertFalse(sale.copy(category = "Gaji").valid())
        assertFalse(sale.copy(kind = Kind.OUT, fee = 0).valid())
    }

    @Test fun possibleDuplicateEitherDirection() {
        assertTrue(receipt.matchesTransfer(withdrawal))
        assertTrue(receipt.copy(account = 1, amount = 99000, kind = Kind.MOVE).matchesTransfer(withdrawal))
        assertFalse(receipt.copy(account = 3).matchesTransfer(withdrawal))
        assertFalse(receipt.copy(time = 0).matchesTransfer(withdrawal))
        assertFalse(receipt.copy(amount = 97000).matchesTransfer(withdrawal))
        assertFalse(receipt.matchesTransfer(sale))
    }

    @Test fun syntheticMerchantExamples() {
        val qr = listOf("Pembayaran QRIS berhasil Rp100.000")
        assertEquals(Kind.IN to 100000L, Detect.parse(qr, true))
        assertEquals(Kind.OUT to 100000L, Detect.parse(qr, false))
        assertEquals(Kind.MOVE to 98000L, Detect.parse(listOf("Pencairan berhasil Rp98.000"), true))
        assertNull(Detect.parse(listOf("Pencairan gagal Rp98.000"), true))
        assertNull(Detect.parse(listOf("QRIS diterima Rp100.000 biaya Rp1.000"), true))
    }
}
