package com.hyrrapp.modules.support.trustsafety.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_investigation_notes", indexes = {
        @Index(name = "idx_tsin_investigation_id", columnList = "investigation_id"),
        @Index(name = "idx_tsin_author", columnList = "author_id"),
        @Index(name = "idx_tsin_created_at", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyInvestigationNoteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investigation_id", nullable = false)
    private Long investigationId;

    @Column(name = "investigation_reference", nullable = false, length = 64)
    private String investigationReference;

    @Column(name = "author_id", nullable = false, length = 64)
    private String authorId;

    @Column(name = "author_name", nullable = false, length = 255)
    private String authorName;

    @Column(name = "note_type", nullable = false, length = 64)
    @Builder.Default
    private String noteType = "INTERNAL_NOTE";

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "confidentiality_level", nullable = false, length = 64)
    @Builder.Default
    private String confidentialityLevel = "CONFIDENTIAL";

    @Column(name = "is_immutable", nullable = false)
    @Builder.Default
    private Boolean isImmutable = true;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}

