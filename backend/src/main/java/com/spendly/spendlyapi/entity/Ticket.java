package com.spendly.spendlyapi.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "ticket")
@Getter
@NoArgsConstructor
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "scan_date", nullable = false)
    private Instant scanDate;

    @Column(name = "ocr_text", columnDefinition = "text")
    private String ocrText;

    @Enumerated(EnumType.STRING)
    @Column(name = "extraction_status", nullable = false, length = 20)
    private TicketStatus extractionStatus;

    @OneToMany(mappedBy = "ticket", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("partOrder ASC")
    private List<ReceiptImage> images = new ArrayList<>();

    public Ticket(User user) {
        this.user = user;
        this.scanDate = Instant.now();
        this.extractionStatus = TicketStatus.IN_PROGRESS;
    }

    public void addImage(String filePath) {
        images.add(new ReceiptImage(this, filePath, images.size() + 1));
    }

    public void saveOcrText(String text) {
        this.ocrText = text;          // status stays IN_PROGRESS: the AI step is still to come
    }

    public void markDone() {
        this.extractionStatus = TicketStatus.DONE;
    }

    public void markFailed() {
        this.extractionStatus = TicketStatus.FAILED;
    }

    public void restart() {
        this.ocrText = null;
        this.extractionStatus = TicketStatus.IN_PROGRESS;
    }
}