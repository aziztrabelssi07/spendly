
package com.spendly.spendlyapi.controller;

import com.spendly.spendlyapi.dto.TicketResponse;
import com.spendly.spendlyapi.service.TicketOcrWorker;
import com.spendly.spendlyapi.service.TicketService;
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

    @GetMapping("/{id}/image")
    public ResponseEntity<Resource> image(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {

        Resource file = new FileSystemResource(
                ticketService.imagePath(userId(jwt), id)
        );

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

    @PostMapping("/{id}/retry")
    public TicketResponse retry(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        TicketResponse ticket = ticketService.retry(userId(jwt), id);
        ocrWorker.process(ticket.id());
        return ticket;
    }
}
