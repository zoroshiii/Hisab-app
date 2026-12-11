package com.example.hisab.data.db

import android.content.Context
import androidx.room.Room

object DatabaseProvider {
    @Volatile
    private var INSTANCE: HisabDatabase? = null

    fun getDatabase(context: Context): HisabDatabase {
        return INSTANCE ?: synchronized(this) {
            val instance = Room.databaseBuilder(
                context.applicationContext,
                HisabDatabase::class.java,
                "hisab_offline_ledger.db"
            ).build()
            INSTANCE = instance
            instance
        }
    }
}
