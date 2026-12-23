package id.artago.mobile

import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.*
import java.time.*
import kotlinx.coroutines.*

object BackupPage
private enum class Step { HOME, CODE, VERIFY, READ, PREVIEW, DONE }

@Composable
fun BackupScreen(book: Book, pending: Int, hasData: Boolean) {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(Step.HOME) }
    var code by remember { mutableStateOf("") }
    var typed by remember { mutableStateOf("") }
    var file by remember { mutableStateOf<Uri?>(null) }
    var preview by remember { mutableStateOf<Archive?>(null) }
    var canRestore by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val window = LocalActivity.current!!.window
    DisposableEffect(window) {
        val flag = WindowManager.LayoutParams.FLAG_SECURE
        val protect = window.attributes.flags and flag == 0
        if (protect) window.addFlags(flag)
        onDispose { if (protect) window.clearFlags(flag) }
    }
    fun runTask(error: String, task: suspend () -> Unit) {
        if (book.busy) return
        book.busy = true
        message = ""
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                task()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message = error
            } finally { book.busy = false }
        }
    }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null && step == Step.VERIFY && code.isNotEmpty()) {
            val key = code
            runTask("Cadangan gagal diverifikasi. Jangan gunakan file ini. Coba lagi di folder lokal.") {
                withContext(Dispatchers.IO) {
                    val snapshot = book.store.snapshot()
                    val bytes = snapshot.encode(key)
                    checkNotNull(resolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                    val saved = checkNotNull(resolver.openInputStream(uri)).use { decodeBackup(it, key) }
                    check(saved == snapshot)
                }
                code = ""
                typed = ""
                message = "Cadangan tersimpan dan berhasil dibaca ulang. Simpan kode terpisah dari file."
                step = Step.DONE
            }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            file = uri
            typed = ""
            step = Step.READ
        }
    }
    Form(book, "Cadangan & pemulihan") {
        when (step) {
            Step.HOME -> {
                Text("Cadangan terenkripsi", color = primaryAccent, fontSize = 20.sp)
                Text("Simpan sumber dana, transaksi, penyesuaian saldo dan target pengeluaran ke file .artago.")
                Text("Sebanyak $pending saran tertunda tidak disalin. Nama pemilik di Pengaturan, tautan aplikasi bank dan izin juga tidak disalin.", color = muted)
                Action("Buat cadangan", hasData) {
                    code = recoveryCode()
                    step = Step.CODE
                }
                HorizontalDivider(color = line)
                Text("Periksa file tanpa mengubah catatan. Pemulihan hanya tersedia jika buku masih kosong.", color = muted)
                GlassButton({ open.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth()) {
                    Text("Periksa atau pulihkan file")
                }
            }
            Step.CODE -> {
                Text("Simpan kode pemulihan", fontSize = 20.sp)
                Text("Kode ini hanya berlaku untuk file baru ini. Catat di tempat aman terpisah dari HP. Jika hilang, file tidak bisa dibuka.")
                Glass {
                    code.chunked(16).forEach { Text(it.chunked(4).joinToString(" "), color = primaryAccent,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 19.sp) }
                }
                Action("Sudah dicatat") { step = Step.VERIFY }
            }
            Step.VERIFY, Step.READ -> {
                val saving = step == Step.VERIFY
                Text(if (saving) "Masukkan ulang kode sebelum memilih lokasi file." else "Masukkan kode pemulihan file ini.")
                OutlinedTextField(typed, {
                    typed = normalizeCode(it).take(32)
                    message = ""
                }, Modifier.fillMaxWidth().liquid(!book.busy, nativeDrag = true), enabled = !book.busy, singleLine = true,
                    shape = corners, colors = glassFields(), label = { Text("Kode pemulihan") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                Text("${typed.length} / 32 karakter", color = muted)
                if (saving) {
                    if (typed.length == 32 && typed != code) Text("Kode belum cocok.", color = coral)
                    Action("Pilih lokasi file", !book.busy && typed == code) {
                        create.launch("Artago-${LocalDate.now()}.artago")
                    }
                    GlassButton({ typed = ""; step = Step.CODE }, enabled = !book.busy) { Text("Lihat kode lagi") }
                } else Action("Periksa file", completeCode(typed) && !book.busy) {
                    val key = typed
                    val uri = checkNotNull(file)
                    runTask("File tidak bisa dibuka. Periksa kode, versi, dan kondisi file. Data lokal tetap utuh.") {
                        preview = withContext(Dispatchers.IO) {
                            checkNotNull(resolver.openInputStream(uri)).use { decodeBackup(it, key) }
                        }
                        canRestore = book.store.emptyLedger()
                        typed = ""
                        step = Step.PREVIEW
                    }
                }
            }
            Step.PREVIEW -> {
                val data = checkNotNull(preview)
                Text("Cadangan terverifikasi", color = primaryAccent, fontSize = 19.sp)
                Glass {
                    Text("${data.accounts.size} sumber dana")
                    Text("${data.rows.size} transaksi")
                    Text("${data.targets.size} target pengeluaran")
                    data.rows.maxByOrNull { it.time }?.let {
                        Text("Transaksi terakhir " + it.local().format(dateFmt), color = muted)
                    }
                }
                if (canRestore && !hasData) {
                    Text("Setelah pemulihan, hubungkan ulang aplikasi bank dan periksa izin notifikasi.")
                    Action("Pulihkan ke buku kosong", !book.busy) {
                        runTask("Pemulihan dibatalkan. Periksa ruang penyimpanan dan pastikan buku kosong.") {
                            book.store.restore(data)
                            message = "Data berhasil dipulihkan. Periksa saldo dan tautkan aplikasi bank di Pengaturan."
                            step = Step.DONE
                        }
                    }
                } else Text("Buku ini sudah berisi data. Pemulihan dinonaktifkan agar catatan tetap utuh.", color = muted)
            }
            Step.DONE -> Text("Selesai", color = primaryAccent, fontSize = 21.sp)
        }
        if (book.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotEmpty()) Text(message, color = if (step == Step.DONE) primaryAccent else coral)
        if (step == Step.DONE || step == Step.PREVIEW) GlassButton({ book.open(null) }, enabled = !book.busy) { Text("Tutup") }
    }
}
