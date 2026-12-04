package com.spendly.spendlyapi.service;

import com.spendly.spendlyapi.dto.TicketResponse;
import com.spendly.spendlyapi.entity.FailureReason;
import com.spendly.spendlyapi.entity.ReceiptImage;
import com.spendly.spendlyapi.entity.Ticket;
import com.spendly.spendlyapi.entity.TicketStatus;
import com.spendly.spendlyapi.repository.TicketRepository;
import com.spendly.spendlyapi.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Path;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TicketService {

    /** A very long receipt is a few photos, not a whole roll. */
    static final int MAX_PARTS = 10;

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final StorageService storageService;

    @Transactional
    public TicketResponse create(Long userId, MultipartFile image) {
        String path = storageService.store(userId, image);
        try {
            Ticket ticket = new Ticket(userRepository.getReferenceById(userId));
            ticket.addImage(path);
            return TicketResponse.from(ticketRepository.save(ticket));
        } catch (RuntimeException e) {
            storageService.deleteQuietly(path); // no orphan file if the DB insert fails
            throw e;
        }
    }

    // ---- S-03 / S-04: long tickets captured in several parts ----

    /** Opens an empty draft: nothing is analysed until the user confirms the parts. */
    @Transactional
    public TicketResponse createDraft(Long userId) {
        Ticket ticket = Ticket.draft(userRepository.getReferenceById(userId));
        return TicketResponse.from(ticketRepository.save(ticket));
    }

    @Transactional
    public TicketResponse addPart(Long userId, Long ticketId, MultipartFile image) {
        Ticket ticket = findDraft(userId, ticketId);
        if (ticket.getImages().size() >= MAX_PARTS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A ticket can have at most " + MAX_PARTS + " parts");
        }
        String path = storageService.store(userId, image);
        try {
            ticket.addImage(path);
            ticketRepository.flush();                  // the part gets its id before we answer
            return TicketResponse.from(ticket);
        } catch (RuntimeException e) {
            storageService.deleteQuietly(path);
            throw e;
        }
    }

    @Transactional
    public TicketResponse removePart(Long userId, Long ticketId, Long partId) {
        Ticket ticket = findDraft(userId, ticketId);
        String file = ticket.removeImage(partId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Part not found"));
        deleteFilesAfterCommit(List.of(file));
        return TicketResponse.from(ticket);
    }

    @Transactional
    public TicketResponse reorderParts(Long userId, Long ticketId, List<Long> partIds) {
        Ticket ticket = findDraft(userId, ticketId);
        try {
            ticket.reorderImages(partIds);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        return TicketResponse.from(ticket);
    }

    /** S-04: "all parts are captured". Only after this is the ticket analysed. */
    @Transactional
    public TicketResponse confirm(Long userId, Long ticketId) {
        Ticket ticket = findDraft(userId, ticketId);
        try {
            ticket.confirmParts();
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
        }
        return TicketResponse.from(ticket);
    }

    /** Throws a draft away with its images. Tickets that were analysed go with their expense. */
    @Transactional
    public void discardDraft(Long userId, Long ticketId) {
        Ticket ticket = findDraft(userId, ticketId);
        List<String> files = ticket.getImages().stream().map(ReceiptImage::getFilePath).toList();
        ticketRepository.delete(ticket);
        deleteFilesAfterCommit(files);
    }

    @Transactional(readOnly = true)
    public Path partPath(Long userId, Long ticketId, Long partId) {
        Ticket ticket = find(userId, ticketId);
        return ticket.getImages().stream()
                .filter(i -> i.getId().equals(partId))
                .findFirst()
                .map(i -> storageService.resolve(i.getFilePath()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Part not found"));
    }

    private Ticket findDraft(Long userId, Long ticketId) {
        Ticket ticket = find(userId, ticketId);
        if (!ticket.isDraft()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The parts of this ticket are already confirmed");
        }
        return ticket;
    }

    /** Files are removed only once the database commit succeeded. */
    private void deleteFilesAfterCommit(List<String> files) {
        if (files.isEmpty()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                files.forEach(storageService::deleteQuietly);
            }
        });
    }

    // ---- listing and reading ----

    @Transactional(readOnly = true)
    public List<TicketResponse> list(Long userId) {
        return ticketRepository.findByUserIdOrderByScanDateDesc(userId)
                .stream().map(TicketResponse::from).toList();
    }

    Ticket find(Long userId, Long ticketId) {
        return ticketRepository.findByIdAndUserId(ticketId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket not found"));
    }

    @Transactional(readOnly = true)
    public TicketResponse get(Long userId, Long ticketId) {
        return TicketResponse.from(find(userId, ticketId));
    }

    @Transactional(readOnly = true)
    public Path imagePath(Long userId, Long ticketId) {
        Ticket ticket = find(userId, ticketId);
        if (ticket.getImages().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "This ticket has no image yet");
        }
        return storageService.resolve(ticket.getImages().get(0).getFilePath());
    }

    @Transactional(readOnly = true)
    public List<String> imagePaths(Long ticketId) {
        return ticketRepository.findById(ticketId).orElseThrow()
                .getImages().stream().map(ReceiptImage::getFilePath).toList();
    }

    /** The text already read from the images, or null when the OCR has not run (or was redone). */
    @Transactional(readOnly = true)
    public String ocrText(Long ticketId) {
        String text = ticketRepository.findById(ticketId).orElseThrow().getOcrText();
        return text == null || text.isBlank() ? null : text;
    }

    @Transactional
    public void saveOcrText(Long ticketId, String text) {
        ticketRepository.findById(ticketId).orElseThrow().saveOcrText(text);
    }

    @Transactional
    public void markFailed(Long ticketId, FailureReason reason) {
        ticketRepository.findById(ticketId).ifPresent(t -> t.markFailed(reason));
    }

    @Transactional
    public TicketResponse retry(Long userId, Long ticketId) {
        Ticket ticket = find(userId, ticketId);
        if (ticket.getExtractionStatus() != TicketStatus.FAILED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a failed ticket can be retried");
        }
        ticket.restart();
        return TicketResponse.from(ticket);
    }

    @Transactional
    public void failStuckTickets() {
        ticketRepository.findByExtractionStatus(TicketStatus.IN_PROGRESS)
                .forEach(Ticket::markFailed);          // drafts are not "stuck": they wait for the user
    }
}
