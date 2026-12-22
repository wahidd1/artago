package id.artago.mobile

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.time.*
import java.time.temporal.TemporalAdjusters
import java.text.NumberFormat
import java.util.Locale

val indonesia = Locale.forLanguageTag("id-ID")
fun rupiah(value: Long) = "Rp" + NumberFormat.getIntegerInstance(indonesia).format(value)
enum class Kind(val label: String) { OUT("Keluar"), IN("Masuk"), MOVE("Transfer") }
const val MERCHANT = "Merchant / Usaha"
const val QRIS = "Penjualan QRIS"

@Entity(indices = [Index(value = ["name"], unique = true)])
data class Account(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String, val type: String, val opening: Long?, val active: Boolean = true,
    val appId: String? = null
)

@Entity(indices = [Index("time"), Index("source"), Index("target")],
    foreignKeys = [
        ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["source"]),
        ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["target"])
    ])
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val source: Long, val target: Long?, val kind: Kind, val amount: Long,
    val fee: Long, val category: String, val note: String, val time: Long,
    val origin: String? = null
) {
    val incoming get() = if (kind == Kind.IN) amount else 0L
    val outgoing get() = if (kind == Kind.OUT) amount else fee
    fun valid() = amount in 1..999999999999L && fee in 0..999999999999L &&
        when (kind) {
            Kind.MOVE -> target != null && target != source && category != QRIS
            Kind.IN -> target == null && (fee == 0L || (category == QRIS && fee < amount))
            Kind.OUT -> target == null && fee == 0L && category != QRIS
        }
    fun delta(account: Long) = when (account) {
        target -> amount
        source -> if (kind == Kind.IN) amount - fee else -amount - fee
        else -> 0L
    }
    fun local(zone: ZoneId = ZoneId.systemDefault()) = Instant.ofEpochMilli(time).atZone(zone)
}

fun Suggestion.matchesTransfer(e: Entry): Boolean {
    if (e.kind != Kind.MOVE || kotlin.math.abs(e.time - time) > 86400000L) return false
    return when (kind) {
        Kind.IN -> account == e.target && amount == e.amount
        Kind.MOVE, Kind.OUT -> account == e.source && (amount == e.amount || amount == e.amount + e.fee)
    }
}

fun payout(merchant: Long, receipt: Suggestion? = null) = Entry(
    source = merchant, target = receipt?.account, kind = Kind.MOVE, amount = receipt?.amount ?: 0L,
    fee = 0, category = "", note = "Pencairan usaha",
    time = receipt?.time ?: System.currentTimeMillis(), origin = receipt?.appId
)

data class Period(val from: LocalDate, val to: LocalDate) {
    init { require(!to.isBefore(from)) }
    fun select(rows: List<Entry>, zone: ZoneId = ZoneId.systemDefault()): List<Entry> {
        val start = from.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = to.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return rows.filter { it.time >= start && it.time < end }
    }
}

fun preset(index: Int, day: LocalDate): Period {
    val monday = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return when (index) {
        1 -> Period(monday, monday.plusDays(6))
        2 -> Period(day.withDayOfMonth(1), day.withDayOfMonth(day.lengthOfMonth()))
        else -> Period(day, day)
    }
}

@Entity
data class Suggestion(@PrimaryKey val token: String, val account: Long, val appId: String,
    val amount: Long, val kind: Kind, val time: Long, val pending: Boolean = true)

@Dao
interface Store {
    @Query("SELECT * FROM Account WHERE active=1 AND appId=:pkg LIMIT 1")
    suspend fun linked(pkg: String): Account?
    @Query("SELECT * FROM Suggestion WHERE pending=1 ORDER BY time DESC")
    fun pending(): Flow<List<Suggestion>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun enqueue(item: Suggestion)
    @Query("UPDATE Suggestion SET pending=0, amount=0 WHERE token=:token AND pending=1")
    suspend fun finish(token: String): Int
    @Transaction suspend fun resolve(token: String, entry: Entry?) {
        if (finish(token) == 1 && entry != null) save(entry)
    }
    @Query("SELECT * FROM Account ORDER BY active DESC, id") fun accounts(): Flow<List<Account>>
    @Query("SELECT * FROM Entry ORDER BY time DESC, id DESC") fun entries(): Flow<List<Entry>>
    @Upsert suspend fun save(account: Account)
    @Upsert suspend fun save(entry: Entry)
    @Delete suspend fun delete(entry: Entry)
}

@Database(entities = [Account::class, Entry::class, Suggestion::class], version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)])
abstract class Ledger : RoomDatabase() {
    abstract fun store(): Store
}

fun preferred(accounts: List<Account>, entries: List<Entry>): Account? {
    val active = accounts.filter { it.active }
    val last = entries.firstOrNull { row ->
        row.kind == Kind.OUT && row.origin == null && active.any { it.id == row.source }
    }
    return active.find { it.id == last?.source } ?: active.firstOrNull { it.type != MERCHANT } ?: active.firstOrNull()
}

fun balancesOf(accounts: List<Account>, entries: List<Entry>): Map<Long, Long?> {
    val amounts = accounts.associate { it.id to it.opening }.toMutableMap()
    for (e in entries) {
        amounts[e.source]?.let { amounts[e.source] = it + e.delta(e.source) }
        e.target?.let { id -> amounts[id]?.let { amounts[id] = it + e.delta(id) } }
    }
    return amounts
}

fun signed(n: Long) = (if (n > 0) "+" else if (n < 0) "−" else "") + rupiah(kotlin.math.abs(n))

fun keypad(value: String, key: String): String = when {
    key == "hapus" -> value.dropLast(1)
    key == "reset" -> ""
    key.length + value.length > 12 || key.any { it !in '0'..'9' } -> value
    else -> (value + key).trimStart('0')
}
