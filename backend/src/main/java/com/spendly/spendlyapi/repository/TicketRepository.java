package com.spendly.spendlyapi.repository;

import com.spendly.spendlyapi.entity.Ticket;
import com.spendly.spendlyapi.entity.TicketExtractionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TicketRepository extends JpaRepository<Ticket, Long> {

    // Récupère tous les tickets d'un utilisateur (du plus récent au plus ancien)
    List<Ticket> findByUserIdOrderByCreatedAtDesc(Long userId);

    // Récupère un ticket précis tout en vérifiant qu'il appartient bien à l'utilisateur connecté
    Optional<Ticket> findByIdAndUserId(Long id, Long userId);

    // Récupère les tickets selon leur statut (ex: FAILED)
    List<Ticket> findByUserIdAndExtractionStatus(Long userId, TicketExtractionStatus status);
}