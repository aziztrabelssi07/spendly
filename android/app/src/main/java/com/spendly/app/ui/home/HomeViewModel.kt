package com.spendly.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.data.model.ExpenseSummaryResponse
import com.spendly.app.data.model.StatisticsResponse
import com.spendly.app.data.repository.ExpenseRepository
import com.spendly.app.data.repository.getOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val loaded: Boolean = false,
    val month: StatisticsResponse? = null,          // this month's validated spending
    val recent: List<ExpenseSummaryResponse> = emptyList(),
    val totalExpenses: Int = 0
)

/** The dashboard: this month's total and the latest validated expenses. */
class HomeViewModel(private val expenseRepository: ExpenseRepository) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    /** Called every time the screen comes back, so new expenses show up at once. */
    fun load() {
        viewModelScope.launch {
            // Two independent calls: if one fails the other still shows
            val month = expenseRepository.statistics("MONTH", 0, null).getOrNull()
            val expenses = expenseRepository.list().getOrNull()
            _state.update {
                it.copy(
                    loaded = true,
                    month = month ?: it.month,
                    recent = expenses?.take(RECENT_COUNT) ?: it.recent,
                    totalExpenses = expenses?.size ?: it.totalExpenses
                )
            }
        }
    }

    private companion object {
        const val RECENT_COUNT = 5
    }
}
