package com.ajoshua.recipeexplorer.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RecipeEntity::class, FeedEntryEntity::class, BookmarkEntity::class, FeedMetaEntity::class,
        CookProgressEntity::class, CompletionEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun recipeDao(): RecipeDao
}

/** v2 adds cook mode. Only new tables, so bookmarks and the cache carry over untouched. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `cook_progress` (`recipeId` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                "`ingredientsDone` TEXT NOT NULL, `stepsDone` TEXT NOT NULL, PRIMARY KEY(`recipeId`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `completions` (`recipeId` INTEGER NOT NULL, `timesCompleted` INTEGER NOT NULL, " +
                "`lastCompletedAt` INTEGER NOT NULL, PRIMARY KEY(`recipeId`))",
        )
    }
}
