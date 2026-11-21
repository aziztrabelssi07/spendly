package com.spendly.spendlyapi.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class TicketOcrWorker {

    private final TicketService ticketService;
    private final StorageService storageService;
    private final OcrService ocrService;
    private final ExtractionService extractionService;
    private final ExpenseService expenseService;


    @Async
    public void process(Long ticketId) {
        try {
            StringBuilder text = new StringBuilder();
            for (String path : ticketService.imagePaths(ticketId)) {
                text.append(ocrService.read(storageService.resolve(path))).append('\n');
            }
            String ocrText = text.toString().strip();
            if (ocrText.isBlank()) {                       // nothing readable: the user can retry
                ticketService.markFailed(ticketId);
                return;
            }
            ticketService.saveOcrText(ticketId, ocrText);  // still IN_PROGRESS
            expenseService.saveExtraction(ticketId, extractionService.extract(ocrText)); // -> DONE
        } catch (Exception | LinkageError e) {
            log.error("Analysis failed for ticket {}", ticketId, e);
            ticketService.markFailed(ticketId);
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void recoverAfterRestart() {
        ticketService.failStuckTickets();
    }
}