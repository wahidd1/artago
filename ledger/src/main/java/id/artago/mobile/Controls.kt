package id.artago.mobile

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.*

val Conceal = compositionLocalOf { false }
@Composable fun visibleAmount(value: String) = if (Conceal.current) "••••••" else value

@Composable
fun Preferences(book: Book, accounts: List<Account>) {
    var identity by remember { mutableStateOf(false) }
    var alias by remember { mutableStateOf(book.options.aliases) }
    var stored by remember { mutableStateOf(alias.isNotBlank()) }
    var auto by remember { mutableStateOf(book.options.automatic) }

    Glass {
        Section("Pencatatan pintar")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Pencatatan otomatis", Modifier.weight(1f))
            Switch(auto, { auto = it; book.options.automatic = it })
        }
        Text("Pembayaran yang dikenali dan transfer ke rekening sendiri dengan nama serta bank tujuan yang cocok disimpan otomatis.", color = muted, fontSize = 14.sp)
        TextButton({ identity = true }) { Text(if (stored) "Identitas pemilik rekening · Aktif" else "Atur identitas pemilik rekening") }
        if (accounts.isNotEmpty()) OutlinedButton({ book.open(Reconcile) }, shape = corners) { Text("Cocokkan saldo") }
    }
    if (identity) AlertDialog(onDismissRequest = { identity = false }, title = { Text("Nama pemilik rekening") },
        text = {
            Column {
                Text("Masukkan nama lengkap seperti di notifikasi. Pisahkan variasi dengan tanda titik koma. Data hanya di HP ini.")
                OutlinedTextField(alias, { alias = it.take(240) }, label = { Text("Nama dan variasi") })
                Text("Nama dan tujuan harus cocok dengan satu rekening aktif agar transfer dicatat otomatis.", fontSize = 14.sp)
            }
        }, confirmButton = {
            TextButton({
                book.options.aliases = alias
                stored = alias.isNotBlank()
                identity = false
            }, enabled = alias.split(';', '\n').all { it.isBlank() || it.trim().length >= 4 }) { Text("Simpan") }
        }, dismissButton = { TextButton({ alias = book.options.aliases; identity = false }) { Text("Batal") } })
}

object Reconcile

@Composable
fun ReconcileScreen(book: Book, accounts: List<Account>, balances: Map<Long,Long?>) {
    var index by remember { mutableIntStateOf(0) }
    val account = accounts[index.coerceIn(accounts.indices)]
    val balance = balances[account.id]
    var actual by remember(account.id) { mutableStateOf("") }
    val diff = actual.toLongOrNull()?.let { if (balance == null) null else it - balance }
    Form(book, "Cocokkan saldo") {
        Choice("Rekening", account.name, accounts.map { it.name }) { index = it }
        if (balance == null) Text("Isi saldo awal rekening terlebih dahulu di Pengaturan.")
        else {
            Text("Tercatat " + rupiah(balance))
            Text("Saldo aktual", color = muted)
            Money(if (actual.isEmpty()) "Rp—" else rupiah(actual.toLong()), 34)
            if (diff != null) Text(if (diff == 0L) "Sudah sesuai" else "Selisih " + signed(diff), color = green)
            Text("Penyesuaian mengubah saldo tanpa menambah pemasukan atau pengeluaran.", color = muted)
            Pad(48.dp) { k ->
                actual = if (k == "0" && actual.isEmpty()) "0" else keypad(actual, k)
            }
            Action("Catat penyesuaian", diff != null && diff != 0L && !book.busy) {
                if (diff != null) book.commit(correction(account.id, diff))
            }
        }
    }
}

@Composable
fun CorrectionDetails(book: Book, entry: Entry, name: String) {
    Form(book, "Penyesuaian saldo") {
        Text(name)
        Money(signed(entry.delta(entry.source)), 32)
        Text("Penyesuaian ini hanya memengaruhi saldo. Hapus untuk membatalkan perubahan.")
        var confirm by remember { mutableStateOf(false) }
        TextButton({ confirm = true }) { Text("Hapus penyesuaian", color = coral) }
        if (confirm) AlertDialog(onDismissRequest = { confirm = false },
            title = { Text("Batalkan penyesuaian?") },
            confirmButton = { TextButton({ book.commit(entry, true) }) { Text("Hapus") } },
            dismissButton = { TextButton({ confirm = false }) { Text("Batal") } })
    }
}
