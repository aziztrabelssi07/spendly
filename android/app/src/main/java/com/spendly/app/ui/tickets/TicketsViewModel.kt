
package com.spendly.app.ui.tickets

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.model.TicketResponse
import com.spendly.app.data.repository.ApiResult
import com.spendly.app.data.repository.TicketRepository
import com.spendly.app.data.repository.describe
import com.spendly.app.ui.UiText
import com.spendly.app.ui.toUiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.IOException

private const val TAG = "TICKETS"

/**
 * Lives as long as the app process. An upload started here is not cancelled
 * when the Tickets screen is destroyed (which happens when the camera returns).
 */
internal object AppScope {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val ticketsChanged = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
}

data class TicketsUiState(
    val loading: Boolean = true,
    val uploading: Boolean = false,
    val tickets: List<TicketResponse> = emptyList()
)

class TicketsViewModel(
    app: Application,
    private val ticketRepository: TicketRepository
) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(TicketsUiState())
    val state: StateFlow<TicketsUiState> = _state.asStateFlow()

    private val _errors = Channel<UiText>(Channel.BUFFERED)
    val errors = _errors.receiveAsFlow()

    private val _opened = Channel<Long>(Channel.BUFFERED)
    val opened = _opened.receiveAsFlow()

    /** A new draft for a long ticket is ready: open its parts screen (S-03). */
    private val _draftOpened = Channel<Long>(Channel.BUFFERED)
    val draftOpened = _draftOpened.receiveAsFlow()

    private var pollJob: Job? = null

    init {
        viewModelScope.launch {
            AppScope.ticketsChanged.collect {
                startPolling()
            }
        }
    }

    /** Reloads the list; keeps reloading every 2.5 s while a ticket is IN_PROGRESS. */
    fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            do {
                refresh()
                val busy = _state.value.tickets.any {
                    it.extractionStatus == "IN_PROGRESS"
                }
                if (busy) delay(2500)
            } while (busy)
        }
    }

    fun stopPolling() {
        pollJob?.cancel()
    }

    fun upload(uri: Uri) {
        AppScope.scope.launch {
            _state.update { it.copy(uploading = true) }
            try {
                val file = ImagePreparer.toJpeg(getApplication<Application>(), uri)

                when (val result = ticketRepository.upload(file)) {
                    is ApiResult.Success -> {
                        _opened.send(result.data.id)
                        AppScope.ticketsChanged.tryEmit(Unit)
                    }
                    is ApiResult.Failure -> {
                        Log.e(TAG, "upload failed: ${result.describe()}")
                        _errors.send(result.toUiText())
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.e(TAG, "upload failed: $e", e)
                _errors.send(e.toUiText())
            } finally {
                _state.update { it.copy(uploading = false) }
            }
        }
    }

    /** S-03: nothing is analysed yet; the user adds the parts, then confirms them (S-04). */
    fun startLongTicket() {
        if (_state.value.uploading) return
        viewModelScope.launch {
            _state.update { it.copy(uploading = true) }
            try {
                when (val result = ticketRepository.createDraft()) {
                    is ApiResult.Success -> {
                        _draftOpened.send(result.data.id)
                        AppScope.ticketsChanged.tryEmit(Unit)
                    }
                    is ApiResult.Failure -> {
                        Log.e(TAG, "draft failed: ${result.describe()}")
                        _errors.send(result.toUiText())
                    }
                }
            } finally {
                _state.update { it.copy(uploading = false) }
            }
        }
    }

    private suspend fun refresh() {
        when (val result = ticketRepository.list()) {
            is ApiResult.Success -> _state.update { it.copy(loading = false, tickets = result.data) }
            is ApiResult.Failure -> {
                Log.e(TAG, "refresh failed: ${result.describe()}")
                _state.update { it.copy(loading = false) }
                if (_state.value.tickets.isEmpty()) _errors.send(result.toUiText())
            }
        }
    }

    private fun Throwable.toUiText() = UiText(
        if (this is IOException) R.string.tickets_error_network
        else R.string.tickets_error_generic
    )
}
