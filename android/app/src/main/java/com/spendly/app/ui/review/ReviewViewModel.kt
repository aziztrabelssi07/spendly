package com.spendly.app.ui.review

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.model.CategoryResponse
import com.spendly.app.data.model.CurrencyResponse
import com.spendly.app.ui.UiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException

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

class ReviewViewModel(savedStateHandle: SavedStateHandle) : ViewModel() {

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

    /** Emits the ticket id once the expense is validated: the screen then moves on. */
    private val _saved = Channel<Long>(Channel.BUFFERED)
    val saved = _saved.receiveAsFlow()

    /** Emits once an edit (X-04) is saved: the screen then goes back to the details. */
    private val _edited = Channel<Unit>(Channel.BUFFERED)
    val edited = _edited.receiveAsFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, failed = false) }
            try {
                val expense = if (editedExpenseId != null) {
                    ApiClient.expenseApi.get(editedExpenseId)
                } else {
                    ApiClient.ticketApi.expense(checkNotNull(ticketId))
                }
                if (!editMode && expense.status == "VALIDATED") {   // nothing left to review
                    _saved.send(checkNotNull(ticketId))
                    return@launch
                }
                val categories = ApiClient.expenseApi.categories()
                val currencies = ApiClient.userApi.getCurrencies().body().orEmpty()
                // A missing image only costs the preview; the form stays usable.
                val image = ticketId?.let { id ->
                    try {
                        val bytes = ApiClient.ticketApi.image(id).use { it.bytes() }
                        withContext(Dispatchers.Default) {
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, failed = true) }
                _errors.send(UiText(R.string.review_load_failed))
            }
        }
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
                if (editMode) {
                    ApiClient.expenseApi.update(expenseId, draft.toRequest())
                    _edited.send(Unit)
                } else {
                    ApiClient.expenseApi.validate(expenseId, draft.toRequest())
                    _saved.send(checkNotNull(ticketId))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errors.send(UiText(messageFor(e)))
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }

    private fun messageFor(e: Exception): Int = when {
        e is IOException -> R.string.tickets_error_network
        e is HttpException && e.code() == 422 -> R.string.review_error_minimum
        e is HttpException && e.code() == 409 && !editMode -> R.string.review_error_already_validated
        e is HttpException && e.code() == 400 -> R.string.review_error_invalid
        else -> R.string.tickets_error_generic
    }
}
