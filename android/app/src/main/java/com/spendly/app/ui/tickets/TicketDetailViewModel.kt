
package com.spendly.app.ui.tickets

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.api.ApiClient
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
    val image: Bitmap? = null
)

class TicketDetailViewModel(savedStateHandle: SavedStateHandle) : ViewModel() {

    // Navigation puts the fragment arguments into SavedStateHandle automatically
    private val ticketId: Long =
        checkNotNull(savedStateHandle.get<Long>("ticketId"))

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

                _state.update {
                    it.copy(
                        loading = false,
                        ticket = ticket ?: it.ticket
                    )
                }

                if (ticket == null && _state.value.ticket == null) {
                    _errors.send(UiText(R.string.tickets_error_generic))
                }

                val busy = ticket?.extractionStatus == "IN_PROGRESS"
                if (busy) delay(2500)

            } while (busy)
        }
    }

    fun stopPolling() {
        pollJob?.cancel()
    }

    // Retry OCR processing for this ticket
    fun retry() {
        viewModelScope.launch {
            try {
                val ticket = ApiClient.ticketApi.retry(ticketId)

                _state.update {
                    it.copy(
                        loading = false,
                        ticket = ticket
                    )
                }

                startPolling()

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("TicketDetailVM", "Failed to retry OCR", e)

                _errors.send(
                    UiText(
                        if (e is IOException) R.string.tickets_error_network
                        else R.string.tickets_error_generic
                    )
                )
            }
        }
    }

    private suspend fun fetchTicket(): TicketResponse? = try {
        ApiClient.ticketApi.get(ticketId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("TicketDetailVM", "Failed to fetch ticket details", e)
        null
    }

    private fun loadImage() {
        viewModelScope.launch {
            try {
                val bytes = ApiClient.ticketApi.image(ticketId).use {
                    it.bytes()
                }

                val bitmap = withContext(Dispatchers.Default) {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }

                _state.update {
                    it.copy(image = bitmap)
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("TicketDetailVM", "Failed to load ticket image", e)

                _errors.send(
                    UiText(
                        if (e is IOException) R.string.tickets_error_network
                        else R.string.tickets_error_generic
                    )
                )
            }
        }
    }
}
