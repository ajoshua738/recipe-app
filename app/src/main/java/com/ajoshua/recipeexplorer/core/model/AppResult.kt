package com.ajoshua.recipeexplorer.core.model

/** Every failure the app can show, each mapped to one message in the UI. */
sealed interface AppError {
    data object NoInternet : AppError
    data object Timeout : AppError
    data object NotFound : AppError
    data object RateLimited : AppError
    data object BadData : AppError
    data class Server(val code: Int) : AppError
    data object Unknown : AppError
}

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Failure(val error: AppError) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(data))
    is AppResult.Failure -> this
}
