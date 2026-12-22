package id.artago.mobile

import org.junit.Assert.*
import org.junit.Test

class DetectTest {
    @Test fun incoming() {
        val body = "Anda telah menerima GoPay sebesar Rp25.000."
        assertEquals(Kind.IN to 25000L, Detect.parse(listOf("GoPay", body, body)))
    }
    @Test fun transfer() {
        assertEquals(Kind.MOVE to 100000L, Detect.parse(listOf("Transfer berhasil", "Rp100.000,00 dikirim ke bank")))
    }
    @Test fun expense() {
        assertEquals(Kind.OUT to 5000L, Detect.parse(listOf("Pembayaran berhasil Rp 5000")))
    }
    @Test fun reject() {
        for (s in listOf("OTP", "Promo", "Kode verifikasi", "Gagal", "Pending", "Saldo Rp9.000"))
            assertNull(Detect.parse(listOf("Transfer berhasil Rp1.000", s)))
        assertNull(Detect.parse(listOf("Transfer berhasil Rp1,500")))
        assertNull(Detect.parse(listOf("Pembayaran Rp30.000")))
    }
}
