package id.artago.mobile

import android.content.Context
import java.security.MessageDigest

class LocalOptions(context: Context) {
    private val prefs = context.getSharedPreferences("options", Context.MODE_PRIVATE)
    private val ownerFile = context.filesDir.resolve("owner.txt")
    var aliases: String
        get() = if (ownerFile.isFile) ownerFile.readText().trim() else ""
        set(value) { ownerFile.writeText(value.trim()) }
    // 1.0 starts in review mode even if 0.x previously allowed automatic posting.
    var automatic: Boolean
        get() = prefs.getBoolean("auto_after_review_update", false)
        set(value) { prefs.edit().putBoolean("auto_after_review_update", value).apply() }
    // Do not replay alerts that predate linking the source or enabling access.
    fun linkStarted(pkg: String, time: Long) {
        prefs.edit().putLong("linked:$pkg", time).apply()
    }
    fun linkedSince(pkg: String) = prefs.getLong("linked:$pkg", 0L)
    var listeningSince: Long
        get() = prefs.getLong("listeningSince", 0L)
        set(value) { prefs.edit().putLong("listeningSince", value).apply() }
    var totalHidden: Boolean
        get() = prefs.getBoolean("hidden", false)
        set(value) { prefs.edit().putBoolean("hidden", value).apply() }
    var last: Long
        get() = prefs.getLong("last", 0L)
        set(value) { prefs.edit().putLong("last", value).apply() }
}

