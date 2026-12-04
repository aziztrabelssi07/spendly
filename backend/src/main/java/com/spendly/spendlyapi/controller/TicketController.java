package com.spendly.spendlyapi.controller;

import com.spendly.spendlyapi.dto.ReorderPartsRequest;
import com.spendly.spendlyapi.dto.TicketResponse;
import com.spendly.spendlyapi.service.TicketOcrWorker;
import com.spendly.spendlyapi.service.TicketService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.core.io.Resource;
import org.springframework.core.io.FileSystemResource;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Path;
import java.util.List;

@RestController
@RequestMapping("/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;
    private final TicketOcrWorker ocrWorker;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<TicketResponse> upload(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam("image") MultipartFile image) {

        TicketResponse ticket = ticketService.create(userId(jwt), image);

        ocrWorker.process(ticket.id());

        return ResponseEntity.status(HttpStatus.CREATED).body(ticket);
    }

    @GetMapping
    public List<TicketResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return ticketService.list(userId(jwt));
    }

    // Get a single ticket by ID
    @GetMapping("/{id}")
    public TicketResponse get(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {

        return ticketService.get(userId(jwt), id);
    }

    /** The first image of the ticket (the whole ticket when it has one part). */
    @GetMapping("/{id}/image")
    public ResponseEntity<Resource> image(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {

        return file(ticketService.imagePath(userId(jwt), id));
    }

    // ---- S-03 / S-04: a long ticket captured in several parts ----

    /** Opens an empty draft. Nothing is analysed until the parts are confirmed. */
    @PostMapping("/draft")
    @ResponseStatus(HttpStatus.CREATED)
    public TicketResponse createDraft(@AuthenticationPrincipal Jwt jwt) {
        return ticketService.createDraft(userId(jwt));
    }

    /** Adds one more part (at the end) to a draft. */
    @PostMapping(value = "/{id}/parts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public TicketResponse addPart(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @RequestParam("image") MultipartFile image) {

        return ticketService.addPart(userId(jwt), id, image);
    }

    @GetMapping("/{id}/parts/{partId}/image")
    public ResponseEntity<Resource> partImage(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @PathVariable Long partId) {

        return file(ticketService.partPath(userId(jwt), id, partId));
    }

    @DeleteMapping("/{id}/parts/{partId}")
    public TicketResponse removePart(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @PathVariable Long partId) {

        return ticketService.removePart(userId(jwt), id, partId);
    }

    /** Puts the parts in the order of the given ids. */
    @PutMapping("/{id}/parts/order")
    public TicketResponse reorderParts(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody ReorderPartsRequest request) {

        return ticketService.reorderParts(userId(jwt), id, request.partIds());
    }

    /** S-04: the user confirms all parts are captured; the analysis starts now. */
    @PostMapping("/{id}/confirm")
    public TicketResponse confirm(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        TicketResponse ticket = ticketService.confirm(userId(jwt), id);
        ocrWorker.process(ticket.id());
        return ticket;
    }

    /** Throws away a draft that will not be finished. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void discardDraft(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        ticketService.discardDraft(userId(jwt), id);
    }

    @PostMapping("/{id}/retry")
    public TicketResponse retry(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        TicketResponse ticket = ticketService.retry(userId(jwt), id);
        ocrWorker.process(ticket.id());
        return ticket;
    }

    private ResponseEntity<Resource> file(Path path) {
        Resource file = new FileSystemResource(path);

        if (!file.exists()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Image file missing"
            );
        }

        MediaType type = MediaTypeFactory.getMediaType(file)
                .orElse(MediaType.APPLICATION_OCTET_STREAM);

        return ResponseEntity.ok()
                .contentType(type)
                .body(file);
    }

    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
