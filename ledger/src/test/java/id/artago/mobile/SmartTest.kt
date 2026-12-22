package id.artago.mobile

import org.junit.Assert.*
import org.junit.Test

class SmartTest {
    private val wallet = Account(1, "Dompet", "Dompet digital", 0, appId = "example.app")
    private fun detect(text: String) = recognize(wallet, listOf(text), "Raka Putra;Raka Uji", "notif", 1000)

    @Test fun matchesOwnerAcrossCaseAndWhitespace() {
        val item = detect("Transfer berhasil Rp20.000 dikirim ke RAKA   PUTRA")!!
        assertEquals(true, item.own)
        assertEquals(Kind.MOVE, item.kind)
        assertNotNull(item.reason)
        assertEquals(true, detect("Transfer masuk Rp12.000 dari Raka Uji")!!.own)
        assertEquals(false, detect("Transfer masuk Rp12.000 dari Raka Putranto")!!.own)
    }
    @Test fun onlyClearPayments() {
        val payment = detect("Pembayaran GoFood Rp20.000 berhasil")!!
        assertNull(payment.reason)
        assertEquals("Makan", payment.category)
        assertEquals("Transportasi", detect("Pembayaran GoRide Rp20.000 berhasil")!!.category)
        assertNotNull(detect("Pembayaran Rp20.000 berhasil di toko")!!.reason)
        assertNotNull(detect("Pembayaran Rp20.000 berhasil GoFood untuk Raka Putra")!!.reason)
        assertNull(detect("OTP pembayaran GoFood berhasil Rp20.000"))
        assertNull(detect("Pembayaran GoFood belum berhasil Rp20.000"))
        assertNull(detect("Pembayaran GoFood berhasil Rp20.000 biaya Rp2.000"))
    }
    @Test fun pairMustBeUnambiguous() {
        val a = detect("Transfer berhasil Rp5.000")!!
        val b = a.copy(token = "b", account = 2, kind = Kind.IN)
        assertEquals(b, a.pairWith(listOf(a,b)))
        assertNull(b.pairWith(listOf(a,b,a.copy(token = "c"))))
        assertNull(a.pairWith(listOf(a,b.copy(time = 600000))))
    }
    @Test fun correctionsOnlyAffectBalance() {
        for (value in listOf(-25000L, 25000L)) {
            val adjust = correction(1, value)
            assertEquals(value, adjust.delta(1))
            assertTrue(adjust.valid())
            assertEquals(0, adjust.incoming + adjust.outgoing)
        }
    }
}
