package com.spendly.spendlyapi.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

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

    /** Set while the status is FAILED: tells the app what to say and what to advise (E-07). */
    @Enumerated(EnumType.STRING)
    @Column(name = "failure_reason", length = 20)
    private FailureReason failureReason;

    @OneToMany(mappedBy = "ticket", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("partOrder ASC")
    private List<ReceiptImage> images = new ArrayList<>();

    /** A ticket whose single image is analysed straight away. */
    public Ticket(User user) {
        this.user = user;
        this.scanDate = Instant.now();
        this.extractionStatus = TicketStatus.IN_PROGRESS;
    }

    /** S-03: a long ticket starts as a draft; parts are added until the user confirms (S-04). */
    public static Ticket draft(User user) {
        Ticket ticket = new Ticket(user);
        ticket.extractionStatus = TicketStatus.DRAFT;
        return ticket;
    }

    public boolean isDraft() {
        return extractionStatus == TicketStatus.DRAFT;
    }

    public void addImage(String filePath) {
        images.add(new ReceiptImage(this, filePath, images.size() + 1));
    }

    /** S-03: deletes one part and closes the gap in the numbering. Returns the file to delete. */
    public Optional<String> removeImage(Long imageId) {
        Optional<ReceiptImage> part = images.stream().filter(i -> i.getId().equals(imageId)).findFirst();
        part.ifPresent(p -> {
            images.remove(p);
            renumber();
        });
        return part.map(ReceiptImage::getFilePath);
    }

    /** S-03: puts the parts in the given order. The list must contain every part exactly once. */
    public void reorderImages(List<Long> orderedIds) {
        Set<Long> current = new HashSet<>();
        images.forEach(i -> current.add(i.getId()));
        if (orderedIds.size() != images.size() || !current.equals(new HashSet<>(orderedIds))) {
            throw new IllegalArgumentException("The order must list every part exactly once");
        }
        images.sort(Comparator.comparingInt(i -> orderedIds.indexOf(i.getId())));
        renumber();
    }

    private void renumber() {
        for (int i = 0; i < images.size(); i++) {
            images.get(i).moveTo(i + 1);
        }
    }

    /** S-04: the user says every part is captured; only now can the analysis start. */
    public void confirmParts() {
        if (!isDraft()) {
            throw new IllegalStateException("Only a draft can be confirmed");
        }
        if (images.isEmpty()) {
            throw new IllegalStateException("Add at least one part first");
        }
        this.extractionStatus = TicketStatus.IN_PROGRESS;
    }

    public void saveOcrText(String text) {
        this.ocrText = text;          // status stays IN_PROGRESS: the AI step is still to come
    }

    public void markDone() {
        this.extractionStatus = TicketStatus.DONE;
        this.failureReason = null;
    }

    public void markFailed(FailureReason reason) {
        this.extractionStatus = TicketStatus.FAILED;
        this.failureReason = reason;
    }

    public void markFailed() {
        markFailed(FailureReason.ERROR);
    }

    /**
     * Starts the analysis again. When only the AI was unavailable, the text already read from the
     * image(s) is kept so the retry does not redo the OCR.
     */
    public void restart() {
        boolean keepText = failureReason == FailureReason.AI_UNAVAILABLE
                && ocrText != null && !ocrText.isBlank();
        if (!keepText) {
            this.ocrText = null;
        }
        this.failureReason = null;
        this.extractionStatus = TicketStatus.IN_PROGRESS;
    }
}
