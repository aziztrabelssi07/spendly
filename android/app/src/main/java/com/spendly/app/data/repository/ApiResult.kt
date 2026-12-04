package com.spendly.app.data.repository

import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

sealed interface ApiResult<out T> {

    data class Success<out T>(val data: T) : ApiResult<T>

    sealed interface Failure : ApiResult<Nothing>

    data class HttpError(val code: Int, val body: String? = null) : Failure

    data object NetworkError : Failure

    data class Unexpected(val cause: Throwable) : Failure
}

fun ApiResult.Failure.describe(): String = when (this) {
    is ApiResult.HttpError -> "HTTP $code $body"
    is ApiResult.NetworkError -> "network error"
    is ApiResult.Unexpected -> cause.toString()
}

fun <T> ApiResult<T>.getOrNull(): T? = (this as? ApiResult.Success)?.data

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(data))
    is ApiResult.HttpError -> this
    is ApiResult.NetworkError -> this
    is ApiResult.Unexpected -> this
}

inline fun <T> ApiResult<T>.onSuccess(action: (T) -> Unit): ApiResult<T> {
    if (this is ApiResult.Success) action(data)
    return this
}

internal suspend fun <T> apiCall(block: suspend () -> T): ApiResult<T> =
    try {
        ApiResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        ApiResult.HttpError(e.code(), e.response()?.errorBody()?.string())
    } catch (e: IOException) {
        ApiResult.NetworkError
    } catch (e: Exception) {
        ApiResult.Unexpected(e)
    }

internal suspend fun <T> apiResponse(block: suspend () -> Response<T>): ApiResult<T> =
    when (val raw = apiCall(block)) {
        is ApiResult.Success -> {
            val response = raw.data
            val body = response.body()
            if (response.isSuccessful && body != null) {
                ApiResult.Success(body)
            } else {
                ApiResult.HttpError(response.code(), response.errorBody()?.string())
            }
        }
        is ApiResult.HttpError -> raw
        is ApiResult.NetworkError -> raw
        is ApiResult.Unexpected -> raw
    }
