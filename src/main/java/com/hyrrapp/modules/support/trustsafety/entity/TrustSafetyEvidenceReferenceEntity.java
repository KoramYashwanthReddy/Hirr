package com.hyrrapp.modules.support.trustsafety.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_evidence_references", indexes = {
        @Index(name = "idx_tser_investigation_id", columnList = "investigation_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyEvidenceReferenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investigation_id", nullable = false)
    private Long investigationId;

    @Column(name = "investigation_reference", nullable = false, length = 64)
    private String investigationReference;

    @Column(name = "evidence_type", nullable = false, length = 64)
    @Builder.Default
    private String evidenceType = "SCREENSHOT"; // SCREENSHOT, LOG_SNIPPET, EMAIL_TRANSCRIPT, DOCUMENT, CHAT_EXPORT, EXTERNAL_LINK, OTHER

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "uri_or_reference", nullable = false, length = 1024)
    private String uriOrReference;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "hash_or_fingerprint", length = 255)
    private String hashOrFingerprint;

    @Column(name = "uploaded_by_id", nullable = false, length = 64)
    private String uploadedById;

    @Column(name = "uploaded_by_name", nullable = false, length = 255)
    private String uploadedByName;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}

