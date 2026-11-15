package com.hyrrapp.modules.support.trustsafety.evidence.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_evidence_items", indexes = {
        @Index(name = "idx_tsei_investigation_id", columnList = "investigation_id"),
        @Index(name = "idx_tsei_investigation_ref", columnList = "investigation_reference"),
        @Index(name = "idx_tsei_evidence_type", columnList = "evidence_type"),
        @Index(name = "idx_tsei_source_type", columnList = "source_type"),
        @Index(name = "idx_tsei_sensitivity", columnList = "sensitivity_level"),
        @Index(name = "idx_tsei_status", columnList = "status"),
        @Index(name = "idx_tsei_registered_at", columnList = "registered_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyEvidenceItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evidence_reference", nullable = false, unique = true, length = 64)
    private String evidenceReference;

    @Column(name = "investigation_id", nullable = false)
    private Long investigationId;

    @Column(name = "investigation_reference", nullable = false, length = 64)
    private String investigationReference;

    @Column(name = "evidence_type", nullable = false, length = 64)
    @Builder.Default
    private String evidenceType = "COMMUNICATION_RECORD";

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "source_type", nullable = false, length = 64)
    @Builder.Default
    private String sourceType = "USER_SUBMITTED";

    @Column(name = "source_reference", length = 255)
    private String sourceReference;

    @Column(name = "source_record_id")
    private Long sourceRecordId;

    @Column(name = "sensitivity_level", nullable = false, length = 64)
    @Builder.Default
    private String sensitivityLevel = "STANDARD_INTERNAL";

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "REGISTERED";

    @Column(name = "storage_key", length = 1024)
    private String storageKey;

    @Column(name = "original_filename", length = 255)
    private String originalFilename;

    @Column(name = "media_type", length = 128)
    private String mediaType;

    @Column(name = "file_size_bytes")
    @Builder.Default
    private Long fileSizeBytes = 0L;

    @Column(name = "sha256_digest", length = 64)
    private String sha256Digest;

    @Column(name = "is_verified", nullable = false)
    @Builder.Default
    private Boolean isVerified = false;

    @Column(name = "last_verified_at")
    private LocalDateTime lastVerifiedAt;

    @Column(name = "registered_by_id", nullable = false, length = 64)
    private String registeredById;

    @Column(name = "registered_by_name", nullable = false, length = 255)
    private String registeredByName;

    @Column(name = "registered_at", nullable = false)
    private LocalDateTime registeredAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version")
    @Builder.Default
    private Long version = 0L;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (registeredAt == null) {
            registeredAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

