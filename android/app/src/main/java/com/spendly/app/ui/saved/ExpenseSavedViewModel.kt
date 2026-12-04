package com.spendly.app.ui.saved

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.spendly.app.data.model.AlertResponse
import com.spendly.app.data.model.ExpenseResponse
import com.spendly.app.data.repository.getOrNull
import com.spendly.app.data.repository.TicketRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ExpenseSavedViewModel(
    savedStateHandle: SavedStateHandle,
    private val ticketRepository: TicketRepository
) : ViewModel() {

    private val ticketId: Long = checkNotNull(savedStateHandle.get<Long>("ticketId"))

    /** B-03: the budget alerts raised by the validation, passed along as JSON by the review screen. */
    val alerts: List<AlertResponse> = savedStateHandle.get<String>("alerts")
        ?.let { json -> runCatching { Gson().fromJson(json, Array<AlertResponse>::class.java).toList() }.getOrNull() }
        .orEmpty()

    private val _expense = MutableStateFlow<ExpenseResponse?>(null)
    val expense: StateFlow<ExpenseResponse?> = _expense.asStateFlow()

    init {
        viewModelScope.launch {
            // The confirmation still shows its message and buttons without the summary
            _expense.value = ticketRepository.expense(ticketId).getOrNull()
        }
    }
}
