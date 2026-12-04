package com.spendly.app.data.repository

import com.spendly.app.data.api.UserApi
import com.spendly.app.data.local.Session
import com.spendly.app.data.local.SessionStore
import com.spendly.app.data.model.CurrencyResponse
import com.spendly.app.data.model.LanguageResponse
import com.spendly.app.data.model.UpdateCurrencyRequest
import com.spendly.app.data.model.UpdateLanguageRequest
import kotlinx.coroutines.flow.Flow

class UserRepository(
    private val userApi: UserApi,
    private val sessionStore: SessionStore
) {

    val session: Flow<Session?> = sessionStore.session

    suspend fun getLanguages(): ApiResult<List<LanguageResponse>> =
        apiResponse { userApi.getLanguages() }

    suspend fun getCurrencies(): ApiResult<List<CurrencyResponse>> =
        apiResponse { userApi.getCurrencies() }

    suspend fun changeLanguage(code: String): ApiResult<Unit> =
        apiResponse { userApi.changeLanguage(UpdateLanguageRequest(code)) }
            .endSessionIfUnauthorized()
            .onSuccess {
                sessionStore.saveLanguage(code)
                sessionStore.markLanguageSelected()
            }
            .map { }

    suspend fun changeCurrency(code: String): ApiResult<Unit> =
        apiResponse { userApi.changeCurrency(UpdateCurrencyRequest(code)) }
            .endSessionIfUnauthorized()
            .onSuccess { sessionStore.saveCurrency(code) }
            .map { }

    suspend fun completeOnboarding(currencyCode: String): ApiResult<Unit> {
        val currency = changeCurrency(currencyCode)
        if (currency !is ApiResult.Success) return currency
        return apiResponse { userApi.completeOnboarding() }
            .endSessionIfUnauthorized()
            .onSuccess { sessionStore.markOnboardingCompleted() }
            .map { }
    }

    private suspend fun <T> ApiResult<T>.endSessionIfUnauthorized(): ApiResult<T> {
        if (this is ApiResult.HttpError && code == 401) sessionStore.clear()
        return this
    }
}
