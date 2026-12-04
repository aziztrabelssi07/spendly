package com.spendly.app.ui.expenses

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.data.model.ExpenseResponse
import com.spendly.app.data.repository.ApiResult
import com.spendly.app.data.repository.ExpenseRepository
import com.spendly.app.data.repository.TicketRepository
import com.spendly.app.ui.UiText
import com.spendly.app.ui.tickets.PartImages
import com.spendly.app.ui.toUiText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ExpenseDetailUiState(
    val loading: Boolean = true,
    val expense: ExpenseResponse? = null,
    val image: Bitmap? = null,
    val deleting: Boolean = false,
    val partIds: List<Long> = emptyList(),     // the parts of the ticket, in reading order (S-03)
    val partIndex: Int = 0
)

/** X-02 (details), X-05 (delete). Editing (X-04) reuses the review screen. */
class ExpenseDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val expenseRepository: ExpenseRepository,
    private val ticketRepository: TicketRepository
) : ViewModel() {

    val expenseId: Long = checkNotNull(savedStateHandle.get<Long>("expenseId"))

    private val _state = MutableStateFlow(ExpenseDetailUiState())
    val state: StateFlow<ExpenseDetailUiState> = _state.asStateFlow()

    private val _errors = Channel<UiText>(Channel.BUFFERED)
    val errors = _errors.receiveAsFlow()

    /** Emits once the expense is gone: the screen then closes. */
    private val _deleted = Channel<Unit>(Channel.BUFFERED)
    val deleted = _deleted.receiveAsFlow()

    private var imageLoadedFor: Long? = null
    private val partBitmaps = mutableMapOf<Long, Bitmap>()

    /** Reloaded every time the screen comes back, so an edit shows up at once. */
    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            when (val result = expenseRepository.get(expenseId)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(loading = false, expense = result.data) }
                    loadImage(result.data.ticketId)
                }
                is ApiResult.Failure -> {
                    _state.update { it.copy(loading = false) }
                    if (result is ApiResult.HttpError && result.code == 404) {
                        _deleted.send(Unit)                 // already gone (deleted elsewhere): just leave
                    } else {
                        _errors.send(result.toUiText())
                    }
                }
            }
        }
    }

    /** The original ticket is loaded once; it never changes. */
    private suspend fun loadImage(ticketId: Long?) {
        if (ticketId == null || imageLoadedFor == ticketId) return
        imageLoadedFor = ticketId
        // A long ticket has several parts: remember them so the user can page through
        (ticketRepository.get(ticketId) as? ApiResult.Success)?.data?.parts?.let { parts ->
            _state.update { it.copy(partIds = parts.sortedBy { p -> p.order }.map { p -> p.id }) }
        }
        when (val result = ticketRepository.image(ticketId)) {
            is ApiResult.Success -> {
                val bytes = result.data
                val bitmap = withContext(Dispatchers.Default) {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
                _state.update { it.copy(image = bitmap, partIndex = 0) }
            }
            is ApiResult.Failure -> {
                imageLoadedFor = null                       // try again next time the screen opens
                _errors.send(result.toUiText())
            }
        }
    }

    /** S-03: the next part of a long ticket, coming back to the first after the last. */
    fun nextPart() {
        val ticketId = _state.value.expense?.ticketId ?: return
        val ids = _state.value.partIds
        if (ids.size < 2) return
        val index = (_state.value.partIndex + 1) % ids.size
        val partId = ids[index]
        viewModelScope.launch {
            val bitmap = partBitmaps[partId] ?: when (val result = ticketRepository.partImage(ticketId, partId)) {
                is ApiResult.Success -> PartImages.decode(result.data, PartImages.VIEW_SIDE)
                is ApiResult.Failure -> {
                    _errors.send(result.toUiText())
                    null
                }
            } ?: return@launch
            partBitmaps[partId] = bitmap
            _state.update { it.copy(image = bitmap, partIndex = index) }
        }
    }

    fun delete() {
        if (_state.value.deleting) return
        viewModelScope.launch {
            _state.update { it.copy(deleting = true) }
            try {
                when (val result = expenseRepository.delete(expenseId)) {
                    is ApiResult.Success -> _deleted.send(Unit)
                    is ApiResult.Failure -> _errors.send(result.toUiText())
                }
            } finally {
                _state.update { it.copy(deleting = false) }
            }
        }
    }
}
