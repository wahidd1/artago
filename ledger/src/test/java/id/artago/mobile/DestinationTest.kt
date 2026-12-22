package id.artago.mobile

import org.junit.Assert.*
import org.junit.Test

class DestinationTest {
    private val sea = Account(2, "SeaBank", "Bank", 0)
    private val owner = "Raka Putra"
    private val source = Account(1, "GoPay", "Dompet digital", 500000, appId = "local.test")
    private fun match(text: String, banks: List<Account> = listOf(sea)) =
        destination(source.id, listOf("Transfer berhasil", text), owner, banks)

    @Test fun bankThenOwner() {
        val body = "Rp100.000 telah dikirim ke bank SEABANK RAKA PUTRA."
        val notification = recognize(source, listOf("Transfer berhasil", body), owner, "example", 1)!!
        assertEquals(Kind.MOVE, notification.kind)
        assertEquals(true, notification.own)
        assertEquals(2L, match(body))
        assertEquals(2L, match("SEABANK RAKA PUTRA"))
        assertEquals(2L, match("ke Sea Bank - Raka  Putra"))
    }
    @Test fun rejectsAmbiguousOrInactive() {
        val text = "SEABANK RAKA PUTRA"
        assertNull(match(text, listOf(sea, sea.copy(id = 3, name = "SeaBank Tabungan"))))
        assertNull(match(text, listOf(sea.copy(active = false))))
        assertNull(match(text, listOf(sea.copy(id = 1))))
        assertNull(match(text, emptyList()))
    }
    @Test fun wrongDirectionAndOtherRecipients() {
        for (text in listOf("dari SEABANK RAKA PUTRA", "ke SEABANK RAKA PUTRANTO", "ke SEABANK RAKA PUTRA LAIN",
            "ke SEABANK R*** P***", "ke SEABANK RAKA PUTRA biaya Rp1.000", "RAKA PUTRA kirim ke SEABANK DINA"))
            assertNull(match(text))
    }

    @Test fun quickConfirmationEitherDirection() {
        val sent = Suggestion("out", 1, "example.wallet", 50000, Kind.MOVE, 77, own = true, destinationId = 2)
        val credit = sent.copy(token = "in", kind = Kind.IN, account = 2, destinationId = null)
        val action = QuickTransfer(credit, 1, sent)
        assertEquals(QuickTransfer(sent, 2, credit).entry(), action.entry())
        assertEquals(1L, action.entry().source)
        assertEquals(2L, action.entry().target)
        assertEquals(0L, action.entry().outgoing + action.entry().incoming)
        assertTrue(runCatching { QuickTransfer(sent, 1, null).entry() }.isFailure)
    }
}
