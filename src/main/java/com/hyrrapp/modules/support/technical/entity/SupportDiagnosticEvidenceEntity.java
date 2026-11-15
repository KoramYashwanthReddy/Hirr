package com.hyrrapp.modules.support.technical.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_diagnostic_evidence_references",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sder_evidence_id", columnNames = {"evidence_id"})
        },
        indexes = {
                @Index(name = "idx_sder_case_id", columnList = "case_id"),
                @Index(name = "idx_sder_report_id", columnList = "report_id"),
                @Index(name = "idx_sder_evidence_type", columnList = "evidence_type"),
                @Index(name = "idx_sder_lifecycle", columnList = "lifecycle_status"),
                @Index(name = "idx_sder_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportDiagnosticEvidenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evidence_id", nullable = false, unique = true, length = 64)
    private String evidenceId;

    @Column(name = "case_id", nullable = false, length = 64)
    private String caseId;

    @Column(name = "report_id", length = 64)
    private String reportId;

    @Column(name = "evidence_type", nullable = false, length = 64)
    private String evidenceType;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "content_payload", columnDefinition = "TEXT")
    private String contentPayload;

    @Column(name = "attachment_id", length = 64)
    private String attachmentId;

    @Column(name = "file_name", length = 255)
    private String fileName;

    @Column(name = "file_size")
    private Long fileSize;

    @Column(name = "media_type", length = 128)
    private String mediaType;

    @Column(name = "checksum", length = 128)
    private String checksum;

    @Column(name = "storage_path", length = 512)
    private String storagePath;

    @Column(name = "visibility", nullable = false, length = 32)
    @Builder.Default
    private String visibility = "INTERNAL_ONLY";

    @Column(name = "is_sensitive", nullable = false)
    @Builder.Default
    private Boolean isSensitive = false;

    @Column(name = "sanitization_status", nullable = false, length = 32)
    @Builder.Default
    private String sanitizationStatus = "CLEAN";

    @Column(name = "verification_status", nullable = false, length = 32)
    @Builder.Default
    private String verificationStatus = "UNVERIFIED";

    @Column(name = "lifecycle_status", nullable = false, length = 32)
    @Builder.Default
    private String lifecycleStatus = "VALIDATED";

    @Column(name = "reviewed_by", length = 128)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "author_id", nullable = false, length = 128)
    private String authorId;

    @Column(name = "author_name", nullable = false, length = 128)
    private String authorName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}

