package id.artago.mobile

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.io.File
import kotlinx.coroutines.runBlocking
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
        ui.waitUntil(10000) { ui.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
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
    }
}
