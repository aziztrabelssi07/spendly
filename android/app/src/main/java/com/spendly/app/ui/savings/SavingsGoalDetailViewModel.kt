package com.spendly.app.ui.savings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.model.SavingsDepositRequest
import com.spendly.app.data.model.SavingsGoalResponse
import com.spendly.app.data.model.SavingsMovementResponse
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

data class SavingsGoalDetailUiState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val saving: Boolean = false,
    val goal: SavingsGoalResponse? = null,
    val movements: List<SavingsMovementResponse> = emptyList()
) {
    val canWithdraw: Boolean
        get() = goal != null && goal.savedAmount.signum() > 0
}

/** A single savings goal: its progress and every deposit / withdrawal. No real money is moved. */
class SavingsGoalDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val savingsRepository: SavingsRepository
) : ViewModel() {

    val goalId: Long = checkNotNull(savedStateHandle.get<Long>("goalId"))

    private val _state = MutableStateFlow(SavingsGoalDetailUiState())
    val state: StateFlow<SavingsGoalDetailUiState> = _state.asStateFlow()

    private val _messages = Channel<UiText>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, failed = false) }
            when (val result = savingsRepository.detail(goalId)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        loading = false,
                        goal = result.data.goal,
                        movements = result.data.movements
                    )
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, failed = it.goal == null)
                }
            }
        }
    }

    fun deposit(amount: BigDecimal, note: String?) = record(amount, note, withdraw = false)

    /** Takes money back out. The backend refuses anything above what the goal holds. */
    fun withdraw(amount: BigDecimal, note: String?) {
        val goal = _state.value.goal
        if (goal != null && amount > goal.savedAmount) {
            viewModelScope.launch {
                _messages.send(UiText(R.string.savings_error_withdraw))
            }
            return
        }
        record(amount, note, withdraw = true)
    }

    private fun record(amount: BigDecimal, note: String?, withdraw: Boolean) {
        if (_state.value.saving) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            try {
                val request = SavingsDepositRequest(amount, note?.trim()?.ifBlank { null })
                val result = if (withdraw) {
                    savingsRepository.withdraw(goalId, request)
                } else {
                    savingsRepository.deposit(goalId, request)
                }
                when (result) {
                    is ApiResult.Success -> {
                        _messages.send(
                            UiText(
                                if (withdraw) R.string.savings_withdrawn
                                else R.string.savings_deposited
                            )
                        )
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
