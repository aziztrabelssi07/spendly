package com.spendly.spendlyapi.repository;

import com.spendly.spendlyapi.entity.Ticket;
import com.spendly.spendlyapi.entity.TicketStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long> {
    List<Ticket> findByUserIdOrderByScanDateDesc(Long userId);
    Optional<Ticket> findByIdAndUserId(Long id, Long userId);
    List<Ticket> findByExtractionStatus(TicketStatus status);
}