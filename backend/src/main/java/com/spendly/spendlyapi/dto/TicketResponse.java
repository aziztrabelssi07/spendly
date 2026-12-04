package com.spendly.spendlyapi.dto;

import com.spendly.spendlyapi.entity.FailureReason;
import com.spendly.spendlyapi.entity.ReceiptImage;
import com.spendly.spendlyapi.entity.Ticket;
import com.spendly.spendlyapi.entity.TicketStatus;

import java.time.Instant;
import java.util.List;

/**
 * @param failureReason why the analysis failed, only when the status is FAILED (E-07)
 * @param parts         the images of the ticket in reading order; a long ticket has several (S-03)
 */
public record TicketResponse(Long id, Instant scanDate,
                             TicketStatus extractionStatus, String ocrText,
                             FailureReason failureReason, List<Part> parts) {

    public record Part(Long id, int order) {}

    public static TicketResponse from(Ticket t) {
        return new TicketResponse(t.getId(), t.getScanDate(),
                t.getExtractionStatus(), t.getOcrText(), t.getFailureReason(),
                t.getImages().stream().map(TicketResponse::part).toList());
    }

    private static Part part(ReceiptImage image) {
        return new Part(image.getId(), image.getPartOrder());
    }
}
