package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [Member::class, PaymentRecord::class, AttendanceRecord::class],
    version = 1,
    exportSchema = false
)
abstract class FitLedgerDatabase : RoomDatabase() {
    abstract fun fitLedgerDao(): FitLedgerDao

    companion object {
        @Volatile
        private var instance: FitLedgerDatabase? = null

        fun getInstance(context: Context): FitLedgerDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FitLedgerDatabase::class.java,
                    "fitledger.db"
                ).build().also { instance = it }
            }
        }
    }
}
