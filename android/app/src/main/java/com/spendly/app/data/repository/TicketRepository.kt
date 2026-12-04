package com.spendly.app.data.repository

import com.spendly.app.data.api.TicketApi
import com.spendly.app.data.model.ExpenseResponse
import com.spendly.app.data.model.ReorderPartsRequest
import com.spendly.app.data.model.TicketResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

class TicketRepository(private val ticketApi: TicketApi) {

    suspend fun upload(image: File): ApiResult<TicketResponse> = apiCall {
        val body = image.asRequestBody("image/jpeg".toMediaType())
        ticketApi.upload(MultipartBody.Part.createFormData("image", "ticket.jpg", body))
    }

    suspend fun list(): ApiResult<List<TicketResponse>> = apiCall { ticketApi.list() }

    suspend fun get(ticketId: Long): ApiResult<TicketResponse> = apiCall { ticketApi.get(ticketId) }

    suspend fun retry(ticketId: Long): ApiResult<TicketResponse> = apiCall { ticketApi.retry(ticketId) }

    suspend fun expense(ticketId: Long): ApiResult<ExpenseResponse> =
        apiCall { ticketApi.expense(ticketId) }

    suspend fun image(ticketId: Long): ApiResult<ByteArray> = apiCall {
        withContext(Dispatchers.IO) { ticketApi.image(ticketId).use { it.bytes() } }
    }

    /** E-07: gives a failed ticket an empty expense to fill in by hand (or returns the existing one). */
    suspend fun createManualExpense(ticketId: Long): ApiResult<ExpenseResponse> =
        apiCall { ticketApi.createManualExpense(ticketId) }

    // ---- S-03 / S-04: long tickets ----

    suspend fun createDraft(): ApiResult<TicketResponse> = apiCall { ticketApi.createDraft() }

    suspend fun addPart(ticketId: Long, image: File): ApiResult<TicketResponse> = apiCall {
        val body = image.asRequestBody("image/jpeg".toMediaType())
        ticketApi.addPart(ticketId, MultipartBody.Part.createFormData("image", "part.jpg", body))
    }

    suspend fun partImage(ticketId: Long, partId: Long): ApiResult<ByteArray> = apiCall {
        withContext(Dispatchers.IO) { ticketApi.partImage(ticketId, partId).use { it.bytes() } }
    }

    suspend fun removePart(ticketId: Long, partId: Long): ApiResult<TicketResponse> =
        apiCall { ticketApi.removePart(ticketId, partId) }

    suspend fun reorderParts(ticketId: Long, partIds: List<Long>): ApiResult<TicketResponse> =
        apiCall { ticketApi.reorderParts(ticketId, ReorderPartsRequest(partIds)) }

    /** S-04: "all parts are captured": the analysis starts. */
    suspend fun confirm(ticketId: Long): ApiResult<TicketResponse> = apiCall { ticketApi.confirm(ticketId) }

    suspend fun discard(ticketId: Long): ApiResult<Unit> = apiCall { ticketApi.discard(ticketId) }
}
