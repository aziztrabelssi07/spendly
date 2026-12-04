package com.spendly.app.data.model

/** One image of a ticket. A long ticket has several, in reading order (S-03). */
data class TicketPartResponse(val id: Long, val order: Int)

data class TicketResponse(
    val id: Long,
    val scanDate: String,          // ISO instant, e.g. 2026-11-16T10:00:00Z
    val extractionStatus: String,  // DRAFT | IN_PROGRESS | DONE | FAILED
    val ocrText: String?,
    val failureReason: String?,    // UNREADABLE | AI_UNAVAILABLE | ERROR, only when FAILED (E-07)
    val parts: List<TicketPartResponse>
)

/** S-03: the part ids in the order the user wants them. */
data class ReorderPartsRequest(val partIds: List<Long>)