package com.spendly.app.data.model

data class TicketResponse(
    val id: Long,
    val originalFilename: String,
    val contentType: String,
    val fileSize: Long,
    val extractedText: String?,
    val extractionStatus: String, // "IN_PROGRESS", "DONE", "FAILED"
    val createdAt: String,
    val updatedAt: String
)