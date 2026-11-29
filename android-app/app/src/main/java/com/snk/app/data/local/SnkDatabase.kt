package com.snk.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FoodRecordDraftEntity::class,
        CachedFoodRecordEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class SnkDatabase : RoomDatabase() {
    abstract fun foodRecordDraftDao(): FoodRecordDraftDao

    abstract fun cachedFoodRecordDao(): CachedFoodRecordDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE food_record_drafts ADD COLUMN is_public INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cached_food_records (
                        id INTEGER NOT NULL PRIMARY KEY,
                        user_id INTEGER NOT NULL,
                        food_item_id INTEGER NOT NULL,
                        food_name TEXT NOT NULL,
                        food_item_type TEXT NOT NULL,
                        food_category TEXT NOT NULL,
                        food_subcategory TEXT,
                        food_brand TEXT,
                        food_cover_image_url TEXT,
                        source_type TEXT NOT NULL,
                        is_public INTEGER NOT NULL,
                        rating INTEGER NOT NULL,
                        verdict TEXT NOT NULL,
                        quick_tags TEXT NOT NULL,
                        comment TEXT,
                        price REAL,
                        location TEXT,
                        like_count INTEGER NOT NULL,
                        record_time TEXT NOT NULL,
                        created_at TEXT NOT NULL,
                        updated_at TEXT NOT NULL,
                        primary_image_url TEXT,
                        primary_thumbnail_url TEXT,
                        search_blob TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_cached_food_records_user_id_record_time ON cached_food_records (user_id, record_time)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_cached_food_records_user_id_food_item_id ON cached_food_records (user_id, food_item_id)",
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_food_records ADD COLUMN food_barcode TEXT")
                db.execSQL("ALTER TABLE cached_food_records ADD COLUMN images_serialized TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cached_food_records ADD COLUMN pinyin_blob TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE food_record_drafts ADD COLUMN verdict TEXT NOT NULL DEFAULT 'neutral'")
                db.execSQL("ALTER TABLE food_record_drafts ADD COLUMN quick_tags TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE food_record_drafts ADD COLUMN price REAL")
                db.execSQL("ALTER TABLE food_record_drafts ADD COLUMN location TEXT")
                db.execSQL("ALTER TABLE food_record_drafts ADD COLUMN local_image_paths TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE food_record_drafts ADD COLUMN is_new_food INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
