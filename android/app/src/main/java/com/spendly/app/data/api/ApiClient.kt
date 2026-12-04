package com.spendly.app.data.api

import com.spendly.app.BuildConfig
import com.spendly.app.data.local.SessionStore
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object ApiClient {

    private lateinit var sessionStore: SessionStore

    fun init(store: SessionStore) {
        sessionStore = store
    }

    private val publicPrefixes = listOf("/auth/", "/currencies", "/languages")

    private val authInterceptor = Interceptor { chain ->
        val request = chain.request()
        val path = request.url.encodedPath
        if (publicPrefixes.any { path.startsWith(it) }) {
            return@Interceptor chain.proceed(request)
        }
        val token = runBlocking { sessionStore.currentToken() }
        val authorized = if (token != null) {
            request.newBuilder().header("Authorization", "Bearer $token").build()
        } else {
            request
        }
        chain.proceed(authorized)
    }

    private val okHttpClient by lazy {
        OkHttpClient.Builder().addInterceptor(authInterceptor).build()
    }

    private val retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val authApi: AuthApi by lazy { retrofit.create(AuthApi::class.java) }
    val userApi: UserApi by lazy { retrofit.create(UserApi::class.java) }

    val ticketApi: TicketApi by lazy { retrofit.create(TicketApi::class.java) }
    val expenseApi: ExpenseApi by lazy { retrofit.create(ExpenseApi::class.java) }
    val budgetApi: BudgetApi by lazy { retrofit.create(BudgetApi::class.java) }
    val savingsApi: SavingsApi by lazy { retrofit.create(SavingsApi::class.java) }
}