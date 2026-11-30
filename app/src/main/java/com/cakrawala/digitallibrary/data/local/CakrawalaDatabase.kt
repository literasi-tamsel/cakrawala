package com.cakrawala.digitallibrary.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.cakrawala.digitallibrary.data.local.dao.ArticleDao
import com.cakrawala.digitallibrary.data.local.dao.BannerDao
import com.cakrawala.digitallibrary.data.local.dao.BookDao
import com.cakrawala.digitallibrary.data.local.dao.BookmarkDao
import com.cakrawala.digitallibrary.data.local.dao.CategoryDao
import com.cakrawala.digitallibrary.data.local.entity.ArticleEntity
import com.cakrawala.digitallibrary.data.local.entity.BannerEntity
import com.cakrawala.digitallibrary.data.local.entity.BookEntity
import com.cakrawala.digitallibrary.data.local.entity.BookmarkEntity
import com.cakrawala.digitallibrary.data.local.entity.CategoryEntity

@Database(
    entities = [
        BookEntity::class,
        CategoryEntity::class,
        ArticleEntity::class,
        BannerEntity::class,
        BookmarkEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class CakrawalaDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun categoryDao(): CategoryDao
    abstract fun articleDao(): ArticleDao
    abstract fun bannerDao(): BannerDao
    abstract fun bookmarkDao(): BookmarkDao

    companion object {
        @Volatile
        private var INSTANCE: CakrawalaDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE books ADD COLUMN isInReadingHistory INTEGER NOT NULL DEFAULT 0")
                database.execSQL("UPDATE books SET isInReadingHistory = CASE WHEN progress > 0 THEN 1 ELSE 0 END")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE books ADD COLUMN isPdfPageCountVerified INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getDatabase(context: Context): CakrawalaDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    CakrawalaDatabase::class.java,
                    "cakrawala_database"
                )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .fallbackToDestructiveMigration(true)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
