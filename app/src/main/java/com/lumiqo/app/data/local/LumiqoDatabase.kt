package com.lumiqo.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [PdfFileEntity::class, NotificationEntity::class], version = 2, exportSchema = false)
abstract class LumiqoDatabase : RoomDatabase() {
    abstract fun pdfDao(): PdfDao
    abstract fun notificationDao(): NotificationDao

    companion object {
        @Volatile
        private var INSTANCE: LumiqoDatabase? = null

        fun getDatabase(context: Context): LumiqoDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    LumiqoDatabase::class.java,
                    "lumiqo_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
