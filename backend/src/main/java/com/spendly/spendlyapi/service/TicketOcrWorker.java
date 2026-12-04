package com.spendly.spendlyapi.service;

import com.spendly.spendlyapi.dto.ExtractionResult;
import com.spendly.spendlyapi.entity.FailureReason;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

@Slf4j
@Component
@RequiredArgsConstructor
public class TicketOcrWorker {

    private static final double LOCAL_CATEGORY_MIN_CONFIDENCE = 0.27;

    private final TicketService ticketService;
    private final StorageService storageService;
    private final OcrService ocrService;
    private final ExtractionService extractionService;
    private final ExpenseService expenseService;
    private final OnnxCategoryService categoryService;

    @Async
    public void process(Long ticketId) {
        // 1. Read OCR text. A retry after an AI outage already has it: no second OCR.
        String ocrText;
        try {
            ocrText = ticketService.ocrText(ticketId);
            if (ocrText == null) {
                ocrText = readParts(ticketId);
                if (ocrText.isBlank()) {
                    ticketService.markFailed(ticketId, FailureReason.UNREADABLE);
                    return;
                }
                ticketService.saveOcrText(ticketId, ocrText);
            }
        } catch (Exception | LinkageError e) {
            log.error("Reading failed for ticket {}", ticketId, e);
            ticketService.markFailed(ticketId, FailureReason.ERROR);
            return;
        }

        // 2. Gemini extracts merchant/date/total/tax/items.
        ExtractionResult gemini;
        try {
            gemini = extractionService.extract(ocrText);
        } catch (Exception e) {
            log.warn("AI analysis unavailable for ticket {}: {}", ticketId, e.toString());
            ticketService.markFailed(ticketId, FailureReason.AI_UNAVAILABLE);
            return;
        }

        // 3. Local ONNX model decides/overrides the category.
        ExtractionResult finalResult = applyLocalCategory(ticketId, gemini, ocrText);

        // 4. Save the expense and mark the ticket DONE.
        try {
            expenseService.saveExtraction(ticketId, finalResult);
        } catch (Exception e) {
            log.error("Saving the extraction failed for ticket {}", ticketId, e);
            ticketService.markFailed(ticketId, FailureReason.ERROR);
        }
    }

    private ExtractionResult applyLocalCategory(Long ticketId, ExtractionResult gemini, String ocrText) {
        String category = gemini.category() == null || gemini.category().isBlank()
                ? "OTHER"
                : gemini.category().strip().toUpperCase(Locale.ROOT);

        String categoryInput = buildCategoryInput(gemini, ocrText);

        try {
            OnnxCategoryService.CategoryPrediction prediction = categoryService.predict(categoryInput);

            if (prediction.confidence() >= LOCAL_CATEGORY_MIN_CONFIDENCE) {
                category = prediction.category();
                log.info("Local category for ticket {}: {} ({})",
                        ticketId,
                        category,
                        prediction.confidence());
            } else {
                log.info("Kept Gemini category for ticket {} because local confidence was low: {}",
                        ticketId,
                        prediction.confidence());
            }
        } catch (Exception e) {
            log.warn("Local category model failed for ticket {}: {}", ticketId, e.toString());
        }

        return new ExtractionResult(
                gemini.merchant(),
                gemini.date(),
                gemini.currency(),
                category,
                gemini.items(),
                gemini.taxAmount(),
                gemini.totalAmount()
        );
    }

    /**
     * The local category model was trained on:
     * merchant + item names.
     */
    private String buildCategoryInput(ExtractionResult result, String ocrText) {
        StringBuilder text = new StringBuilder();

        if (result.merchant() != null && !result.merchant().isBlank()) {
            text.append(result.merchant().strip());
        }

        if (result.items() != null) {
            for (ExtractionResult.Item item : result.items()) {
                if (item != null && item.name() != null && !item.name().isBlank()) {
                    text.append(' ').append(item.name().strip());
                }
            }
        }

        String built = text.toString().strip();

        if (!built.isEmpty()) {
            return built;
        }

        // Fallback if Gemini gave no merchant/items
        String fallback = ocrText.replaceAll("=== PART \\d+ OF \\d+ ===", " ");
        return fallback.length() > 500 ? fallback.substring(0, 500) : fallback;
    }

    /**
     * E-03: all parts become ONE text, in order, so the AI builds ONE expense.
     */
    private String readParts(Long ticketId) throws Exception {
        List<String> paths = ticketService.imagePaths(ticketId);
        StringBuilder text = new StringBuilder();

        for (int i = 0; i < paths.size(); i++) {
            String part = ocrService.read(storageService.resolve(paths.get(i))).strip();

            if (part.isBlank()) {
                log.warn("Part {}/{} of ticket {} has no readable text", i + 1, paths.size(), ticketId);
                continue;
            }

            if (paths.size() > 1) {
                text.append("=== PART ").append(i + 1).append(" OF ").append(paths.size()).append(" ===\n");
            }

            text.append(part).append('\n');
        }

        return text.toString().strip();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void recoverAfterRestart() {
        ticketService.failStuckTickets();
    }
}