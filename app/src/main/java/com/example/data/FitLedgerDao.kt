package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FitLedgerDao {
    @Query("SELECT * FROM members WHERE userId = :userId ORDER BY createdAtEpochMs DESC")
    fun observeMembers(userId: String): Flow<List<Member>>

    @Query("SELECT * FROM payments WHERE userId = :userId ORDER BY createdAtEpochMs DESC")
    fun observePayments(userId: String): Flow<List<PaymentRecord>>

    @Query("SELECT * FROM attendance WHERE userId = :userId ORDER BY checkInEpochMs DESC")
    fun observeAttendance(userId: String): Flow<List<AttendanceRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: Member)

    @Update
    suspend fun updateMember(member: Member)

    @Delete
    suspend fun deleteMember(member: Member)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: PaymentRecord)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(attendance: AttendanceRecord)

    @Transaction
    suspend fun insertMemberAndPayment(member: Member, payment: PaymentRecord?) {
        insertMember(member)
        if (payment != null) {
            insertPayment(payment)
        }
    }

    @Transaction
    suspend fun updateMemberAndInsertPayment(member: Member, payment: PaymentRecord) {
        updateMember(member)
        insertPayment(payment)
    }

    @Transaction
    suspend fun recordCheckIn(member: Member, attendance: AttendanceRecord) {
        updateMember(member)
        insertAttendance(attendance)
    }
}
