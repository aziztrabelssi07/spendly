package com.spendly.app.ui

import com.spendly.app.R
import com.spendly.app.data.repository.ApiResult

fun ApiResult.Failure.toUiText(): UiText = UiText(
    if (this is ApiResult.NetworkError) R.string.tickets_error_network
    else R.string.tickets_error_generic
)

fun ApiResult.Failure.toSessionActionText(): UiText = when (this) {
    is ApiResult.HttpError ->
        if (code == 401) UiText(R.string.error_session_expired)
        else UiText(R.string.error_server, listOf(code))
    is ApiResult.NetworkError -> UiText(R.string.error_network)
    is ApiResult.Unexpected -> UiText(R.string.tickets_error_generic)
}
