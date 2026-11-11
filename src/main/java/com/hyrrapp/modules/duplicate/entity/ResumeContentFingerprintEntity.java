package com.hyrrapp.modules.duplicate.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "resume_content_fingerprints",
        indexes = {
                @Index(name = "idx_resume_fp_norm_sha", columnList = "normalized_text_sha256"),
                @Index(name = "idx_resume_fp_bin_sha", columnList = "binary_sha256"),
                @Index(name = "idx_resume_fp_candidate", columnList = "candidate_id"),
                @Index(name = "idx_resume_fp_company", columnList = "company_id")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_resume_fingerprints_doc", columnNames = {"document_id"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeContentFingerprintEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "document_id", nullable = false)
    private Long documentId;

    @Column(name = "candidate_id", nullable = false)
    private Long candidateId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "binary_sha256", nullable = false, length = 64)
    private String binarySha256;

    @Column(name = "normalized_text_sha256", nullable = false, length = 64)
    private String normalizedTextSha256;

    @Column(name = "token_count")
    @Builder.Default
    private Integer tokenCount = 0;

    @Column(name = "normalization_version", length = 50)
    @Builder.Default
    private String normalizationVersion = "v1.0.0";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.normalizationVersion == null) {
            this.normalizationVersion = "v1.0.0";
        }
        if (this.tokenCount == null) {
            this.tokenCount = 0;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

