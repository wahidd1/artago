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
    val origin: String? = null, val merchantKey: String? = null, val automatic: Boolean? = null,
    val adjustment: Boolean? = null, val receiptMatched: Boolean? = null
) {
    val incoming get() = if (kind == Kind.IN && adjustment != true) amount else 0L
    val outgoing get() = if (adjustment == true) 0L else if (kind == Kind.OUT) amount else fee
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
    val amount: Long, val kind: Kind, val time: Long, val pending: Boolean = true,
    val own: Boolean? = null, val merchantKey: String? = null, val category: String? = null,
    val eventKey: String? = null, val reason: String? = null, val destinationId: Long? = null)

@Dao
interface Store {
    @Query("SELECT * FROM Account ORDER BY id") suspend fun backupAccounts(): List<Account>
    @Query("SELECT * FROM Entry ORDER BY id") suspend fun backupRows(): List<Entry>
    @Query("SELECT * FROM Plan WHERE type = 'LIMIT' ORDER BY id") suspend fun backupTargets(): List<Plan>
    @Query("SELECT NOT (EXISTS(SELECT 1 FROM Account) OR EXISTS(SELECT 1 FROM Entry) OR EXISTS(SELECT 1 FROM Plan) OR EXISTS(SELECT 1 FROM Suggestion))")
    suspend fun emptyLedger(): Boolean

    @Transaction suspend fun snapshot() = Archive(
        backupAccounts().map { it.copy(appId = null) }, backupRows(), backupTargets()
    )

    @Transaction suspend fun restore(archive: Archive) {
        archive.validate()
        check(emptyLedger())
        archive.accounts.forEach { save(it) }
        archive.rows.forEach { save(it) }
        archive.targets.forEach { save(it) }
    }


    @Query("SELECT * FROM Plan WHERE type = 'LIMIT' ORDER BY id") fun plans(): Flow<List<Plan>>
    @Upsert suspend fun save(plan: Plan)
    @Delete suspend fun delete(plan: Plan)
    @Query("SELECT * FROM Account WHERE active=1 AND appId=:pkg LIMIT 1")
    suspend fun linked(pkg: String): Account?
    @Query("SELECT * FROM Suggestion WHERE pending=1 ORDER BY time DESC")
    fun pending(): Flow<List<Suggestion>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun enqueue(item: Suggestion): Long
    @Query("SELECT EXISTS(SELECT 1 FROM Entry WHERE (source=:account OR target=:account) AND amount=:amount AND time BETWEEN :start AND :endTime)")
    suspend fun recorded(account: Long, amount: Long, start: Long, endTime: Long): Boolean
    @Query("SELECT EXISTS(SELECT 1 FROM Suggestion WHERE account=:account AND (eventKey=:eventKey OR (pending=1 AND amount=:amount)) AND time BETWEEN :start AND :endTime)")
    suspend fun seen(account: Long, amount: Long, eventKey: String?, start: Long, endTime: Long): Boolean
    @Query("SELECT category FROM Entry WHERE merchantKey=:key AND kind='OUT' AND automatic IS NOT 1 AND category!='' ORDER BY id DESC LIMIT 1")
    suspend fun learned(key: String): String?
    @Query("SELECT * FROM Account WHERE active=1") suspend fun allAccounts(): List<Account>
    @Query("SELECT * FROM Suggestion WHERE pending=1 AND account=:id AND kind='IN' AND amount=:value AND time BETWEEN :start AND :endTime")
    suspend fun receipts(id: Long, value: Long, start: Long, endTime: Long): List<Suggestion>
    @Query("SELECT * FROM Entry WHERE kind='MOVE' AND automatic=1 AND target=:id AND amount=:value AND time BETWEEN :start AND :endTime")
    suspend fun incomingMoves(id: Long, value: Long, start: Long, endTime: Long): List<Entry>
    @Transaction suspend fun confirmTransfer(action: QuickTransfer) {
        val e = action.entry()
        val active = allAccounts().map { it.id }
        require(e.valid() && e.source in active && e.target in active)
        check(finish(action.item.token) == 1)
        action.pair?.let { check(finish(it.token) == 1) }
        save(e)
    }
    @Transaction suspend fun batch(batch: ReviewBatch) {
        val ids = allAccounts().map { it.id }
        for (s in batch.items) {
            val e = batch.entry(s)
            check(finish(s.token) == 1)
            if (e != null) {
                require(e.valid() && e.source in ids && (e.target == null || e.target in ids))
                save(e)
            }
        }
    }
    @Transaction suspend fun accept(candidate: Suggestion, auto: Boolean) {
        val s = candidate.copy(category = candidate.merchantKey?.let { learned(it) } ?: candidate.category)
        val start = s.time - 3600000
        val end = s.time + 3600000
        val conflict = recorded(s.account, s.amount, start, end) || seen(s.account, s.amount, s.eventKey, start, end)
        val fresh = enqueue(if (conflict) s.copy(reason = "Kemungkinan duplikat atau pembaruan notifikasi") else s)
        if (fresh == -1L || !auto) return
        val target = s.destinationId
        if (s.kind == Kind.IN && s.own == true) {
            val transfer = incomingMoves(s.account, s.amount, s.time - 300000, s.time + 300000).singleOrNull()
            if (transfer != null && transfer.receiptMatched != true) {
                save(transfer.copy(receiptMatched = true))
                finish(s.token)
                return
            }
        }
        if (conflict) return
        if (s.kind == Kind.MOVE && s.own == true && target != null && target != s.account &&
            allAccounts().any { it.id == target } && !recorded(target, s.amount, start, end)) {
            val other = receipts(target, s.amount, s.time - 300000, s.time + 300000)
            val partner = other.singleOrNull()?.takeIf { it.own == true }
            if (other.isNotEmpty() && partner == null) return
            resolve(s.token, s.draft().copy(automatic = true, note = "Transfer internal", receiptMatched = partner != null), partner?.token)
        } else if (s.reason == null && s.kind == Kind.OUT && s.merchantKey != null && s.own != true) {
            resolve(s.token, s.draft().copy(automatic = true))
        }
    }
    @Query("UPDATE Suggestion SET pending=0, amount=0 WHERE token=:token AND pending=1")
    suspend fun finish(token: String): Int
    @Transaction suspend fun resolve(token: String, entry: Entry?, partner: String? = null) {
        if (finish(token) != 1) return
        if (partner != null) check(finish(partner) == 1)
        if (entry != null) save(entry)
    }
    @Query("SELECT * FROM Account ORDER BY active DESC, id") fun accounts(): Flow<List<Account>>
    @Query("SELECT * FROM Entry ORDER BY time DESC, id DESC") fun entries(): Flow<List<Entry>>
    @Upsert suspend fun save(account: Account)
    @Upsert suspend fun save(entry: Entry)
    @Delete suspend fun delete(entry: Entry)
}

@Database(entities = [Account::class, Entry::class, Suggestion::class, Plan::class], version = 5,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5)])
abstract class Ledger : RoomDatabase() {
    abstract fun store(): Store
}

fun preferred(accounts: List<Account>, entries: List<Entry>): Account? {
    val active = accounts.filter { it.active }
    val last = entries.firstOrNull { row ->
        row.kind == Kind.OUT && row.adjustment != true && row.origin == null && active.any { it.id == row.source }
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
