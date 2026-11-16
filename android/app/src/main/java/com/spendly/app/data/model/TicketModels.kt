package com.spendly.app.data.model

data class TicketResponse(
    val id: Long,
    val scanDate: String,          // ISO instant, e.g. 2026-11-16T10:00:00Z
    val extractionStatus: String,  // IN_PROGRESS | DONE | FAILED
    val ocrText: String?
)