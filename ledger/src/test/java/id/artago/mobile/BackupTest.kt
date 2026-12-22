package id.artago.mobile

import org.junit.Assert.*
import org.junit.Test

class BackupTest {
    private val data = Archive(
        listOf(Account(1,"Kas","Tunai",null), Account(9,"Usaha",MERCHANT,50000,false)),
        listOf(
            Entry(1,9,null,Kind.IN,50000,500,QRIS,"Contoh 💳",123L,"test","sample",true),
            Entry(2,9,1,Kind.MOVE,49000,500,"","",124L,receiptMatched = true),
            Entry(3,1,null,Kind.OUT,1000,0,"","Selisih",125L,adjustment = true)
        ),
        listOf(Plan(2,PlanType.LIMIT,ALL,10000))
    )
    @Test fun preservesRecords() {
        val code = recoveryCode()
        val bytes = data.encode(code)
        assertFalse(bytes.contentEquals(data.encode(code)))
        assertEquals(data, decodeBackup(bytes.inputStream(), code.lowercase().chunked(4).joinToString(" ")))
    }
    @Test fun rejectsWrongCode() {
        val bytes = data.encode(recoveryCode())
        assertThrows(java.security.GeneralSecurityException::class.java) {
            decodeBackup(bytes.inputStream(), recoveryCode())
        }
    }
    @Test fun rejectsDamage() {
        val code = recoveryCode()
        val bytes = data.encode(code)
        assertThrows(java.security.GeneralSecurityException::class.java) {
            decodeBackup(bytes.copyOf(bytes.size - 1).inputStream(), code)
        }
        bytes[30] = (bytes[30].toInt() xor 1).toByte()
        assertThrows(java.security.GeneralSecurityException::class.java) { decodeBackup(bytes.inputStream(), code) }
        bytes[0] = 0
        assertThrows(IllegalArgumentException::class.java) { decodeBackup(bytes.inputStream(), code) }
    }
    @Test fun rejectsMissingTransferDestination() {
        assertThrows(IllegalArgumentException::class.java) {
            data.copy(accounts = data.accounts.drop(1)).encode(recoveryCode())
        }
    }
}
