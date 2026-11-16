package com.spendly.spendlyapi.service;

import com.spendly.spendlyapi.dto.TicketResponse;
import com.spendly.spendlyapi.entity.Ticket;
import com.spendly.spendlyapi.entity.TicketExtractionStatus;
import com.spendly.spendlyapi.entity.User;
import com.spendly.spendlyapi.repository.TicketRepository;
import com.spendly.spendlyapi.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TicketService {

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;

    @Value("${app.upload.dir:uploads/tickets}")
    private String uploadDir;

    /**
     * Méthode utilitaire pour résoudre l'utilisateur (par ID, par email ou secours automatique)
     */
    private User resolveUser(String userIdentifier) {
        User user = null;

        // 1. Essayer de trouver par ID si l'identifiant est un nombre
        try {
            Long userId = Long.valueOf(userIdentifier);
            user = userRepository.findById(userId).orElse(null);
        } catch (NumberFormatException ignored) {}

        // 2. Si non trouvé, essayer par email
        if (user == null && userIdentifier != null) {
            user = userRepository.findByEmail(userIdentifier.trim().toLowerCase()).orElse(null);
        }

        // 3. Secours ultime pour le développement (évite les 401 si les IDs changent)
        if (user == null) {
            user = userRepository.findAll().stream().findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Aucun utilisateur trouvé en base. Veuillez vous inscrire d'abord."));
        }

        return user;
    }

    // 1. Upload de l'image + lancement OCR
    @Transactional
    public TicketResponse uploadAndExtract(String userIdentifier, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le fichier image est vide.");
        }

        User user = resolveUser(userIdentifier);

        try {
            Path uploadPath = Paths.get(uploadDir);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            String uniqueFileName = UUID.randomUUID() + "_" + file.getOriginalFilename();
            Path filePath = uploadPath.resolve(uniqueFileName);
            Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

            Ticket ticket = new Ticket();
            ticket.setUser(user);
            ticket.setImagePath(filePath.toString());
            ticket.setOriginalFilename(file.getOriginalFilename() != null ? file.getOriginalFilename() : "ticket.jpg");
            ticket.setContentType(file.getContentType() != null ? file.getContentType() : "image/jpeg");
            ticket.setFileSize(file.getSize());
            ticket.setExtractionStatus(TicketExtractionStatus.IN_PROGRESS);

            ticket = ticketRepository.save(ticket);

            // Lancement de l'OCR (simulation)
            runOcr(ticket);

            return TicketResponse.from(ticket);

        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur lors de la sauvegarde du fichier image");
        }
    }

    // 2. Relancer l'extraction en cas d'échec (Story E-05)
    @Transactional
    public TicketResponse retryExtraction(String userIdentifier, Long ticketId) {
        User user = resolveUser(userIdentifier);

        Ticket ticket = ticketRepository.findByIdAndUserId(ticketId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket introuvable"));

        ticket.setExtractionStatus(TicketExtractionStatus.IN_PROGRESS);
        ticket = ticketRepository.save(ticket);

        runOcr(ticket);

        return TicketResponse.from(ticket);
    }

    // 3. Récupérer un ticket précis
    @Transactional(readOnly = true)
    public TicketResponse getTicket(String userIdentifier, Long ticketId) {
        User user = resolveUser(userIdentifier);

        Ticket ticket = ticketRepository.findByIdAndUserId(ticketId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket introuvable"));

        return TicketResponse.from(ticket);
    }

    // 4. Récupérer tous les tickets de l'utilisateur
    @Transactional(readOnly = true)
    public List<TicketResponse> getUserTickets(String userIdentifier) {
        User user = resolveUser(userIdentifier);

        return ticketRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(TicketResponse::from)
                .toList();
    }

    // --- Méthode interne qui exécute l'OCR ---
    private void runOcr(Ticket ticket) {
        try {
            Path imagePath = Paths.get(ticket.getImagePath());
            if (!Files.exists(imagePath)) {
                throw new IOException("Fichier image introuvable sur le disque");
            }

            // Simulation OCR (sera remplacé par un vrai moteur OCR au Sprint 3)
            String simulatedText = "SUPERMARCHE SPENDLY\nDate: 16/11/2026\nTotal: 25.00 EUR";

            ticket.setExtractedText(simulatedText);
            ticket.setExtractionStatus(TicketExtractionStatus.DONE);
        } catch (Exception e) {
            ticket.setExtractionStatus(TicketExtractionStatus.FAILED);
        }
        ticketRepository.save(ticket);
    }
}