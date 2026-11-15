package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_transaction_investigation_notes", indexes = {
        @Index(name = "idx_stin_investigation_id", columnList = "investigation_id"),
        @Index(name = "idx_stin_created_at", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportTransactionInvestigationNoteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investigation_id", nullable = false)
    private Long investigationId;

    @Column(name = "author_id", nullable = false, length = 100)
    private String authorId;

    @Column(name = "author_name", nullable = false, length = 150)
    private String authorName;

    @Column(name = "author_role", nullable = false, length = 64)
    @Builder.Default
    private String authorRole = "BILLING_SUPPORT_SPECIALIST";

    @Column(name = "note_type", nullable = false, length = 30)
    @Builder.Default
    private String noteType = "DIAGNOSTIC";

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "is_confidential", nullable = false)
    @Builder.Default
    private boolean confidential = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}

