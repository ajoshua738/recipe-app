package com.ajoshua.recipeexplorer.core.ui

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import com.ajoshua.recipeexplorer.R
import com.ajoshua.recipeexplorer.core.model.AppError
import com.ajoshua.recipeexplorer.core.model.Recipe
import java.util.Date
import java.util.Locale

fun Context.formatMinutes(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> getString(R.string.minutes_short, minutes)
        rest == 0 -> getString(R.string.hours_short, hours)
        else -> getString(R.string.hours_minutes_short, hours, rest)
    }
}

fun formatRating(rating: Double): String = String.format(Locale.getDefault(), "%.1f", rating)

/** "2:41 PM" today, otherwise "8 Dec". */
fun Context.formatSavedTime(millis: Long): String =
    if (DateUtils.isToday(millis)) DateFormat.getTimeFormat(this).format(Date(millis))
    else DateUtils.formatDateTime(this, millis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)

/** What a screen reader says for a card: the whole row in one sentence. */
fun Context.describeRecipe(recipe: Recipe): String = buildList {
    add(recipe.name)
    if (recipe.cuisine.isNotEmpty()) add(recipe.cuisine)
    if (recipe.totalMinutes > 0) add(resources.getQuantityString(R.plurals.a11y_minutes, recipe.totalMinutes, recipe.totalMinutes))
    add(resources.getQuantityString(R.plurals.a11y_rating, recipe.reviewCount, formatRating(recipe.rating), recipe.reviewCount))
    if (recipe.difficulty.isNotEmpty()) add(recipe.difficulty)
}.joinToString(", ")

data class ErrorText(val title: Int, val body: Int, val short: Int)

fun AppError.text(): ErrorText = when (this) {
    AppError.NoInternet -> ErrorText(R.string.error_offline_title, R.string.error_offline_body, R.string.error_offline_short)
    AppError.Timeout -> ErrorText(R.string.error_timeout_title, R.string.error_timeout_body, R.string.error_timeout_short)
    AppError.RateLimited -> ErrorText(R.string.error_rate_title, R.string.error_rate_body, R.string.error_rate_short)
    AppError.BadData -> ErrorText(R.string.error_data_title, R.string.error_data_body, R.string.error_data_short)
    AppError.NotFound, is AppError.Server -> ErrorText(R.string.error_server_title, R.string.error_server_body, R.string.error_server_short)
    AppError.Unknown -> ErrorText(R.string.error_unknown_title, R.string.error_unknown_body, R.string.error_unknown_short)
}
