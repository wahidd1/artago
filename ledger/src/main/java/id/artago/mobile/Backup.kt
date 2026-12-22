package id.artago.mobile

import java.io.*
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val MAX_BYTES = 16 * 1024 * 1024
private val header = "ARTAGO/1".toByteArray()
private val random = SecureRandom()

fun recoveryCode() = ByteArray(16).also(random::nextBytes).joinToString("") { "%02X".format(it) }
fun normalizeCode(text: String) = text.filterNot { it.isWhitespace() || it == '-' }.uppercase()
fun completeCode(text: String) = normalizeCode(text).matches(Regex("[0-9A-F]{32}"))

data class Archive(val accounts: List<Account>, val rows: List<Entry>, val targets: List<Plan>) {
    fun validate() {
        val ids = accounts.map { it.id }.toSet()
        require(accounts.isNotEmpty() || targets.isNotEmpty())
        require(ids.size == accounts.size && ids.all { it > 0 })
        require(accounts.map { it.name }.distinct().size == accounts.size)
        require(accounts.all { it.name.isNotBlank() && it.appId == null })
        require(rows.distinctBy { it.id }.size == rows.size)
        require(rows.all { it.id > 0 && it.valid() && it.source in ids && (it.target == null || it.target in ids) })
        require(targets.distinctBy { it.id }.size == targets.size)
        require(targets.distinctBy { it.name }.size == targets.size)
        require(targets.all { it.id > 0 && it.type == PlanType.LIMIT && it.amount in 1..999999999999L })
    }
}

private fun DataOutputStream.flag(value: Boolean?) = writeByte(when (value) {
    null -> 0
    true -> 1
    false -> 2
})
private fun DataInputStream.flag() = when (readUnsignedByte()) {
    0 -> null
    1 -> true
    2 -> false
    else -> error("Invalid flag")
}
private fun DataInputStream.count() = readInt().also { require(it in 0..100000) }
private fun cipher(mode: Int, code: String, nonce: ByteArray): Cipher {
    require(completeCode(code))
    val key = normalizeCode(code).chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    return Cipher.getInstance("AES/GCM/NoPadding").apply {
        init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        updateAAD(header)
    }
}

fun Archive.encode(code: String): ByteArray {
    validate()
    val buffer = ByteArrayOutputStream()
    DataOutputStream(buffer).use {
        with(it) {
            writeInt(accounts.size)
            for (a in accounts) {
                writeLong(a.id)
                writeUTF(a.name)
                writeUTF(a.type)
                writeBoolean(a.opening != null)
                a.opening?.let(::writeLong)
                writeBoolean(a.active)
            }
            writeInt(rows.size)
            for (e in rows) {
                writeLong(e.id)
                writeLong(e.source)
                writeLong(e.target ?: 0L)
                writeUTF(e.kind.name)
                writeLong(e.amount)
                writeLong(e.fee)
                writeUTF(e.category)
                writeUTF(e.note)
                writeLong(e.time)
                writeUTF(e.origin.orEmpty())
                writeUTF(e.merchantKey.orEmpty())
                flag(e.automatic)
                flag(e.adjustment)
                flag(e.receiptMatched)
                require(size() <= MAX_BYTES)
            }
            writeInt(targets.size)
            for (p in targets) {
                writeLong(p.id)
                writeUTF(p.name)
                writeLong(p.amount)
            }
        }
    }
    val nonce = ByteArray(12).also(random::nextBytes)
    val file = header + nonce + cipher(Cipher.ENCRYPT_MODE, code, nonce).doFinal(buffer.toByteArray())
    require(file.size <= MAX_BYTES && maxOf(accounts.size, rows.size, targets.size) <= 100000)
    return file
}

fun decodeBackup(input: InputStream, code: String): Archive {
    val source = DataInputStream(input)
    require(ByteArray(header.size).also { source.readFully(it) }.contentEquals(header))
    val nonce = ByteArray(12).also { source.readFully(it) }
    val bytes = ByteArrayOutputStream()
    val block = ByteArray(8192)
    while (true) {
        val n = source.read(block)
        if (n < 0) break
        require(n > 0 && bytes.size() + n + header.size + nonce.size <= MAX_BYTES)
        bytes.write(block, 0, n)
    }
    val payload = cipher(Cipher.DECRYPT_MODE, code, nonce).doFinal(bytes.toByteArray())
    return with(DataInputStream(payload.inputStream())) {
        val accounts = List(count()) {
            Account(readLong(), readUTF(), readUTF(), if (readBoolean()) readLong() else null, readBoolean())
        }
        val entries = List(count()) {
            Entry(readLong(), readLong(), readLong().takeUnless { it == 0L }, Kind.valueOf(readUTF()),
                readLong(), readLong(), readUTF(), readUTF(), readLong(),
                readUTF().ifEmpty { null }, readUTF().ifEmpty { null }, flag(), flag(), flag())
        }
        val plans = List(count()) { Plan(readLong(), PlanType.LIMIT, readUTF(), readLong()) }
        require(read() == -1)
        Archive(accounts, entries, plans).also { it.validate() }
    }
}
