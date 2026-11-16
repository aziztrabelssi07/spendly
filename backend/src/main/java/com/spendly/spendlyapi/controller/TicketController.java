package com.spendly.spendlyapi.controller;

import com.spendly.spendlyapi.dto.TicketResponse;
import com.spendly.spendlyapi.service.TicketService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/tickets")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<TicketResponse> uploadTicket(
            Authentication authentication,
            @RequestParam("file") MultipartFile file
    ) throws IOException {
        TicketResponse response = ticketService.uploadAndExtract(authentication.getName(), file);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<TicketResponse> getTicket(
            Authentication authentication,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(ticketService.getTicket(authentication.getName(), id));
    }

    @PostMapping("/{id}/retry")
    public ResponseEntity<TicketResponse> retryTicket(
            Authentication authentication,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(ticketService.retryExtraction(authentication.getName(), id));
    }

    @GetMapping
    public ResponseEntity<List<TicketResponse>> getAllTickets(Authentication authentication) {
        return ResponseEntity.ok(ticketService.getUserTickets(authentication.getName()));
    }
}