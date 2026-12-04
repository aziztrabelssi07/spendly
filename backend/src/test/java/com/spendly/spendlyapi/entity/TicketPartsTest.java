package com.spendly.spendlyapi.entity;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** S-03 / S-04 / E-07: parts of a long ticket, the confirmation step, and what a retry keeps. */
class TicketPartsTest {

    /** A draft with parts p1.jpg, p2.jpg... whose ids are 101, 102... (as if saved). */
    private static Ticket draftWith(int parts) throws Exception {
        Ticket ticket = Ticket.draft(new User());
        for (int i = 1; i <= parts; i++) ticket.addImage("p" + i + ".jpg");
        for (int i = 0; i < parts; i++) {
            Field id = ReceiptImage.class.getDeclaredField("id");
            id.setAccessible(true);
            id.set(ticket.getImages().get(i), 101L + i);
        }
        return ticket;
    }

    private static List<String> files(Ticket ticket) {
        List<String> list = new ArrayList<>();
        ticket.getImages().forEach(i -> list.add(i.getFilePath() + "#" + i.getPartOrder()));
        return list;
    }

    @Test
    void aLongTicketStartsAsADraft() throws Exception {
        Ticket ticket = draftWith(3);
        assertTrue(ticket.isDraft());
        assertEquals(List.of("p1.jpg#1", "p2.jpg#2", "p3.jpg#3"), files(ticket));
    }

    @Test
    void reorderingRenumbersTheParts() throws Exception {
        Ticket ticket = draftWith(3);
        ticket.reorderImages(List.of(103L, 101L, 102L));
        assertEquals(List.of("p3.jpg#1", "p1.jpg#2", "p2.jpg#3"), files(ticket));
    }

    @Test
    void anOrderThatForgetsOrRepeatsAPartIsRefusedAndChangesNothing() throws Exception {
        Ticket ticket = draftWith(3);
        assertThrows(IllegalArgumentException.class, () -> ticket.reorderImages(List.of(101L, 102L)));
        assertThrows(IllegalArgumentException.class, () -> ticket.reorderImages(List.of(101L, 101L, 102L)));
        assertEquals(List.of("p1.jpg#1", "p2.jpg#2", "p3.jpg#3"), files(ticket));
    }

    @Test
    void deletingAPartClosesTheGapAndReturnsItsFile() throws Exception {
        Ticket ticket = draftWith(3);
        assertEquals(Optional.of("p1.jpg"), ticket.removeImage(101L));
        assertEquals(List.of("p2.jpg#1", "p3.jpg#2"), files(ticket));
        assertTrue(ticket.removeImage(999L).isEmpty());
    }

    @Test
    void confirmingStartsTheAnalysisOnlyOnce() throws Exception {
        Ticket ticket = draftWith(2);
        ticket.confirmParts();
        assertEquals(TicketStatus.IN_PROGRESS, ticket.getExtractionStatus());
        assertThrows(IllegalStateException.class, ticket::confirmParts);
    }

    @Test
    void anEmptyDraftCannotBeConfirmed() {
        Ticket ticket = Ticket.draft(new User());
        assertThrows(IllegalStateException.class, ticket::confirmParts);
        assertTrue(ticket.isDraft());
    }

    @Test
    void retryAfterAnAiOutageKeepsTheTextAlreadyRead() throws Exception {
        Ticket ticket = draftWith(1);
        ticket.confirmParts();
        ticket.saveOcrText("TOTAL 12.500");
        ticket.markFailed(FailureReason.AI_UNAVAILABLE);
        ticket.restart();
        assertEquals("TOTAL 12.500", ticket.getOcrText());
        assertNull(ticket.getFailureReason());
        assertEquals(TicketStatus.IN_PROGRESS, ticket.getExtractionStatus());
    }

    @Test
    void retryAfterAnUnreadableImageReadsItAgain() throws Exception {
        Ticket ticket = draftWith(1);
        ticket.confirmParts();
        ticket.saveOcrText("blurry");
        ticket.markFailed(FailureReason.UNREADABLE);
        ticket.restart();
        assertNull(ticket.getOcrText());
    }

    @Test
    void doneClearsTheFailureReason() throws Exception {
        Ticket ticket = draftWith(1);
        ticket.markFailed(FailureReason.AI_UNAVAILABLE);
        ticket.markDone();
        assertNull(ticket.getFailureReason());
        assertEquals(TicketStatus.DONE, ticket.getExtractionStatus());
    }
}
