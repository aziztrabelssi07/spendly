package com.spendly.app.di

import android.content.Context
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.local.SessionStore
import com.spendly.app.data.repository.AuthRepository
import com.spendly.app.data.repository.BudgetRepository
import com.spendly.app.data.repository.ExpenseRepository
import com.spendly.app.data.repository.SavingsRepository
import com.spendly.app.data.repository.TicketRepository
import com.spendly.app.data.repository.UserRepository

class AppContainer(context: Context) {

    private val sessionStore = SessionStore(context.applicationContext)

    init {
        ApiClient.init(sessionStore)
    }

    val authRepository: AuthRepository by lazy { AuthRepository(ApiClient.authApi, sessionStore) }
    val userRepository: UserRepository by lazy { UserRepository(ApiClient.userApi, sessionStore) }
    val ticketRepository: TicketRepository by lazy { TicketRepository(ApiClient.ticketApi) }
    val expenseRepository: ExpenseRepository by lazy { ExpenseRepository(ApiClient.expenseApi) }
    val budgetRepository: BudgetRepository by lazy { BudgetRepository(ApiClient.budgetApi) }
    val savingsRepository: SavingsRepository by lazy { SavingsRepository(ApiClient.savingsApi) }
}
