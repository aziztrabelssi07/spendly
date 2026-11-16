package com.spendly.spendlyapi.service;

import com.spendly.spendlyapi.dto.TicketResponse;
import com.spendly.spendlyapi.entity.ReceiptImage;
import com.spendly.spendlyapi.entity.Ticket;
import com.spendly.spendlyapi.entity.TicketStatus;
import com.spendly.spendlyapi.repository.TicketRepository;
import com.spendly.spendlyapi.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Path;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TicketService {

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
        return storageService.resolve(ticket.getImages().get(0).getFilePath());
    }

    @Transactional(readOnly = true)
    public List<String> imagePaths(Long ticketId) {
        return ticketRepository.findById(ticketId).orElseThrow()
                .getImages().stream().map(ReceiptImage::getFilePath).toList();
    }

    @Transactional
    public void markDone(Long ticketId, String text) {
        Ticket ticket = ticketRepository.findById(ticketId).orElseThrow();
        if (text == null || text.isBlank()) {
            ticket.markFailed();          // nothing readable = failure the user can retry
        } else {
            ticket.markDone(text.strip());
        }
    }

    @Transactional
    public void markFailed(Long ticketId) {
        ticketRepository.findById(ticketId).ifPresent(Ticket::markFailed);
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
                .forEach(Ticket::markFailed);
    }
}