package id.artago.mobile

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.geometry.Offset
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

    private fun screenshot(name: String, sheet: Boolean = false): Bitmap {
        val directory = File("build/previews")
        directory.mkdirs()
        val image = ui.runOnIdle {
            val view = if (sheet) android.view.inspector.WindowInspector.getGlobalWindowViews()
                .last { it.isShown && it.width > 0 && it.height > 0 && it != ui.activity.window.decorView }
                else ui.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            bitmap
        }
        File(directory, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return image
    }
    private fun awaitText(value: String) {
        try {
            ui.waitUntil(15000) { ui.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: ComposeTimeoutException) {
            println(ui.onRoot().printToString())
            throw e
        }
    }
    private fun widgetPreview() {
        val app = ui.activity.application as Artago
        val today = java.time.LocalDate.now()
        val store = app.database.store()
        val zone = java.time.ZoneId.systemDefault()
        for (mode in 0..2) {
            val period = Period(preset(mode, today).from, today)
            val rows = runBlocking { store.widgetRows(period.from.atStartOfDay(zone).toInstant().toEpochMilli(),
                today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()) }
            val amounts = rows.sumOf { it.incoming } to rows.sumOf { it.outgoing }
            assertEquals(250000L to 18000L, amounts)
            val view = CashWidget.render(app, 42, mode, period, amounts).apply(app, android.widget.FrameLayout(app))
            fun amount(id: Int) = view.findViewById<android.widget.TextView>(id).text.toString()
            assertEquals("Rp250.000", amount(R.id.cash_in))
            assertEquals("Rp18.000", amount(R.id.cash_out))
            val w = listOf(720, 1080, 723)[mode]
            val h = listOf(330, 432, 576)[mode]
            view.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY))
            view.layout(0, 0, w, h)
            val income = view.findViewById<android.widget.TextView>(R.id.cash_in)
            val expense = view.findViewById<android.widget.TextView>(R.id.cash_out)
            assertTrue(kotlin.math.abs(income.width - expense.width) <= 1)
            assertEquals(income.top, expense.top)
            for (field in listOf(income, expense)) {
                assertEquals(android.view.Gravity.CENTER_HORIZONTAL,
                    field.gravity and android.view.Gravity.HORIZONTAL_GRAVITY_MASK)
                assertEquals(0, field.layout.getEllipsisCount(0))
            }
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            // The host may add no margin at all. Verify our own transparent gutters and glass.
            val edge = (0 until w).first { android.graphics.Color.alpha(bitmap.getPixel(it, h / 2)) > 0 }
            val top = (0 until h).first { android.graphics.Color.alpha(bitmap.getPixel(w / 2, it)) > 0 }
            assertEquals((7 * app.resources.displayMetrics.density).toInt(), top)
            val bottom = (0 until h).first { android.graphics.Color.alpha(bitmap.getPixel(w / 2, h - 1 - it)) > 0 }
            val density = app.resources.displayMetrics.density
            assertTrue(bottom >= 12 * density)
            if (mode == 0) assertEquals(12 * density, bottom.toFloat(), 1f)
            // 192dp tall launcher cell at 440dpi: move the lower edge up ~57px.
            if (mode == 2) assertEquals(57f, (bottom / density - 12f) * 2.75f, 2f)
            val week = view.findViewById<android.widget.TextView>(R.id.cash_week)
            val tabs = android.graphics.Rect(0, 0, week.width, week.height)
            (view as android.view.ViewGroup).offsetDescendantRectToMyCoords(week, tabs)
            assertTrue(tabs.height() > 0 && tabs.bottom <= h - bottom)
            assertTrue(edge < top)
            assertEquals(edge, (0 until w).first { android.graphics.Color.alpha(bitmap.getPixel(w - 1 - it, h / 2)) > 0 })
            assertTrue(android.graphics.Color.alpha(bitmap.getPixel(edge + 8, h / 2)) in 100..235)
            val sample = Bitmap.createBitmap(w, h + 96, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(sample)
            val paint = android.graphics.Paint().apply {
                shader = android.graphics.LinearGradient(0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(0xFF1C7490.toInt(), 0xFF122547.toInt(), 0xFF966B9C.toInt()),
                    null, android.graphics.Shader.TileMode.CLAMP)
            }
            canvas.drawPaint(paint)
            canvas.drawBitmap(bitmap, 0f, 48f, null)
            File("build/previews/glass-widget-$mode.png").outputStream().use { sample.compress(Bitmap.CompressFormat.PNG, 100, it) }
            File("build/previews/widget-$mode.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            CashWidget.render(app, 42, mode, period, 0L to 18000L).reapply(app, view)
            assertEquals("Rp0", amount(R.id.cash_in))
            assertEquals("Rp18.000", amount(R.id.cash_out))
        }
    }

    private fun sevenAccounts() {
        val store = (ui.activity.application as Artago).database.store()
        val labels = listOf("ShopeePay", "SeaBank", "Tunai", "Dana", "QRIS")
        runBlocking {
            labels.forEachIndexed { i, label -> store.save(Account(i + 3L, label, "Bank", 10000L)) }
        }
        ui.onNodeWithContentDescription("Kembali").performClick()
        awaitText("Tambah transaksi")
        ui.onNodeWithText("Tambah transaksi").performClick()
        awaitText("QRIS")
        ui.onNodeWithText("QRIS").assertIsDisplayed()
        screenshot("seven")
        ui.onNodeWithText("Transfer").performClick()
        ui.onNodeWithText("Ke rekening sendiri").assertIsDisplayed()
        ui.onNodeWithText("000").assertIsDisplayed()
        screenshot("seven-transfer")
        ui.onNodeWithText("Pilih rekening").performClick()
        ui.onNodeWithText("SeaBank").performClick()
        ui.onNodeWithText("SeaBank").assertIsDisplayed()
        ui.onNodeWithContentDescription("Tutup").performClick()
        ui.onNodeWithText("Transaksi").performClick()
        ui.onAllNodesWithText("Semua")[1].performClick()
        screenshot("categories", sheet = true)
        ui.onNodeWithText("Transportasi").performClick()
        ui.onNodeWithText("Transportasi").assertIsDisplayed()
    }

    private fun recentTransactionsShowOnlyDatesUnderAmounts() {
        val store = (ui.activity.application as Artago).database.store()
        val now = java.time.ZonedDateTime.now()
        val earlier = now.minusDays(if (now.dayOfMonth > 1) 1L else 0L)
        val time = earlier.toInstant().toEpochMilli()
        runBlocking {
            store.save(Account(1, "GoPay", "Dompet digital", 430000))
            store.save(Account(2, "QRIS", "Dompet digital", 0))
            store.save(Account(3, "SeaBank", "Bank", 3000000))
            store.save(Entry(1, 3, 2, Kind.MOVE, 10000, 0, "", "", time))
            store.save(Entry(2, 2, 1, Kind.MOVE, 10000, 500, "", "", time,
                origin = "example.test", automatic = true))
            store.save(Entry(3, 1, null, Kind.OUT, 4000, 0, "", "", now.toInstant().toEpochMilli(),
                origin = "example.test"))
        }
        awaitText(signed(-4000))
        ui.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp() }
        val lastRow = ui.onNodeWithText("SeaBank → QRIS").fetchSemanticsNode().boundsInRoot
        assertTrue(lastRow.bottom < ui.onNodeWithTag("dock").fetchSemanticsNode().boundsInRoot.top)
        ui.onAllNodesWithText(" · ", substring = true).assertCountEquals(0)
        ui.onNodeWithText("Biaya ", substring = true).assertDoesNotExist()
        val rows = listOf("GoPay" to now, "QRIS → GoPay" to earlier, "SeaBank → QRIS" to earlier)
        for ((label, date) in rows) {
            ui.onNode(hasText(label) and hasText(date.format(dateFmt))).assertExists()
        }
        screenshot("terbaru")
        ui.onNodeWithText("Lihat semua").performClick()
        awaitText("Transaksi")
        for (origin in listOf("Manual", "Notifikasi", "Otomatis")) {
            ui.onNodeWithText(" · " + origin, substring = true).assertExists()
        }
        ui.onNodeWithText("Biaya " + rupiah(500)).assertExists()
        ui.onNodeWithText("Beranda").performClick()
        awaitText("Total saldo")
    }

    @Test fun recordExpense() {
        recentTransactionsShowOnlyDatesUnderAmounts()
        val testDatabase = (ui.activity.application as Artago).database
        runBlocking(kotlinx.coroutines.Dispatchers.IO) { testDatabase.clearAllTables() }
        awaitText("Tambah sumber dana")
        val store = testDatabase.store()
        runBlocking {
            store.save(Account(1, "GoPay", "Dompet digital", 430000, appId = "example.test"))
            store.save(Account(2, "Bank Jago", "Bank", 3000000))
            val now = System.currentTimeMillis()
            store.save(Entry(1, 1, null, Kind.IN, 250000, 0, "Gaji", "Proyek desain", now))
            store.save(Entry(2, 1, null, Kind.OUT, 18000, 0, "Makan", "Kopi susu", now))
        }
        awaitText("Rp3.662.000")
        ui.onNodeWithText("Total saldo").assertExists()
        val add = ui.onNodeWithText("Tambah transaksi")
        fun top(label: String) = ui.onNodeWithText(label).fetchSemanticsNode().boundsInRoot.top
        val addTop = add.fetchSemanticsNode().boundsInRoot.top
        assertTrue(top("Total saldo") < addTop && addTop < top("Arus kas"))
        val icon = requireNotNull(ui.activity.getDrawable(R.mipmap.ic_launcher))
        val preview = Bitmap.createBitmap(384, 384, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, 384, 384)
        icon.draw(Canvas(preview))
        File("build/previews").mkdirs()
        File("build/previews/launcher.png").outputStream().use { preview.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertEquals(ui.activity.getColor(R.color.launcher_pine), preview.getPixel(192, 192))
        assertEquals(ui.activity.getColor(R.color.artago_pearl), preview.getPixel(192, 278))
        assertEquals(ui.activity.getColor(R.color.artago_sage), preview.getPixel(292, 278))
        val small = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, 48, 48)
        icon.draw(Canvas(small))
        File("build/previews/launcher-small.png").outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 100, it) }
        widgetPreview()
        val still = screenshot("beranda")
        add.performTouchInput { down(center) }
        val touched = screenshot("sentuh")
        add.performTouchInput { moveTo(Offset(width * .78f, height * .24f), 90) }
        val moved = screenshot("geser")
        add.performTouchInput { moveTo(Offset(width * .22f, height * .24f), 100) }
        val reversed = screenshot("geser-kiri")
        assertFalse("Reversing direction should reverse the pull", moved.sameAs(reversed))
        add.performTouchInput { cancel() }
        ui.waitForIdle()
        assertFalse("The pressed control should stretch during a drag", touched.sameAs(moved))
        val bounds = add.fetchSemanticsNode().boundsInRoot
        var changed = 0
        for (y in 0 until still.height step 12) {
            for (x in 0 until still.width step 12) {
                if (still.getPixel(x, y) != touched.getPixel(x, y)) {
                    assertTrue("Light escaped the touched row", y >= bounds.top - 32 && y <= bounds.bottom + 32)
                    changed++
                }
            }
        }
        assertTrue(changed > 0)
        ui.onNodeWithText("Total saldo").assertExists()
        val dock = ui.onNodeWithTag("dock")
        dock.performTouchInput { down(Offset(width * .12f, height * .5f)) }
        screenshot("dock-pressed")
        dock.performTouchInput { moveTo(Offset(width * .62f, height * .5f), 140) }
        screenshot("dock-drag")
        dock.performTouchInput { cancel() }
        ui.onNodeWithText("Total saldo").assertExists()
        dock.performTouchInput { swipeRight() }
        awaitText("Keuangan & data")
        ui.onNodeWithTag("dock").performTouchInput { swipeLeft() }
        awaitText("Total saldo")
        val period = ui.onNodeWithText("Bulan ini")
        val restingSize = period.fetchSemanticsNode().boundsInRoot.size
        period.performClick()
        ui.onNodeWithText("Pilih periode").assertExists()
        screenshot("periode", sheet = true)
        ui.onNodeWithContentDescription("Tutup pilihan").performClick()
        ui.waitForIdle()
        assertEquals(restingSize, period.fetchSemanticsNode().boundsInRoot.size)
        ui.onNodeWithText("Total saldo").performClick()
        ui.onNodeWithText("Saldo seluruh waktu").assertExists()
        ui.onNodeWithText("Saldo awal bulan").assertDoesNotExist()
        ui.onNodeWithText("Rp662.000").assertExists()
        ui.onNodeWithText("Rp3.000.000").assertExists()
        screenshot("saldo-semua", sheet = true)
        ui.onNodeWithText("Lihat riwayat bulanan").performClick()
        ui.onNodeWithText("Saldo awal bulan").assertExists()
        ui.onNodeWithContentDescription("Bulan sebelumnya").performClick()
        ui.onNodeWithText("Saldo akhir bulan").assertExists()
        ui.onNodeWithText("Lihat sumber dana").performClick()
        ui.onNodeWithText("Beranda").performClick()
        ui.onNodeWithContentDescription("Sembunyikan saldo").performClick()
        ui.onNodeWithText("Rp3.662.000").assertDoesNotExist()
        ui.onNodeWithText("••••••").assertExists()
        ui.onNodeWithText("Rp250.000").assertExists()
        ui.onNodeWithText("Rp18.000").assertExists()
        ui.onNodeWithText(signed(-18000L)).assertExists()
        screenshot("total-hidden")
        ui.onNodeWithText("Laporan").performClick()
        awaitText("Total pengeluaran")
        ui.onNodeWithText("Rp250.000").assertExists()
        ui.onNodeWithText("••••••").assertDoesNotExist()
        ui.onNodeWithText("Beranda").performClick()
        ui.onNodeWithContentDescription("Tampilkan saldo").performClick()
        awaitText("Rp3.662.000")
        ui.onNodeWithText("Tambah transaksi").performClick()
        val digit = ui.onNodeWithText("2")
        digit.performTouchInput { down(center) }
        ui.mainClock.advanceTimeBy(700)
        val heldKey = screenshot("key-center")
        digit.performTouchInput { moveTo(Offset(width * 1.35f, height / 2f), 750) }
        val rightKey = screenshot("key-right")
        digit.performTouchInput { moveTo(Offset(-width * .35f, height / 2f), 120) }
        val leftKey = screenshot("key-left")
        digit.performTouchInput { moveTo(Offset(width / 2f, -height * .6f), 120) }
        val upKey = screenshot("key-up")
        digit.performTouchInput { moveTo(Offset(width / 2f, height * 1.6f), 120) }
        val downKey = screenshot("key-down")
        digit.performTouchInput { up() }
        assertFalse(heldKey.sameAs(rightKey))
        assertFalse(rightKey.sameAs(leftKey))
        assertFalse(upKey.sameAs(downKey))
        ui.onNodeWithText("Rp0").assertExists()
        listOf("2", "5", "000").forEach { ui.onNodeWithText(it).performClick() }
        ui.onNodeWithText("Rp25.000").assertExists()
        ui.onNodeWithText("5").performTouchInput { longClick() }
        ui.onNodeWithText("Rp25.000").assertExists()
        ui.onNodeWithText("8").performTouchInput { swipe(center, Offset(width * 1.5f, -height.toFloat()), 350) }
        ui.onNodeWithText("Rp25.000").assertExists()
        screenshot("input")
        ui.onNodeWithText("Rp25.000").performTouchInput { swipe(centerRight, centerLeft, 600) }
        ui.onNodeWithText("1").performClick()
        screenshot("cursor")
        ui.onNodeWithText("Rp125.000").assertExists()
        ui.onNodeWithContentDescription("Hapus digit").performClick()
        ui.onNodeWithText("Rp25.000").assertExists()
        ui.onNodeWithText("Simpan").performClick()
        awaitText("Rp3.637.000")
        ui.onNodeWithText("Tambah transaksi").performClick()
        ui.onNodeWithTag("segments").performTouchInput { swipeRight() }
        awaitText("Biaya admin")
        ui.onNodeWithText("Keluar").performClick()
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
        assertTrue(add.fetchSemanticsNode().boundsInRoot.bottom < top("Sumber"))
        screenshot("riwayat")
        val search = ui.onNode(hasSetTextAction())
        search.performTextInput("kopi SUSU")
        ui.onNodeWithText("Kopi susu").assertExists()
        ui.onNodeWithText("Proyek desain").assertDoesNotExist()
        search.performTextReplacement("tak ditemukan")
        ui.onNodeWithText("Transaksi tidak ditemukan").assertExists()
        ui.onNodeWithContentDescription("Hapus pencarian").performClick()
        ui.onNodeWithText("Proyek desain").assertExists()
        ui.onAllNodesWithText("Semua")[0].performClick()
        ui.onNodeWithContentDescription("Terpilih").assertExists()
        screenshot("filter", sheet = true)
        ui.onNodeWithContentDescription("Tutup pilihan").performClick()
        ui.onNodeWithText("Pengaturan").performClick()
        ui.onNodeWithText("Rekening saya").assertDoesNotExist()
        screenshot("pengaturan")
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("GoPay"))
        ui.onNodeWithText("GoPay").performClick()
        awaitText("Ubah sumber dana")
        ui.onNodeWithText("Ganti").assertExists()
        ui.onNodeWithText("Pilih aplikasi").assertDoesNotExist()
        screenshot("sumber-dana")
        ui.onNodeWithText("Ganti").performClick()
        ui.onNodeWithText("Lepaskan aplikasi · pakai input manual").performClick()
        ui.onNodeWithText("Pilih aplikasi").assertExists()
        ui.onNodeWithContentDescription("Kembali").performClick()
        awaitText("Akses notifikasi")
        ui.onNodeWithText("Akses notifikasi").performClick()
        awaitText("Aktifkan akses Artago")
        ui.onNodeWithText("Akses notifikasi").performClick()
        ui.onNodeWithText("Cadangan & pemulihan").performClick()
        awaitText("Cadangan terenkripsi")
        screenshot("cadangan")
        ui.onNodeWithText("Buat cadangan").performClick()
        awaitText("Simpan kode pemulihan")
        ui.onNodeWithText("Sudah dicatat").performClick()
        ui.onNodeWithText("Pilih lokasi file").assertIsNotEnabled()
        ui.onNodeWithContentDescription("Kembali").performClick()
        awaitText("Cocokkan saldo")
        ui.onNodeWithText("Cocokkan saldo").performClick()
        listOf("6","0","0","000").forEach { ui.onNodeWithText(it).performClick() }
        ui.onNodeWithText("Selisih −Rp31.000").assertExists()
        ui.onNodeWithText("Catat penyesuaian").performClick()
        awaitText("Rp600.000")
        ui.onNodeWithText("Beranda").performClick()
        awaitText("Rp3.605.000")
        ui.onNodeWithText("Rp44.000").assertExists()
        automaticLedger()
        val fresh = androidx.room.Room.inMemoryDatabaseBuilder(ui.activity.application, Ledger::class.java).build()
        try {
            runBlocking {
                val target = fresh.store()
                val snapshot = store.snapshot()
                assertTrue(snapshot.accounts.all { it.appId == null })
                val key = recoveryCode()
                val restored = decodeBackup(snapshot.encode(key).inputStream(), key)
                target.restore(restored)
                assertEquals(snapshot, target.snapshot())
                assertTrue(runCatching { target.restore(restored) }.exceptionOrNull() is IllegalStateException)
                assertEquals(snapshot, target.snapshot())
            }
        } finally { fresh.close() }
        runBlocking {
            val time = System.currentTimeMillis()
            repeat(6) { i ->
                store.enqueue(Suggestion("review-$i", 1, "example.wallet", 25000L + 10000L * i,
                    Kind.MOVE, time - i * 60000L, own = true, reason = "Nama pemilik cocok"))
            }
        }
        awaitText("Perlu ditinjau")
        screenshot("stack")
        ui.onNodeWithText("Perlu ditinjau").performClick()
        ui.onNodeWithText("Tinjauan · 6").assertExists()
        screenshot("queue")
        ui.onAllNodesWithText("Konfirmasi transfer").onFirst().performClick()
        ui.onNodeWithText("Transaksi berbeda?").assertExists()
        ui.onNodeWithText("Batal").performClick()
        ui.onAllNodesWithText("Konfirmasi transfer")[1].performClick()
        awaitText("Tinjauan · 5")
        val saved = runBlocking { store.entries().first().first { it.amount == 35000L && it.kind == Kind.MOVE } }
        assertEquals(1L, saved.source)
        assertEquals(2L, saved.target)
        ui.onNodeWithText("Pilih").performClick()
        ui.onNodeWithText("Pilih semua").performClick()
        ui.onNodeWithText("Pilih rekening").performClick()
        ui.onNodeWithText("Bank Jago").performClick()
        screenshot("bulk")
        ui.onNodeWithText("Simpan (5)").performClick()
        ui.onNodeWithText("Simpan").performClick()
        awaitText("Semua sudah ditinjau")
        ui.onNodeWithText("Kembali ke Beranda").performClick()
        awaitText("Rp3.605.000")
        ui.onNodeWithText("Rp44.000").assertExists()
        runBlocking {
            val now = java.time.ZonedDateTime.now()
            val examples = listOf(18000L, 55000L, 82000L, 31000L, 42000L, 150000L, 65000L, 35000L, 72000L)
            examples.forEachIndexed { i, price ->
                store.save(Entry(0, 1, null, Kind.OUT, price, 0, listOf("Makan", "Transportasi", "Belanja")[i % 3],
                    "Contoh", now.minusDays(i.toLong()).toInstant().toEpochMilli()))
            }
            store.save(Entry(0,1,null,Kind.IN,350000L,2000L,QRIS,"Contoh",now.toInstant().toEpochMilli()))
            store.save(Entry(0,1,null,Kind.OUT,560000L,0,"Makan","Contoh",now.minusMonths(1).toInstant().toEpochMilli()))
        }
        ui.onNodeWithText("Laporan").performClick()
        awaitText("Tren pengeluaran")
        screenshot("laporan")
        ui.onNodeWithText("Minggu").performClick()
        ui.mainClock.advanceTimeBy(900)
        val bar = ui.onAllNodes(hasContentDescription("Rp", substring = true) and hasClickAction())[0]
        bar.performTouchInput { down(Offset(width * .27f, height * .12f)) }
        ui.mainClock.advanceTimeBy(700)
        val held = screenshot("chart-press")
        val rect = bar.fetchSemanticsNode().boundsInWindow
        bar.performTouchInput { cancel() }
        // Unframed chart cells should glow without a detached white line at the top.
        val reds = (rect.top.toInt()..(rect.top + rect.height * .16f).toInt()).map {
            android.graphics.Color.red(held.getPixel((rect.left + rect.width * .27f).toInt(), it))
        }
        assertTrue("Unexpected white seam: " + reds.max(), reds.max() < 200)
        ui.onNodeWithText("Bulan").performClick()
        ui.onNodeWithText("Tanggal").assertDoesNotExist()
        ui.onNodeWithText("Custom").performClick()
        awaitText("Periode custom")
        val firstDay = java.time.LocalDate.now().withDayOfMonth(1)
        val lastDay = firstDay.minusDays(1)
        ui.onNodeWithTag("calendar-grid").performTouchInput { swipeRight() }
        ui.onNodeWithTag("day-$lastDay").performClick()
        ui.onNodeWithContentDescription("Bulan berikutnya").performClick()
        val finishDay = firstDay.plusDays(5)
        ui.onNodeWithTag("day-$finishDay").performClick()
        screenshot("custom", sheet = true)
        val close = ui.onNodeWithContentDescription("Tutup kalender")
        close.performTouchInput { down(center) }
        ui.mainClock.advanceTimeBy(700)
        close.performTouchInput { moveTo(centerLeft, 800) }
        screenshot("circle", sheet = true)
        close.performTouchInput { cancel() }
        ui.onNodeWithText("Terapkan · 7 hari").performClick()
        awaitText(Period(lastDay, finishDay).caption())
        ui.onNodeWithText("Custom").performClick()
        ui.onNodeWithText("Ke hari ini").performClick()
        ui.onNodeWithContentDescription("Tutup kalender").performClick()
        awaitText(Period(lastDay, finishDay).caption())
        ui.onNodeWithText("Bulan").performClick()
        ui.onNodeWithTag("segments").performTouchInput { swipeLeft() }
        awaitText("Rp64.000")
        ui.onNodeWithText("Bulan").performClick()
        ui.onNodeWithText("Hari ini").performClick()
        awaitText("Rp64.000")
        ui.onNodeWithText("Bulan").performClick()
        ui.onNodeWithTag("report-list").performScrollToNode(hasText("Biaya QRIS"))
        // Scroll the last category clear of the floating navigation bar before tapping.
        ui.onNodeWithTag("report-list").performTouchInput { swipeUp() }
        val lastCategory = ui.onNodeWithText("Biaya QRIS").fetchSemanticsNode().boundsInRoot
        assertTrue(lastCategory.bottom < dock.fetchSemanticsNode().boundsInRoot.top)
        ui.onNodeWithText("Usaha · QRIS").assertDoesNotExist()
        screenshot("kategori")
        ui.onNodeWithText("Biaya QRIS").performClick()
        ui.onNodeWithText("Tutup").assertExists()
        ui.onNodeWithText("Tutup").performClick()
        runBlocking {
            store.save(Plan(type = PlanType.LIMIT, name = ALL, amount = 60000))
            store.save(Plan(type = PlanType.GOAL, name = "Liburan", amount = 5000000, saved = 2200000))
            store.save(Plan(type = PlanType.BILL, name = "Internet", amount = 200000, due = 5))
        }
        ui.onNodeWithText("Beranda").performClick()
        val today = java.time.LocalDate.now()
        val data = report(runBlocking { store.entries().first() }, 2, today, preset(2, today))
        val excess = "Melebihi batas " + rupiah(data.expense - 60000)
        awaitText(excess)
        ui.onNodeWithText("Target pengeluaran").performClick()
        awaitText("Terpakai")
        ui.onNodeWithText(excess).assertExists()
        ui.onNodeWithText("Liburan").assertDoesNotExist()
        ui.onNodeWithText("Internet").assertDoesNotExist()
        screenshot("rencana")
        val app = ui.activity.application as Artago
        org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        app.alerts.refresh()
        val manager = app.getSystemService(android.app.NotificationManager::class.java)
        val target = runBlocking { store.plans().first().single() }
        fun notification() = manager.activeNotifications.find { it.tag == "limit-" + target.id }?.notification
        ui.waitUntil(5000) { notification() != null }
        fun title() = notification()?.extras?.getString(android.app.Notification.EXTRA_TITLE)
        assertEquals("Lewat batas " + rupiah(data.expense - 60000), title())
        assertEquals(R.drawable.ic_artago, notification()!!.smallIcon.resId)
        assertEquals(R.drawable.artago_logo, notification()!!.getLargeIcon().resId)
        assertNull(notification()!!.extras.getCharSequence(android.app.Notification.EXTRA_TEXT))
        assertNull(notification()!!.extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT))
        assertEquals(android.app.NotificationManager.IMPORTANCE_HIGH,
            manager.getNotificationChannel(notification()!!.channelId).importance)
        assertEquals("Makan · Lewat batas Rp500", target.copy(name = "Makan").alertTitle(60500))
        runBlocking { store.save(target.copy(amount = data.expense)) }
        awaitText("Batas tercapai")
        ui.waitUntil(5000) { notification() == null }
        runBlocking { store.save(target.copy(amount = data.expense - 1)) }
        awaitText("Melebihi batas Rp1")
        ui.waitUntil(5000) { notification() != null }
        assertEquals(0, notification()!!.flags and android.app.Notification.FLAG_ONLY_ALERT_ONCE)
        manager.cancel("limit-" + target.id, 1)
        runBlocking { store.save(target.copy(amount = data.expense - 2)) }
        ui.waitUntil(5000) {
            title() == "Lewat batas Rp2"
        }
        assertEquals(0, notification()!!.flags and android.app.Notification.FLAG_ONLY_ALERT_ONCE)
        runBlocking {
            store.save(Entry(0, 1, null, Kind.OUT, 1000, 0, "Makan", "Contoh", System.currentTimeMillis()))
        }
        ui.waitUntil(5000) { title() == "Lewat batas Rp1.002" }
        assertTrue(notification()!!.flags and android.app.Notification.FLAG_ONLY_ALERT_ONCE != 0)
        app.options.totalHidden = true
        app.alerts.refresh()
        runBlocking {
            store.save(target.copy(amount = data.expense - 3))
        }
        ui.waitUntil(5000) { title() == "Lewat batas Rp1.003" }
        app.options.totalHidden = false
        runBlocking { store.delete(target) }
        ui.waitUntil(5000) { notification() == null }
        ui.onNodeWithText("Tambah target").performClick()
        awaitText("Batas per bulan")
        listOf("2", "000", "000").forEach { ui.onNodeWithText(it).performClick() }
        ui.onNodeWithText("Rp2.000.000").performTouchInput { swipe(centerRight, centerLeft, 600) }
        ui.onNodeWithText("1").performClick()
        ui.onNodeWithText("Rp12.000.000").assertExists()
        ui.onNodeWithContentDescription("Hapus digit").performClick()
        ui.onNodeWithText("Simpan").performScrollTo().performClick()
        awaitText("Sisa " + rupiah(2000000 - data.expense - 1000))
        assertEquals(2000000L, runBlocking { store.plans().first().single().amount })
        sevenAccounts()
        backgroundReview()
    }

    private fun backgroundReview() {
        val app = ui.activity.application as Artago
        val store = app.database.store()
        val now = System.currentTimeMillis()
        fun post(id: Int, pkg: String = "example.test", time: Long = now,
                 text: String = "Pembayaran GoFood Rp12.345 berhasil"): android.service.notification.StatusBarNotification {
            val note = android.app.Notification.Builder(app, "fixture")
                .setSmallIcon(R.drawable.ic_artago).setContentText(text).build()
            return android.service.notification.StatusBarNotification(pkg, pkg, id, null, 1, 1, 0, note,
                android.os.Process.myUserHandle(), time)
        }
        val service = org.robolectric.Robolectric.buildService(Capture::class.java).create()
        assertFalse(app.options.automatic)
        ui.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        try {
            // No resumed Activity. The listener receives a payment from a linked source.
            service.get().onNotificationPosted(post(1))
            runBlocking {
                val item = kotlinx.coroutines.withTimeout(10000) { store.pending().first { it.isNotEmpty() }.single() }
                assertEquals(12345L, item.amount)
                assertFalse(store.entries().first().any { it.amount == 12345L })
                app.options.listeningSince = now - 120000L
                app.options.linkStarted("example.test", now - 60000L)
                app.inbox.receive(post(1), true)
                app.inbox.receive(post(2, pkg = "other.wallet"), false)
                app.inbox.receive(post(3, time = now - 70000L), true)
                app.inbox.receive(post(4, text = "Kode OTP Rp15.000 berhasil"), false)
                app.inbox.receive(post(5).also { it.notification.flags = android.app.Notification.FLAG_GROUP_SUMMARY }, false)
                assertEquals(listOf(item), store.pending().first())
                app.options.automatic = true
                app.inbox.receive(post(6, time = now - 1000L, text = "Pembayaran PLN Rp31.234 berhasil"), true)
                app.options.automatic = false
                assertEquals(2, store.pending().first().size)
                assertFalse(store.entries().first().any { it.amount == 31234L })
            }
        } finally {
            service.destroy()
            ui.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        }
        ui.onNodeWithText("Beranda").performClick()
        awaitText("Perlu ditinjau")
        ui.onNodeWithText("Perlu ditinjau").performClick()
        awaitText("Tinjauan · 2")
        ui.onAllNodesWithContentDescription("Detail").onFirst().performClick()
        ui.onNodeWithText("Konfirmasi pengeluaran").performClick()
        awaitText("Tinjauan · 1")
        runBlocking {
            app.inbox.receive(post(1), true)
            assertEquals(1, store.pending().first().size)
            assertEquals(1, store.entries().first().count { it.amount == 12345L })
        }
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
            val move = Suggestion("own", 1, "example.test", 9000, Kind.MOVE, 9999999, own = true, destinationId = 2)
            store.accept(move, true)
            store.accept(move, true)
            store.accept(move.copy(token = "credit", account = 2, kind = Kind.IN, destinationId = null), true)
            assertTrue(store.pending().first().isEmpty())
            val row = store.entries().first().first()
            assertEquals(3, store.entries().first().size)
            assertEquals(2L, row.target)
            assertEquals(0L, row.incoming + row.outgoing)
            store.accept(move.copy(token = "credit2", account = 2, kind = Kind.IN, destinationId = null), true)
            assertEquals("credit2", store.pending().first().single().token)
            store.resolve("credit2", null)
            store.accept(move.copy(token = "other", time = move.time + 20), true)
            assertEquals(1, store.pending().first().size)
            store.batch(ReviewBatch(store.pending().first(), true))
            assertTrue(store.pending().first().isEmpty())
            assertEquals(3, store.entries().first().size)
        }
    }
}
