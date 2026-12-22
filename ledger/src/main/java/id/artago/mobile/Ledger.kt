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

@Entity(indices = [Index(value = ["name"], unique = true)])
data class Account(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String, val type: String, val opening: Long?, val active: Boolean = true
)

@Entity(indices = [Index("time"), Index("source"), Index("target")],
    foreignKeys = [
        ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["source"]),
        ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["target"])
    ])
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val source: Long, val target: Long?, val kind: Kind, val amount: Long,
    val fee: Long, val category: String, val note: String, val time: Long
) {
    val incoming get() = if (kind == Kind.IN) amount else 0L
    val outgoing get() = if (kind == Kind.OUT) amount else fee
    fun valid() = amount in 1..999999999999L && fee in 0..999999999999L &&
        if (kind == Kind.MOVE) target != null && target != source else target == null && fee == 0L
    fun delta(account: Long) = when (account) {
        target -> amount
        source -> if (kind == Kind.IN) amount else -amount - fee
        else -> 0L
    }
    fun local(zone: ZoneId = ZoneId.systemDefault()) = Instant.ofEpochMilli(time).atZone(zone)
}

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

@Dao
interface Store {
    @Query("SELECT * FROM Account ORDER BY active DESC, id") fun accounts(): Flow<List<Account>>
    @Query("SELECT * FROM Entry ORDER BY time DESC, id DESC") fun entries(): Flow<List<Entry>>
    @Upsert suspend fun save(account: Account)
    @Upsert suspend fun save(entry: Entry)
    @Delete suspend fun delete(entry: Entry)
}

@Database(entities = [Account::class, Entry::class], version = 1)
abstract class Ledger : RoomDatabase() {
    abstract fun store(): Store
}
