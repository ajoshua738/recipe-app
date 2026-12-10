package com.ajoshua.recipeexplorer.core.network

import com.ajoshua.recipeexplorer.core.model.AppError
import com.ajoshua.recipeexplorer.core.model.AppResult
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** The one place network exceptions become [AppError]s. */
suspend fun <T> safeApiCall(block: suspend () -> T): AppResult<T> = try {
    AppResult.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    AppResult.Failure(e.toAppError())
}

fun Throwable.toAppError(): AppError = when (this) {
    is HttpException -> when (code()) {
        404 -> AppError.NotFound
        429 -> AppError.RateLimited
        else -> AppError.Server(code())
    }
    is SerializationException, is IllegalArgumentException -> AppError.BadData
    // SocketTimeoutException is an InterruptedIOException.
    is InterruptedIOException -> AppError.Timeout
    is UnknownHostException, is ConnectException, is SSLException -> AppError.NoInternet
    is IOException -> AppError.NoInternet
    else -> AppError.Unknown
}
