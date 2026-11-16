
package com.spendly.app.ui.tickets

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.model.TicketResponse
import com.spendly.app.ui.UiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.HttpException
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

class TicketsViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(TicketsUiState())
    val state: StateFlow<TicketsUiState> = _state.asStateFlow()

    private val _errors = Channel<UiText>(Channel.BUFFERED)
    val errors = _errors.receiveAsFlow()

    // ADDED HERE: inside TicketsViewModel, alongside state and errors
    private val _opened = Channel<Long>(Channel.BUFFERED)
    val opened = _opened.receiveAsFlow()

    private var pollJob: Job? = null

    init {
        // When an upload finishes (even one started by an older ViewModel), reload the list.
        viewModelScope.launch {
            AppScope.ticketsChanged.collect { startPolling() }
        }
    }

    /** Reloads the list; keeps reloading every 2.5 s while a ticket is IN_PROGRESS. */
    fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            do {
                refresh()
                val busy = _state.value.tickets.any { it.extractionStatus == "IN_PROGRESS" }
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
                val body = file.asRequestBody("image/jpeg".toMediaType())
                val part = MultipartBody.Part.createFormData("image", "ticket.jpg", body)

                // ADDED: capture uploaded ticket and emit its ID
                val ticket = ApiClient.ticketApi.upload(part)
                _opened.send(ticket.id)

                AppScope.ticketsChanged.tryEmit(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.e(TAG, "upload failed: ${e.describe()}", e)
                _errors.send(e.toUiText())
            } finally {
                _state.update { it.copy(uploading = false) }
            }
        }
    }

    private suspend fun refresh() {
        try {
            val list = ApiClient.ticketApi.list()
            _state.update { it.copy(loading = false, tickets = list) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "refresh failed: ${e.describe()}", e)
            _state.update { it.copy(loading = false) }
            if (_state.value.tickets.isEmpty()) _errors.send(e.toUiText())
        }
    }

    private fun Throwable.describe(): String =
        if (this is HttpException) "HTTP ${code()} ${response()?.errorBody()?.string()}" else toString()

    private fun Throwable.toUiText() = UiText(
        if (this is IOException) R.string.tickets_error_network else R.string.tickets_error_generic
    )
}
