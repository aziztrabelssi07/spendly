package com.spendly.app.ui.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.model.BudgetRequest
import com.spendly.app.data.model.BudgetResponse
import com.spendly.app.data.model.CategoryResponse
import com.spendly.app.data.repository.ApiResult
import com.spendly.app.data.repository.BudgetRepository
import com.spendly.app.data.repository.ExpenseRepository
import com.spendly.app.ui.UiText
import com.spendly.app.ui.toUiText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal

data class BudgetsUiState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val saving: Boolean = false,
    val budgets: List<BudgetResponse> = emptyList(),
    val categories: List<CategoryResponse> = emptyList()
)

/** B-01 (set a budget) and B-02 (progress of each budget, with the 90% / exceeded warnings). */
class BudgetsViewModel(
    private val budgetRepository: BudgetRepository,
    private val expenseRepository: ExpenseRepository
) : ViewModel() {

    private val _state = MutableStateFlow(BudgetsUiState())
    val state: StateFlow<BudgetsUiState> = _state.asStateFlow()

    private val _messages = Channel<UiText>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Also called when the screen comes back: new expenses change the progress. */
    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, failed = false) }
            when (val result = budgetRepository.list()) {
                is ApiResult.Success -> _state.update { it.copy(loading = false, budgets = result.data) }
                is ApiResult.Failure -> _state.update { it.copy(loading = false, failed = it.budgets.isEmpty()) }
            }
            if (_state.value.categories.isEmpty()) {
                expenseRepository.categories().let { result ->
                    if (result is ApiResult.Success) _state.update { it.copy(categories = result.data) }
                }
            }
        }
    }

    fun create(categoryCode: String, period: String, threshold: BigDecimal) {
        if (_state.value.saving) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            try {
                when (val result = budgetRepository.create(BudgetRequest(categoryCode, period, threshold))) {
                    is ApiResult.Success -> {
                        _messages.send(UiText(R.string.budget_created))
                        load()
                    }
                    is ApiResult.Failure -> _messages.send(
                        when {
                            result is ApiResult.HttpError && result.code == 409 -> UiText(R.string.budget_error_exists)
                            result is ApiResult.HttpError && result.code == 400 -> UiText(R.string.budget_error_invalid)
                            else -> result.toUiText()
                        }
                    )
                }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }
}
