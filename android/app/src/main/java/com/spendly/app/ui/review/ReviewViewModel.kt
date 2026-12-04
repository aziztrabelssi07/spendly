package com.spendly.app.ui.review

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.model.AlertResponse
import com.spendly.app.data.model.CategoryResponse
import com.spendly.app.data.model.CurrencyResponse
import com.spendly.app.data.repository.ApiResult
import com.spendly.app.data.repository.ExpenseRepository
import com.spendly.app.data.repository.TicketRepository
import com.spendly.app.data.repository.UserRepository
import com.spendly.app.ui.UiText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ReviewUiState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val saving: Boolean = false,
    val expenseId: Long? = null,
    val draft: ReviewDraft? = null,
    val categories: List<CategoryResponse> = emptyList(),
    val currencies: List<CurrencyResponse> = emptyList(),
    val image: Bitmap? = null,               // scanned slip shown in the "View Scan" sheet
    val showErrors: Boolean = false          // true after a refused save attempt (V-02)
) {
    val inconsistent: Boolean get() = draft?.isInconsistent() == true
    val missingDate: Boolean get() = draft != null && draft.date == null
    val missingTotal: Boolean get() = draft != null && draft.total.toAmount() == null
}

class ReviewViewModel(
    savedStateHandle: SavedStateHandle,
    private val expenseRepository: ExpenseRepository,
    private val ticketRepository: TicketRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    // Two ways in: "ticketId" = review a freshly scanned expense (V-01),
    // "expenseId" = edit an expense that is already validated (X-04).
    private val ticketId: Long? = savedStateHandle.get<Long>("ticketId")
    private val editedExpenseId: Long? = savedStateHandle.get<Long>("expenseId")
    val editMode: Boolean = editedExpenseId != null

    init {
        check(ticketId != null || editedExpenseId != null) { "ticketId or expenseId is required" }
    }

    private val _state = MutableStateFlow(ReviewUiState())
    val state: StateFlow<ReviewUiState> = _state.asStateFlow()

    private val _errors = Channel<UiText>(Channel.BUFFERED)
    val errors = _errors.receiveAsFlow()

    /** The ticket just validated, with the budget alerts that validation raised (B-03). */
    data class Saved(val ticketId: Long, val alerts: List<AlertResponse>)

    /** Emits once the expense is validated: the screen then moves on. */
    private val _saved = Channel<Saved>(Channel.BUFFERED)
    val saved = _saved.receiveAsFlow()

    /** Emits the budget alerts of an edit (X-04, often empty): the screen then goes back to the details. */
    private val _edited = Channel<List<AlertResponse>>(Channel.BUFFERED)
    val edited = _edited.receiveAsFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, failed = false) }
            val expenseResult = if (editedExpenseId != null) {
                expenseRepository.get(editedExpenseId)
            } else {
                ticketRepository.expense(checkNotNull(ticketId))
            }
            val expense = when (expenseResult) {
                is ApiResult.Success -> expenseResult.data
                is ApiResult.Failure -> {
                    loadFailed()
                    return@launch
                }
            }
            if (!editMode && expense.status == "VALIDATED") {   // nothing left to review
                _saved.send(Saved(checkNotNull(ticketId), emptyList()))
                return@launch
            }
            val categories = when (val result = expenseRepository.categories()) {
                is ApiResult.Success -> result.data
                is ApiResult.Failure -> {
                    loadFailed()
                    return@launch
                }
            }
            val currencies = when (val result = userRepository.getCurrencies()) {
                is ApiResult.Success -> result.data
                is ApiResult.NetworkError -> {
                    loadFailed()
                    return@launch
                }
                is ApiResult.Failure -> emptyList()
            }
            // A missing image only costs the preview; the form stays usable.
            val image = ticketId?.let { id ->
                when (val result = ticketRepository.image(id)) {
                    is ApiResult.Success -> withContext(Dispatchers.Default) {
                        BitmapFactory.decodeByteArray(result.data, 0, result.data.size)
                    }
                    is ApiResult.Failure -> null
                }
            }
            _state.update {
                it.copy(
                    loading = false,
                    expenseId = expense.id,
                    draft = expense.toDraft(),
                    categories = categories,
                    currencies = currencies,
                    image = image
                )
            }
        }
    }

    private suspend fun loadFailed() {
        _state.update { it.copy(loading = false, failed = true) }
        _errors.send(UiText(R.string.review_load_failed))
    }

    // ---- edits: the screen reports every change here ----

    fun updateDraft(transform: (ReviewDraft) -> ReviewDraft) {
        _state.update { s -> s.draft?.let { s.copy(draft = transform(it)) } ?: s }
    }

    fun addItem() = updateDraft { it.copy(items = it.items + ItemDraft("", "1", "")) }

    fun removeItem(index: Int) = updateDraft { draft ->
        draft.copy(items = draft.items.filterIndexed { i, _ -> i != index })
    }

    fun updateItem(index: Int, transform: (ItemDraft) -> ItemDraft) = updateDraft { draft ->
        draft.copy(items = draft.items.mapIndexed { i, item -> if (i == index) transform(item) else item })
    }

    // ---- save ----

    fun save() {
        val current = _state.value
        val draft = current.draft ?: return
        val expenseId = current.expenseId ?: return
        if (current.saving) return

        // V-02: no total or no date -> stop here, nothing is sent to the server
        if (!draft.hasMinimumData()) {
            _state.update { it.copy(showErrors = true) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            try {
                val result = if (editMode) {
                    expenseRepository.update(expenseId, draft.toRequest())
                } else {
                    expenseRepository.validate(expenseId, draft.toRequest())
                }
                when (result) {
                    is ApiResult.Success -> {
                        val alerts = result.data.alerts.orEmpty()   // an older server does not send them
                        if (editMode) _edited.send(alerts) else _saved.send(Saved(checkNotNull(ticketId), alerts))
                    }
                    is ApiResult.Failure -> _errors.send(UiText(messageFor(result)))
                }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }

    private fun messageFor(failure: ApiResult.Failure): Int = when {
        failure is ApiResult.NetworkError -> R.string.tickets_error_network
        failure is ApiResult.HttpError && failure.code == 422 -> R.string.review_error_minimum
        failure is ApiResult.HttpError && failure.code == 409 && !editMode -> R.string.review_error_already_validated
        failure is ApiResult.HttpError && failure.code == 400 -> R.string.review_error_invalid
        else -> R.string.tickets_error_generic
    }
}
