package com.spendly.app.ui.tickets

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.model.ExpenseResponse
import com.spendly.app.data.model.TicketResponse
import com.spendly.app.data.repository.ApiResult
import com.spendly.app.data.repository.TicketRepository
import com.spendly.app.data.repository.getOrNull
import com.spendly.app.ui.UiText
import com.spendly.app.ui.toUiText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TicketDetailUiState(
    val loading: Boolean = true,
    val ticket: TicketResponse? = null,
    val image: Bitmap? = null,
    val expense: ExpenseResponse? = null,
    val partIndex: Int = 0                 // which part of a long ticket is shown (S-03)
)

class TicketDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val ticketRepository: TicketRepository
) : ViewModel() {

    private val ticketId: Long = checkNotNull(savedStateHandle.get<Long>("ticketId"))

    private val _state = MutableStateFlow(TicketDetailUiState())
    val state: StateFlow<TicketDetailUiState> = _state.asStateFlow()

    private val _errors = Channel<UiText>(Channel.BUFFERED)
    val errors = _errors.receiveAsFlow()

    /** Emits once an empty expense is ready to fill in by hand (E-07): the screen opens the form. */
    private val _manualReady = Channel<Unit>(Channel.BUFFERED)
    val manualReady = _manualReady.receiveAsFlow()

    private val partBitmaps = mutableMapOf<Long, Bitmap>()   // part id -> decoded image
    private var pollJob: Job? = null

    init {
        loadImage()
    }

    /** Reloads the ticket; keeps going every 2.5 s while it is IN_PROGRESS. */
    fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            do {
                val ticket = fetchTicket()
                _state.update { it.copy(loading = false, ticket = ticket ?: it.ticket) }
                if (ticket == null && _state.value.ticket == null) {
                    _errors.send(UiText(R.string.tickets_error_generic))
                }
                if (ticket?.extractionStatus == "DONE") {
                    loadExpense()      // refreshed each time: it may have been validated meanwhile
                }
                val busy = ticket?.extractionStatus == "IN_PROGRESS"
                if (busy) delay(2500)
            } while (busy)
        }
    }

    fun stopPolling() {
        pollJob?.cancel()
    }

    fun retry() {
        viewModelScope.launch {
            when (val result = ticketRepository.retry(ticketId)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(ticket = result.data) }
                    startPolling()
                }
                is ApiResult.Failure -> _errors.send(result.toUiText())
            }
        }
    }

    /** E-07: "Enter manually". Works when the analysis failed; an existing expense is simply reopened. */
    fun enterManually() {
        viewModelScope.launch {
            when (val result = ticketRepository.createManualExpense(ticketId)) {
                is ApiResult.Success -> _manualReady.send(Unit)
                is ApiResult.Failure -> _errors.send(
                    if (result is ApiResult.HttpError && result.code == 409) UiText(R.string.ticket_manual_unavailable)
                    else result.toUiText()
                )
            }
        }
    }

    /** S-03: shows the next part of a long ticket, coming back to the first after the last. */
    fun nextPart() {
        val parts = _state.value.ticket?.parts?.sortedBy { it.order } ?: return
        if (parts.size < 2) return
        val index = (_state.value.partIndex + 1) % parts.size
        val part = parts[index]
        viewModelScope.launch {
            val bitmap = partBitmaps[part.id] ?: when (val result = ticketRepository.partImage(ticketId, part.id)) {
                is ApiResult.Success -> PartImages.decode(result.data, PartImages.VIEW_SIDE)
                is ApiResult.Failure -> {
                    _errors.send(result.toUiText())
                    null
                }
            } ?: return@launch
            partBitmaps[part.id] = bitmap
            _state.update { it.copy(image = bitmap, partIndex = index) }
        }
    }

    private suspend fun fetchTicket(): TicketResponse? = ticketRepository.get(ticketId).getOrNull()

    /** A missing expense (404, old tickets) is not an error: the card just stays hidden. */
    private suspend fun loadExpense() {
        val expense = ticketRepository.expense(ticketId).getOrNull() ?: return
        _state.update { it.copy(expense = expense) }
    }

    private fun loadImage() {
        viewModelScope.launch {
            when (val result = ticketRepository.image(ticketId)) {
                is ApiResult.Success -> {
                    val bytes = result.data
                    val bitmap = withContext(Dispatchers.Default) {
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }
                    _state.update { it.copy(image = bitmap) }
                }
                is ApiResult.Failure -> _errors.send(result.toUiText())
            }
        }
    }
}