package com.spendly.app.ui.saved

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.model.ExpenseResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ExpenseSavedViewModel(savedStateHandle: SavedStateHandle) : ViewModel() {

    private val ticketId: Long = checkNotNull(savedStateHandle.get<Long>("ticketId"))

    private val _expense = MutableStateFlow<ExpenseResponse?>(null)
    val expense: StateFlow<ExpenseResponse?> = _expense.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                _expense.value = ApiClient.ticketApi.expense(ticketId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The confirmation still shows its message and buttons without the summary
            }
        }
    }
}
