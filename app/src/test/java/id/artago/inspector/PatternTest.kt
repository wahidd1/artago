package id.artago.inspector

import org.junit.Assert.*
import org.junit.Test

class PatternTest {
    @Test fun masksPrivateFields() {
        val result = Pattern.mask(listOf("Pembayaran berhasil", "Rp25.000,00 di Warung Budi 081234"))!!
        assertEquals("pembayaran berhasil", result.first())
        assertEquals("Rp[nominal] di […] […] […]", result.last())
    }
    @Test fun rejectsSensitiveOrUnrelated() {
        for (text in listOf("OTP transfer 123456", "Kode pembayaran", "Promo transaksi", "Obrolan biasa", "PIN transfer"))
            assertNull(Pattern.mask(listOf(text)))
    }
    @Test fun checksAllFields() {
        assertNull(Pattern.mask(listOf("Transfer masuk", "Rp5.000", "Jangan bagikan")))
    }
    @Test fun keepsFailureAndStatus() {
        assertEquals("top up gagal", Pattern.mask(listOf("Top up gagal"))!!.first())
        assertEquals("transfer pending", Pattern.mask(listOf("Transfer pending"))!!.first())
    }
}
