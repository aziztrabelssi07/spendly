package com.spendly.spendlyapi.dto;

import com.spendly.spendlyapi.entity.Ticket;
import com.spendly.spendlyapi.entity.TicketStatus;

import java.time.Instant;

public record TicketResponse(Long id, Instant scanDate,
                             TicketStatus extractionStatus, String ocrText) {
    public static TicketResponse from(Ticket t) {
        return new TicketResponse(t.getId(), t.getScanDate(),
                t.getExtractionStatus(), t.getOcrText());
    }
}