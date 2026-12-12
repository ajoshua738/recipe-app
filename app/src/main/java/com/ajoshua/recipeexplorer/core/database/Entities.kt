package com.ajoshua.recipeexplorer.core.database

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Every recipe the app has seen, stored once. Upserted, never wiped by a refresh. */
@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val imageUrl: String?,
    val cuisine: String,
    val difficulty: String,
    val mealTypes: List<String>,
    val tags: List<String>,
    val ingredients: List<String>,
    val instructions: List<String>,
    val prepMinutes: Int,
    val cookMinutes: Int,
    val servings: Int,
    val caloriesPerServing: Int,
    val rating: Double,
    val reviewCount: Int,
    val updatedAt: Long,
)

/** Browse order. Rewritten on pull-to-refresh without touching recipes or bookmarks. */
@Entity(tableName = "feed", indices = [Index(value = ["recipeId"], unique = true)])
data class FeedEntryEntity(
    @PrimaryKey val position: Int,
    val recipeId: Int,
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val recipeId: Int,
    val savedAt: Long,
)

/** Single row: the feed's total on the server and when it was last refreshed. */
@Entity(tableName = "feed_meta")
data class FeedMetaEntity(
    @PrimaryKey val id: Int = 0,
    val total: Int,
    val lastRefreshedAt: Long,
)

/** A cook in progress: the ticked ingredient and step positions, as "0,2,5", and when last ticked. */
@Entity(tableName = "cook_progress")
data class CookProgressEntity(
    @PrimaryKey val recipeId: Int,
    val updatedAt: Long,
    val ingredientsDone: String,
    val stepsDone: String,
)

/** A recipe cooked to the end at least once: how often and when last. */
@Entity(tableName = "completions")
data class CompletionEntity(
    @PrimaryKey val recipeId: Int,
    val timesCompleted: Int,
    val lastCompletedAt: Long,
)

/** A completed recipe with its completion record and bookmark flag. */
data class CompletedRow(
    @Embedded val recipe: RecipeEntity,
    val isBookmarked: Boolean,
    val timesCompleted: Int,
    val lastCompletedAt: Long,
)

/** A recipe joined with whether it's bookmarked. */
data class RecipeRow(
    @Embedded val recipe: RecipeEntity,
    val isBookmarked: Boolean,
)
