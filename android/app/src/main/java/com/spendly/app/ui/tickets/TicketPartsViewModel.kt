package com.spendly.app.ui.tickets

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.model.TicketResponse
import com.spendly.app.data.repository.ApiResult
import com.spendly.app.data.repository.TicketRepository
import com.spendly.app.data.repository.describe
import com.spendly.app.ui.UiText
import com.spendly.app.ui.toUiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "TICKET_PARTS"

/** Same limit as the server (TicketService.MAX_PARTS). */
const val MAX_PARTS = 10

data class TicketPartsUiState(
    val loading: Boolean = true,
    val busy: Boolean = false,                       // a part is being added, moved, deleted or confirmed
    val ticket: TicketResponse? = null,
    val thumbs: Map<Long, Bitmap> = emptyMap()       // part id -> small preview
) {
    val partCount: Int get() = ticket?.parts?.size ?: 0
}

/**
 * S-03 (capture a long ticket in parts, reorder or delete them) and
 * S-04 (confirm that all parts are captured before the analysis starts).
 */
class TicketPartsViewModel(
    app: Application,
    savedStateHandle: SavedStateHandle,
    private val ticketRepository: TicketRepository
) : AndroidViewModel(app) {

    val ticketId: Long = checkNotNull(savedStateHandle.get<Long>("ticketId"))

    private val _state = MutableStateFlow(TicketPartsUiState())
    val state: StateFlow<TicketPartsUiState> = _state.asStateFlow()

    private val _messages = Channel<UiText>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** The analysis has started (or the ticket was already confirmed): go and watch it. */
    private val _confirmed = Channel<Unit>(Channel.BUFFERED)
    val confirmed = _confirmed.receiveAsFlow()

    /** The draft is gone: leave the screen. */
    private val _discarded = Channel<Unit>(Channel.BUFFERED)
    val discarded = _discarded.receiveAsFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            when (val result = ticketRepository.get(ticketId)) {
                is ApiResult.Success -> {
                    if (result.data.extractionStatus != "DRAFT") {
                        _confirmed.send(Unit)               // nothing left to capture
                        return@launch
                    }
                    show(result.data)
                }
                is ApiResult.Failure -> _messages.send(result.toUiText())
            }
            _state.update { it.copy(loading = false) }
        }
    }

    // ---- adding parts ----

    /** Parts are sent one after the other, in the order given. */
    fun addParts(uris: List<Uri>) {
        if (uris.isEmpty() || _state.value.busy) return
        runBusy {
            var added = 0
            for (uri in uris) {
                if (_state.value.partCount >= MAX_PARTS) {
                    _messages.send(UiText(R.string.parts_limit, listOf(MAX_PARTS)))
                    break
                }
                val file = try {
                    ImagePreparer.toJpeg(getApplication<Application>(), uri)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    Log.e(TAG, "cannot prepare image: $e", e)
                    _messages.send(UiText(R.string.tickets_error_generic))
                    break
                }
                when (val result = ticketRepository.addPart(ticketId, file)) {
                    is ApiResult.Success -> {
                        show(result.data)
                        added++
                    }
                    is ApiResult.Failure -> {
                        Log.e(TAG, "add part failed: ${result.describe()}")
                        _messages.send(result.toUiText())
                        break
                    }
                }
            }
            if (added > 0) AppScope.ticketsChanged.tryEmit(Unit)
        }
    }

    // ---- reordering and deleting ----

    fun moveUp(partId: Long) = move(partId, -1)

    fun moveDown(partId: Long) = move(partId, +1)

    private fun move(partId: Long, delta: Int) {
        val ids = _state.value.ticket?.parts?.sortedBy { it.order }?.map { it.id }?.toMutableList() ?: return
        val from = ids.indexOf(partId)
        val to = from + delta
        if (from < 0 || to !in ids.indices) return
        ids.add(to, ids.removeAt(from))
        runBusy {
            when (val result = ticketRepository.reorderParts(ticketId, ids)) {
                is ApiResult.Success -> show(result.data)
                is ApiResult.Failure -> _messages.send(result.toUiText())
            }
        }
    }

    fun delete(partId: Long) {
        runBusy {
            when (val result = ticketRepository.removePart(ticketId, partId)) {
                is ApiResult.Success -> show(result.data)
                is ApiResult.Failure -> _messages.send(result.toUiText())
            }
        }
    }

    // ---- S-04: confirm, or give up ----

    /** "All parts are captured": only now does the server read the ticket. */
    fun confirm() {
        if (_state.value.partCount == 0) return
        runBusy {
            when (val result = ticketRepository.confirm(ticketId)) {
                is ApiResult.Success -> {
                    AppScope.ticketsChanged.tryEmit(Unit)
                    _confirmed.send(Unit)
                }
                is ApiResult.Failure -> _messages.send(result.toUiText())
            }
        }
    }

    fun discard() {
        runBusy {
            when (val result = ticketRepository.discard(ticketId)) {
                is ApiResult.Success -> {
                    AppScope.ticketsChanged.tryEmit(Unit)
                    _discarded.send(Unit)
                }
                is ApiResult.Failure -> _messages.send(result.toUiText())
            }
        }
    }

    // ---- internals ----

    private fun runBusy(block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            try {
                block()
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    /** Shows the ticket as the server has it, and fetches the previews that are still missing. */
    private suspend fun show(ticket: TicketResponse) {
        // Drop the previews of deleted parts
        val ids = ticket.parts.map { it.id }.toSet()
        _state.update { it.copy(ticket = ticket, thumbs = it.thumbs.filterKeys { id -> id in ids }) }
        for (part in ticket.parts) {
            if (_state.value.thumbs.containsKey(part.id)) continue
            val bytes = (ticketRepository.partImage(ticketId, part.id) as? ApiResult.Success)?.data ?: continue
            val bitmap = PartImages.decode(bytes, PartImages.THUMB_SIDE) ?: continue
            _state.update { it.copy(thumbs = it.thumbs + (part.id to bitmap)) }
        }
    }
}
