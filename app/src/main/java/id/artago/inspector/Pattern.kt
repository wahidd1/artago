package id.artago.inspector

object Pattern {
    private val ignore = Regex(
        """otp|verifikasi|kode|password|sandi|\bpin\b|rahasia|verification|security|login|masuk akun|promo|diskon|voucher|penawaran|jangan bagikan|one.time|passcode|token keamanan"""
    )
    private val transaction = Regex(
        """\b(bayar|pembayaran|membayar|transfer|ditransfer|dikirim|kirim|mengirim|menerima|terima|diterima|masuk|keluar|transaksi|pembelian|pengembalian|refund|cashback|isi ulang|top ?up|penarikan|payment|received|paid|sent)\b"""
    )
    private val allowed = ("bayar pembayaran membayar transfer ditransfer dikirim kirim mengirim menerima terima diterima masuk keluar transaksi pembelian pengembalian refund cashback isi ulang top up topup penarikan payment received paid sent " +
        "berhasil sukses gagal dibatalkan tertunda diproses sedang berhasilnya saldo dana sebesar sejumlah senilai melalui dari ke di untuk pada dengan menggunakan telah anda biaya admin total sisa waktu tanggal pukul jam bank rekening qris gopay shopeepay seabank tunai uang merchant successful failed pending to from at").split(" ").toSet()
    private val token = Regex("""(?:rp\.?|idr)\s*\d+(?:[.,]\d+)*|[\p{L}\p{N}]+|[.,:!?()/+-]""")

    fun mask(fields: List<String>): List<String>? {
        val values = fields.map { it.lowercase() }
        val all = values.joinToString(" ")
        if (ignore.containsMatchIn(all) || !transaction.containsMatchIn(all)) return null
        return values.map { field ->
            token.findAll(field).take(80).map {
                val word = it.value
                when {
                    word in allowed -> word
                    word.startsWith("rp") && word.any(Char::isDigit) -> "Rp[nominal]"
                    word.startsWith("idr") && word.any(Char::isDigit) -> "IDR[nominal]"
                    word.length == 1 && !word.first().isLetterOrDigit() -> word
                    else -> "[…]"
                }
            }.joinToString(" ")
        }
    }
}
