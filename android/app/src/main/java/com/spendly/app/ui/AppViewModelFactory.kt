package com.spendly.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import com.spendly.app.SpendlyApp
import com.spendly.app.ui.budgets.BudgetsViewModel
import com.spendly.app.ui.expenses.ExpenseDetailViewModel
import com.spendly.app.ui.expenses.ExpensesViewModel
import com.spendly.app.ui.home.HomeViewModel
import com.spendly.app.ui.language.LanguageViewModel
import com.spendly.app.ui.login.LoginViewModel
import com.spendly.app.ui.onboarding.OnboardingViewModel
import com.spendly.app.ui.register.RegisterViewModel
import com.spendly.app.ui.review.ReviewViewModel
import com.spendly.app.ui.saved.ExpenseSavedViewModel
import com.spendly.app.ui.savings.SavingsGoalDetailViewModel
import com.spendly.app.ui.savings.SavingsViewModel
import com.spendly.app.ui.settings.SettingsViewModel
import com.spendly.app.ui.stats.StatisticsViewModel
import com.spendly.app.ui.tickets.TicketDetailViewModel
import com.spendly.app.ui.tickets.TicketPartsViewModel
import com.spendly.app.ui.tickets.TicketsViewModel

object AppViewModelFactory : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        val app = checkNotNull(extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) as SpendlyApp
        val container = app.container

        val viewModel: ViewModel = when {
            modelClass.isAssignableFrom(AppViewModel::class.java) ->
                AppViewModel(container.authRepository)

            modelClass.isAssignableFrom(LoginViewModel::class.java) ->
                LoginViewModel(container.authRepository)

            modelClass.isAssignableFrom(RegisterViewModel::class.java) ->
                RegisterViewModel(container.authRepository)

            modelClass.isAssignableFrom(OnboardingViewModel::class.java) ->
                OnboardingViewModel(container.userRepository)

            modelClass.isAssignableFrom(LanguageViewModel::class.java) ->
                LanguageViewModel(container.userRepository)

            modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
                SettingsViewModel(container.userRepository)

            modelClass.isAssignableFrom(HomeViewModel::class.java) ->
                HomeViewModel(container.expenseRepository)

            modelClass.isAssignableFrom(ExpensesViewModel::class.java) ->
                ExpensesViewModel(container.expenseRepository)

            modelClass.isAssignableFrom(ExpenseDetailViewModel::class.java) ->
                ExpenseDetailViewModel(
                    extras.createSavedStateHandle(),
                    container.expenseRepository,
                    container.ticketRepository
                )

            modelClass.isAssignableFrom(StatisticsViewModel::class.java) ->
                StatisticsViewModel(container.expenseRepository)

            modelClass.isAssignableFrom(BudgetsViewModel::class.java) ->
                BudgetsViewModel(container.budgetRepository, container.expenseRepository)

            modelClass.isAssignableFrom(SavingsViewModel::class.java) ->
                SavingsViewModel(container.savingsRepository)

            modelClass.isAssignableFrom(SavingsGoalDetailViewModel::class.java) ->
                SavingsGoalDetailViewModel(extras.createSavedStateHandle(), container.savingsRepository)

            modelClass.isAssignableFrom(TicketPartsViewModel::class.java) ->
                TicketPartsViewModel(app, extras.createSavedStateHandle(), container.ticketRepository)

            modelClass.isAssignableFrom(TicketsViewModel::class.java) ->
                TicketsViewModel(app, container.ticketRepository)

            modelClass.isAssignableFrom(TicketDetailViewModel::class.java) ->
                TicketDetailViewModel(extras.createSavedStateHandle(), container.ticketRepository)

            modelClass.isAssignableFrom(ReviewViewModel::class.java) ->
                ReviewViewModel(
                    extras.createSavedStateHandle(),
                    container.expenseRepository,
                    container.ticketRepository,
                    container.userRepository
                )

            modelClass.isAssignableFrom(ExpenseSavedViewModel::class.java) ->
                ExpenseSavedViewModel(extras.createSavedStateHandle(), container.ticketRepository)

            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
        return viewModel as T
    }
}
