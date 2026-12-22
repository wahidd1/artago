package id.artago.mobile

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w436dp-h965dp-xxhdpi")
class GlassTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun screenshot(name: String) {
        val directory = File("build/previews")
        directory.mkdirs()
        val image = ui.runOnIdle {
            val view = ui.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            bitmap
        }
        File(directory, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun awaitText(value: String) {
        try {
            ui.waitUntil(15000) { ui.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: ComposeTimeoutException) {
            println(ui.onRoot().printToString())
            throw e
        }
    }
    @Test fun recordExpense() {
        val store = (ui.activity.application as Artago).database.store()
        runBlocking {
            store.save(Account(1, "GoPay", "Dompet digital", 430000, appId = "example.test"))
            store.save(Account(2, "Bank Jago", "Bank", 3000000))
            val now = System.currentTimeMillis()
            store.save(Entry(1, 1, null, Kind.IN, 250000, 0, "Gaji", "Proyek desain", now))
            store.save(Entry(2, 1, null, Kind.OUT, 18000, 0, "Makan", "Kopi susu", now))
        }
        awaitText("Rp3.662.000")
        screenshot("beranda")
        ui.onNodeWithText("Sembunyikan saldo").performClick()
        ui.onNodeWithText("Rp3.662.000").assertDoesNotExist()
        ui.onNodeWithText("Tampilkan saldo").performClick()
        awaitText("Rp3.662.000")
        ui.onNodeWithText("+  Tambah transaksi").performClick()
        listOf("2", "5", "000").forEach { ui.onNodeWithText(it).performClick() }
        ui.onNodeWithText("Rp25.000").assertExists()
        screenshot("input")
        ui.onNodeWithText("Simpan").performClick()
        awaitText("Rp3.637.000")
        ui.onNodeWithText("+  Tambah transaksi").performClick()
        ui.onNodeWithText("Transfer").performClick()
        ui.onNodeWithText("5").performClick()
        ui.onNodeWithText("000").performClick()
        ui.onNodeWithText("Biaya admin").performClick()
        ui.onNodeWithText("1").performClick()
        ui.onNodeWithText("000").performClick()
        ui.onNodeWithText("Selesai isi biaya").performClick()
        ui.onAllNodesWithText("Bank Jago").onLast().performClick()
        screenshot("transfer")
        ui.onNodeWithText("Simpan").performClick()
        awaitText("Rp3.636.000")
        ui.onNodeWithText("Transaksi").performClick()
        screenshot("riwayat")
        ui.onNodeWithText("Pengaturan").performClick()
        screenshot("pengaturan")
        ui.onNodeWithText("Cocokkan saldo").performClick()
        listOf("6","0","0","000").forEach { ui.onNodeWithText(it).performClick() }
        ui.onNodeWithText("Selisih −Rp31.000").assertExists()
        ui.onNodeWithText("Catat penyesuaian").performClick()
        awaitText("Rp600.000")
        ui.onNodeWithText("Beranda").performClick()
        awaitText("Rp3.605.000")
        ui.onNodeWithText("Rp44.000").assertExists()
        automaticLedger()
    }

    private fun automaticLedger() {
        val database = androidx.room.Room.inMemoryDatabaseBuilder(ui.activity.application, Ledger::class.java).build()
        val store = database.store()
        try {
            exerciseLedger(store)
        } finally { database.close() }
    }

    private fun exerciseLedger(store: Store) {
        runBlocking {
            val a = Account(1, "Wallet", "Dompet digital", 100000, appId = "example.test")
            store.save(a)
            store.save(a.copy(id = 2, name = "Bank", appId = "example.bank"))
            val s = recognize(a, listOf("Pembayaran GoFood Rp12.000 berhasil"), "", "k", 1000)!!
            store.accept(s, true)
            store.accept(s, true)
            val e = store.entries().first().single()
            assertEquals(true, e.automatic)
            store.save(e.copy(category = "Belanja", automatic = false))
            store.accept(s.copy(token = "another", amount = 16000, time = 2000), true)
            assertEquals("Belanja", store.pending().first().single().category)
            store.resolve("another", null)
            store.accept(s.copy(token = "new", eventKey = "next", time = 5000), true)
            assertEquals(1, store.entries().first().size)
            assertEquals("new", store.pending().first().single().token)
            store.resolve("new", null)
            val sent = s.copy(token = "send", kind = Kind.MOVE)
            val received = s.copy(token = "receive", account = 2, kind = Kind.IN)
            store.accept(sent, true)
            store.accept(received, true)
            store.resolve(received.token, sent.draft().copy(target = 2, category = ""), sent.token)
            assertTrue(store.pending().first().isEmpty())
            assertEquals(2, store.entries().first().size)
        }
    }
}
