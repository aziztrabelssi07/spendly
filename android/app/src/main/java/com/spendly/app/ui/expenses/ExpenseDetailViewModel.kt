package com.spendly.app.ui.expenses

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.model.ExpenseResponse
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

data class ExpenseDetailUiState(
    val loading: Boolean = true,
    val expense: ExpenseResponse? = null,
    val image: Bitmap? = null,
    val deleting: Boolean = false
)

/** X-02 (details), X-05 (delete). Editing (X-04) reuses the review screen. */
class ExpenseDetailViewModel(savedStateHandle: SavedStateHandle) : ViewModel() {

    val expenseId: Long = checkNotNull(savedStateHandle.get<Long>("expenseId"))

    private val _state = MutableStateFlow(ExpenseDetailUiState())
    val state: StateFlow<ExpenseDetailUiState> = _state.asStateFlow()

    private val _errors = Channel<UiText>(Channel.BUFFERED)
    val errors = _errors.receiveAsFlow()

    /** Emits once the expense is gone: the screen then closes. */
    private val _deleted = Channel<Unit>(Channel.BUFFERED)
    val deleted = _deleted.receiveAsFlow()

    private var imageLoadedFor: Long? = null

    /** Reloaded every time the screen comes back, so an edit shows up at once. */
    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            try {
                val expense = ApiClient.expenseApi.get(expenseId)
                _state.update { it.copy(loading = false, expense = expense) }
                loadImage(expense.ticketId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false) }
                if (e is HttpException && e.code() == 404) {
                    _deleted.send(Unit)                 // already gone (deleted elsewhere): just leave
                } else {
                    _errors.send(UiText(messageFor(e)))
                }
            }
        }
    }

    /** The original ticket is loaded once; it never changes. */
    private suspend fun loadImage(ticketId: Long?) {
        if (ticketId == null || imageLoadedFor == ticketId) return
        imageLoadedFor = ticketId
        try {
            val bytes = ApiClient.ticketApi.image(ticketId).use { it.bytes() }
            val bitmap = withContext(Dispatchers.Default) {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
            _state.update { it.copy(image = bitmap) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            imageLoadedFor = null                       // try again next time the screen opens
            _errors.send(UiText(messageFor(e)))
        }
    }

    fun delete() {
        if (_state.value.deleting) return
        viewModelScope.launch {
            _state.update { it.copy(deleting = true) }
            try {
                ApiClient.expenseApi.delete(expenseId)
                _deleted.send(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errors.send(UiText(messageFor(e)))
            } finally {
                _state.update { it.copy(deleting = false) }
            }
        }
    }

    private fun messageFor(e: Exception): Int =
        if (e is IOException) R.string.tickets_error_network else R.string.tickets_error_generic
}
