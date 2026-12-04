package com.spendly.app.ui.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.data.model.CategoryResponse
import com.spendly.app.data.model.ExpenseFilter
import com.spendly.app.data.model.ExpenseSummaryResponse
import com.spendly.app.data.model.StatisticsResponse
import com.spendly.app.data.repository.ApiResult
import com.spendly.app.data.repository.ExpenseRepository
import com.spendly.app.data.repository.getOrNull
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate

data class ExpensesUiState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val expenses: List<ExpenseSummaryResponse> = emptyList(),
    val filter: ExpenseFilter = ExpenseFilter(),
    val month: StatisticsResponse? = null,            // this month's total, whatever the filter says
    val categories: List<CategoryResponse> = emptyList()
)

/**
 * X-01 (history, newest first) and X-03 (search and filter by merchant, category, period or amount).
 * The server does the filtering; this class only keeps what the user chose.
 */
class ExpensesViewModel(private val expenseRepository: ExpenseRepository) : ViewModel() {

    private val _state = MutableStateFlow(ExpensesUiState())
    val state: StateFlow<ExpensesUiState> = _state.asStateFlow()

    private var listJob: Job? = null

    /** Called every time the screen comes back, so an edit or a delete shows up at once. */
    fun load() {
        fetch(withMonth = true)
        if (_state.value.categories.isEmpty()) loadCategories()
    }

    fun setQuery(text: String) {
        if (text == _state.value.filter.query) return
        _state.update { it.copy(filter = it.filter.copy(query = text)) }
        fetch(withMonth = false, debounce = true)          // wait for the user to stop typing
    }

    fun setCategory(code: String?) = change { it.copy(categoryCode = code) }

    fun setPeriod(from: LocalDate?, to: LocalDate?) = change { it.copy(from = from, to = to) }

    fun setAmount(min: BigDecimal?, max: BigDecimal?) = change { it.copy(minAmount = min, maxAmount = max) }

    fun clearFilters() = change { ExpenseFilter() }

    private fun change(transform: (ExpenseFilter) -> ExpenseFilter) {
        _state.update { it.copy(filter = transform(it.filter)) }
        fetch(withMonth = false)
    }

    private fun fetch(withMonth: Boolean, debounce: Boolean = false) {
        listJob?.cancel()                                   // an older answer must not overwrite a newer one
        listJob = viewModelScope.launch {
            if (debounce) delay(DEBOUNCE_MS)
            _state.update { it.copy(loading = true, failed = false) }
            val filter = _state.value.filter
            when (val result = expenseRepository.list(filter)) {
                is ApiResult.Success -> _state.update { it.copy(loading = false, expenses = result.data) }
                is ApiResult.Failure -> _state.update { it.copy(loading = false, failed = it.expenses.isEmpty()) }
            }
            if (withMonth) {
                val month = expenseRepository.statistics("MONTH", 0, null).getOrNull()
                if (month != null) _state.update { it.copy(month = month) }
            }
        }
    }

    private fun loadCategories() {
        viewModelScope.launch {
            val categories = expenseRepository.categories().getOrNull() ?: return@launch
            _state.update { it.copy(categories = categories) }
        }
    }

    private companion object {
        const val DEBOUNCE_MS = 300L
    }
}