private fun digest(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
    .joinToString("") { "%02x".format(it) }

private val merchants = mapOf(
    "GoFood" to "Makan", "GoRide" to "Transportasi", "GoCar" to "Transportasi",
    "Indomaret" to "Belanja", "Alfamart" to "Belanja", "PLN" to "Tagihan"
)
private val gap = Regex("""\s+""")
private val risky = Regex("""\b(transfer|dikirim|mengirim|top\s?up|isi ulang|biaya|cashback|saldo|akan|belum|tidak|batal|tolak|ditolak|coba|dapatkan|hingga|maksimal|minimum|gagal|reversal|reversed|unsuccessful|jika|pencairan|pengembalian|menerima|diterima|masuk)\b""")
private val paid = Regex("""\b(pembayaran|pembelian|bayar)\b.{0,110}\b(berhasil|sukses)\b""")
private val currency = Regex("""\b(rp|idr)\.?\s*\d""")

fun recognize(account: Account, fields: List<String>, names: String, key: String, time: Long): Suggestion? {
    val business = account.type == MERCHANT
    val (kind, amount) = Detect.parse(fields, business) ?: return null
    val parts = fields.map { it.lowercase().trim().replace(gap, " ") }.distinct()
    val text = parts.joinToString(" ")
    val own = names.split(';', '\n').any { raw ->
        val name = raw.trim().lowercase().replace(gap, " ")
        name.length >= 4 && parts.any { Regex("""(?<![\p{L}\d])""" + Regex.escape(name) + """(?![\p{L}\d])""").containsMatchIn(it) }
    }
    val merchant = if (kind == Kind.OUT) merchants.keys.singleOrNull {
        Regex("\\b" + it.lowercase() + "\\b").containsMatchIn(text)
    } else null
    val category = if (business && kind == Kind.IN) QRIS else merchants[merchant]
    val reason = when {
        own -> "Nama pemilik cocok · periksa transfer internal"
        business -> "Periksa transaksi usaha dan biaya"
        kind != Kind.OUT -> "Periksa asal dan tujuan dana"
        merchant == null -> "Periksa penerima pembayaran"
        risky.containsMatchIn(text) || !paid.containsMatchIn(text) || currency.findAll(text).count() != 1 ->
            "Format pembayaran perlu diperiksa"
        else -> null
    }
    return Suggestion(digest(listOf(key, time, amount, kind).joinToString("|")), account.id,
        requireNotNull(account.appId), amount, kind, time, own = own, merchantKey = merchant,
        category = category, eventKey = digest(key), reason = reason)
}

fun Suggestion.draft() = Entry(source = account, target = destinationId, kind = kind, amount = amount,
    fee = 0, category = category.orEmpty(), note = merchantKey.orEmpty(), time = time,
    origin = appId, merchantKey = merchantKey)

fun Suggestion.pairWith(others: List<Suggestion>): Suggestion? {
    fun opposite(a: Suggestion, b: Suggestion) = a.account != b.account && a.amount == b.amount &&
        kotlin.math.abs(a.time - b.time) <= 300000 &&
        ((a.kind == Kind.MOVE && b.kind == Kind.IN) || (b.kind == Kind.MOVE && a.kind == Kind.IN))
    val other = others.singleOrNull { opposite(this, it) } ?: return null
    return other.takeIf { others.count { opposite(other, it) } == 1 }
}

fun correction(id: Long, difference: Long) = Entry(source = id, target = null,
    kind = if (difference > 0) Kind.IN else Kind.OUT, amount = kotlin.math.abs(difference), fee = 0,
    category = "", note = "Penyesuaian saldo", time = System.currentTimeMillis(), adjustment = true)


// Compare recipient fragments in memory. No bank message or account number is persisted.
private fun wordsOf(value: String) = value.lowercase().replace(Regex("""[^\p{L}\d]+"""), " ").trim()

private fun bankLabel(value: String): String = wordsOf(value)
    .removePrefix("bank ").replace("sea bank", "seabank")

fun destination(source: Long, fields: List<String>, aliases: String, accounts: List<Account>): Long? {
    val text = fields.map(::wordsOf).distinct().joinToString(" ")
    if (Regex("""\b(dari|from|diterima|masuk|menerima|belum|tertunda|menunggu|gagal|pending|biaya|admin|fee|jika|tidak|batal|akan|reversal)\b""").containsMatchIn(text)) return null
    val names = aliases.split(';', '\n').map(::wordsOf).filter { it.length >= 5 && ' ' in it }
    val compact = text.replace("sea bank", "seabank")
    val options = accounts.filter { it.active && it.id != source && it.type != "Tunai" }
    val matches = options.filter { a ->
        val label = bankLabel(a.name)
        val bank = if (label.startsWith("seabank ")) "seabank" else label
        bank.length >= 3 && names.any { name ->
            val pattern = """(?:^|\b(?:ke|tujuan|to|penerima|transfer|berhasil) )(?:bank )?""" +
                Regex.escape(bank) + """ (?:a n |an |atas nama )?""" + Regex.escape(name) +
                """(?=$| (?:rp|idr|berhasil|sukses|sebesar|pada|via|tanggal|pukul|dengan|telah|senilai|ref|menggunakan|sejumlah|jam|no|\d+)\b)"""
            Regex(pattern).containsMatchIn(compact) || fields.any { Regex(pattern).containsMatchIn(wordsOf(it).replace("sea bank","seabank")) }
        }
    }
    return matches.singleOrNull()?.id
}

data class ReviewBatch(val items: List<Suggestion>, val discard: Boolean, val target: Long? = null) {
    fun entry(s: Suggestion): Entry? {
        if (discard) return null
        return if (s.kind == Kind.MOVE) s.draft().copy(target = s.destinationId ?: target, note = "Transfer internal")
        else s.draft()
    }
}


data class QuickTransfer(val item: Suggestion, val otherAccount: Long, val pair: Suggestion?) {
    fun entry(): Entry {
        val incoming = item.kind == Kind.IN
        val sent = if (incoming) pair else item
        require(item.own == true && item.account != otherAccount)
        if (pair != null) {
            require(pair.account == otherAccount && item.pairWith(listOf(item, pair)) == pair)
            require(sent?.destinationId == null || sent.destinationId == (if (incoming) item.account else otherAccount))
        }
        return Entry(source = if (incoming) otherAccount else item.account,
            target = if (incoming) item.account else otherAccount, kind = Kind.MOVE,
            amount = item.amount, fee = 0, category = "", note = "Transfer internal",
            time = sent?.time ?: item.time, origin = sent?.appId ?: item.appId, receiptMatched = pair != null)
    }
}

fun Suggestion.partnerIn(pending: List<Suggestion>, active: List<Account>) = pairWith(pending)?.takeIf { p ->
    (destinationId == null || destinationId == p.account) &&
    (p.destinationId == null || p.destinationId == account) &&
    active.any { it.id == p.account } && active.any { it.id == account }
}
