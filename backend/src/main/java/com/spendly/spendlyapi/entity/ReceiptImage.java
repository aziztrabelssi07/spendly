package com.spendly.spendlyapi.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "receipt_image")
@Getter
@NoArgsConstructor
public class ReceiptImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @Column(name = "file_path", nullable = false, length = 500)
    private String filePath;

    @Column(name = "part_order", nullable = false)
    private int partOrder;

    ReceiptImage(Ticket ticket, String filePath, int partOrder) {
        this.ticket = ticket;
        this.filePath = filePath;
        this.partOrder = partOrder;
    }

    void moveTo(int partOrder) {
        this.partOrder = partOrder;
    }
}
