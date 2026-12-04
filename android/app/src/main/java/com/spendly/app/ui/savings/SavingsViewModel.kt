package com.spendly.app.ui.savings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.model.SavingsDepositRequest
import com.spendly.app.data.model.SavingsGoalRequest
import com.spendly.app.data.model.SavingsGoalResponse
import com.spendly.app.data.model.SavingsRateResponse
import com.spendly.app.data.model.SavingsSuggestionResponse
import com.spendly.app.data.repository.ApiResult
import com.spendly.app.data.repository.SavingsRepository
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

data class SavingsUiState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val saving: Boolean = false,
    val goals: List<SavingsGoalResponse> = emptyList(),
    val suggestion: SavingsSuggestionResponse =
        SavingsSuggestionResponse(BigDecimal.ZERO, BigDecimal.ZERO, "", 10),
    val rate: SavingsRateResponse? = null
)

/** Manual savings goals. Nothing here moves real money. */
class SavingsViewModel(
    private val savingsRepository: SavingsRepository
) : ViewModel() {

    private val _state = MutableStateFlow(SavingsUiState())
    val state: StateFlow<SavingsUiState> = _state.asStateFlow()

    private val _messages = Channel<UiText>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, failed = false) }
            when (val result = savingsRepository.overview()) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        loading = false,
                        goals = result.data.goals,
                        suggestion = result.data.suggestion,
                        rate = result.data.rate
                    )
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, failed = it.goals.isEmpty())
                }
            }
        }
    }

    fun create(name: String, targetAmount: BigDecimal, deadline: String?) {
        if (_state.value.saving) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            try {
                val request = SavingsGoalRequest(name.trim(), targetAmount, deadline)
                when (val result = savingsRepository.create(request)) {
                    is ApiResult.Success -> {
                        _messages.send(UiText(R.string.savings_created))
                        load()
                    }
                    is ApiResult.Failure -> _messages.send(result.toUiText())
                }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }

    fun update(goalId: Long, name: String, targetAmount: BigDecimal, deadline: String?) {
        if (_state.value.saving) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            try {
                val request = SavingsGoalRequest(name.trim(), targetAmount, deadline)
                when (val result = savingsRepository.update(goalId, request)) {
                    is ApiResult.Success -> {
                        _messages.send(UiText(R.string.savings_updated))
                        load()
                    }
                    is ApiResult.Failure -> _messages.send(result.toUiText())
                }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }

    fun deposit(goalId: Long, amount: BigDecimal, note: String?) {
        if (_state.value.saving) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            try {
                val request = SavingsDepositRequest(amount, note?.trim()?.ifBlank { null })
                when (val result = savingsRepository.deposit(goalId, request)) {
                    is ApiResult.Success -> {
                        _messages.send(UiText(R.string.savings_deposited))
                        load()
                    }
                    is ApiResult.Failure -> _messages.send(result.toUiText())
                }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }

    /** Adds the suggested amount to the first goal that is not completed yet. */
    fun depositSuggestion() {
        val current = _state.value
        val goal = current.goals.firstOrNull { it.status != "COMPLETED" } ?: current.goals.firstOrNull()
        if (goal == null || current.suggestion.amount.signum() <= 0) return
        deposit(goal.id, current.suggestion.amount, null)
    }

    fun delete(goalId: Long) {
        if (_state.value.saving) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            try {
                when (val result = savingsRepository.delete(goalId)) {
                    is ApiResult.Success -> {
                        _messages.send(UiText(R.string.savings_deleted))
                        load()
                    }
                    is ApiResult.Failure -> _messages.send(result.toUiText())
                }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }
}
