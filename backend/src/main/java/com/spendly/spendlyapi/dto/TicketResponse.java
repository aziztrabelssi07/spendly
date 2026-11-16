package com.spendly.spendlyapi.dto;

import com.spendly.spendlyapi.entity.Ticket;
import com.spendly.spendlyapi.entity.TicketExtractionStatus;
import java.time.LocalDateTime;

public record TicketResponse(
        Long id,
        String originalFilename,
        String contentType,
        Long fileSize,
        String extractedText,
        TicketExtractionStatus extractionStatus,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static TicketResponse from(Ticket ticket) {
        return new TicketResponse(
                ticket.getId(),
                ticket.getOriginalFilename(),
                ticket.getContentType(),
                ticket.getFileSize(),
                ticket.getExtractedText(),
                ticket.getExtractionStatus(),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt()
        );
    }
}