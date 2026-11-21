package com.spendly.app.ui.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.model.ExpenseSummaryResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExpensesUiState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val expenses: List<ExpenseSummaryResponse> = emptyList()
)

/** X-01: the history, already sorted by date (newest first) by the server. */
class ExpensesViewModel : ViewModel() {

    private val _state = MutableStateFlow(ExpensesUiState())
    val state: StateFlow<ExpensesUiState> = _state.asStateFlow()

    /** Called every time the screen comes back, so an edit or a delete shows up at once. */
    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, failed = false) }
            try {
                val expenses = ApiClient.expenseApi.list()
                _state.update { it.copy(loading = false, expenses = expenses) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Keep the old list visible if we have one; only show the error when there is nothing
                _state.update { it.copy(loading = false, failed = it.expenses.isEmpty()) }
            }
        }
    }
}
