package com.hyrrapp.modules.resumeintelligence.versioning.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.user.entity.UserDocument;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persisted extraction results associated with a specific resume version (Module 03 integration).
 */
@Entity
@Table(name = "resume_extraction_results", uniqueConstraints = {
        @UniqueConstraint(name = "uq_resume_extraction_version", columnNames = {"resume_version_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeExtractionResultEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resume_version_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private ResumeVersion resumeVersion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private UserDocument document;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User candidate;

    @Column(name = "status", nullable = false, length = 50)
    private String status;

    @Column(name = "detected_format", nullable = false, length = 20)
    private String detectedFormat;

    @Column(name = "extraction_engine", nullable = false, length = 100)
    private String extractionEngine;

    @Column(name = "page_count", nullable = false)
    @Builder.Default
    private Integer pageCount = 1;

    @Column(name = "line_count", nullable = false)
    @Builder.Default
    private Integer lineCount = 0;

    @Column(name = "word_count", nullable = false)
    @Builder.Default
    private Integer wordCount = 0;

    @Column(name = "character_count", nullable = false)
    @Builder.Default
    private Integer characterCount = 0;

    @Lob
    @Column(name = "normalized_text", columnDefinition = "TEXT")
    private String normalizedText;

    @Lob
    @Column(name = "raw_text", columnDefinition = "TEXT")
    private String rawText;

    @Column(name = "warnings", columnDefinition = "TEXT")
    private String warnings;

    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    @Column(name = "requires_ocr", nullable = false)
    @Builder.Default
    private Boolean requiresOcr = false;

    @Column(name = "duration_ms", nullable = false)
    @Builder.Default
    private Long durationMs = 0L;

    @Column(name = "extracted_at", nullable = false)
    private LocalDateTime extractedAt;

    @PrePersist
    protected void onCreate() {
        if (this.extractedAt == null) {
            this.extractedAt = LocalDateTime.now();
        }
        if (this.pageCount == null) this.pageCount = 1;
        if (this.lineCount == null) this.lineCount = 0;
        if (this.wordCount == null) this.wordCount = 0;
        if (this.characterCount == null) this.characterCount = 0;
        if (this.requiresOcr == null) this.requiresOcr = false;
        if (this.durationMs == null) this.durationMs = 0L;
    }
}

