package com.spendly.app.ui.tickets

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.model.ExpenseResponse
import com.spendly.app.data.model.TicketResponse
import com.spendly.app.ui.UiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

data class TicketDetailUiState(
    val loading: Boolean = true,
    val ticket: TicketResponse? = null,
    val image: Bitmap? = null,
    val expense: ExpenseResponse? = null
)

class TicketDetailViewModel(savedStateHandle: SavedStateHandle) : ViewModel() {

    private val ticketId: Long = checkNotNull(savedStateHandle.get<Long>("ticketId"))

    private val _state = MutableStateFlow(TicketDetailUiState())
    val state: StateFlow<TicketDetailUiState> = _state.asStateFlow()

    private val _errors = Channel<UiText>(Channel.BUFFERED)
    val errors = _errors.receiveAsFlow()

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
            try {
                val ticket = ApiClient.ticketApi.retry(ticketId)
                _state.update { it.copy(ticket = ticket) }
                startPolling()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errors.send(
                    UiText(if (e is IOException) R.string.tickets_error_network else R.string.tickets_error_generic)
                )
            }
        }
    }

    private suspend fun fetchTicket(): TicketResponse? = try {
        ApiClient.ticketApi.get(ticketId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    /** A missing expense (404, old tickets) is not an error: the card just stays hidden. */
    private suspend fun loadExpense() {
        try {
            val expense = ApiClient.ticketApi.expense(ticketId)
            _state.update { it.copy(expense = expense) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // ignored on purpose
        }
    }

    private fun loadImage() {
        viewModelScope.launch {
            try {
                val bytes = ApiClient.ticketApi.image(ticketId).use { it.bytes() }
                val bitmap = withContext(Dispatchers.Default) {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
                _state.update { it.copy(image = bitmap) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errors.send(
                    UiText(if (e is IOException) R.string.tickets_error_network else R.string.tickets_error_generic)
                )
            }
        }
    }
}