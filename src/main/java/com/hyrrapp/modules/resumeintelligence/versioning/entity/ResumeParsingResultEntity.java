package com.hyrrapp.modules.resumeintelligence.versioning.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ParsingStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Persistence contract for structured resume parsing outputs produced by downstream modules (Modules 06–12).
 */
@Entity
@Table(name = "resume_parsing_results", uniqueConstraints = {
        @UniqueConstraint(name = "uq_resume_parsing_version", columnNames = {"resume_version_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeParsingResultEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resume_version_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private ResumeVersion resumeVersion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User candidate;

    @Column(name = "parser_version", nullable = false, length = 50)
    @Builder.Default
    private String parserVersion = "1.0.0";

    @Column(name = "schema_version", nullable = false, length = 50)
    @Builder.Default
    private String schemaVersion = "v1";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private ParsingStatus status = ParsingStatus.PENDING;

    @Lob
    @Column(name = "structured_payload", columnDefinition = "TEXT")
    private String structuredPayload;

    @Column(name = "sections_detected", length = 500)
    private String sectionsDetected;

    @Column(name = "confidence_score", precision = 5, scale = 2)
    private BigDecimal confidenceScore;

    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    @Column(name = "parsed_at")
    private LocalDateTime parsedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.parserVersion == null) this.parserVersion = "1.0.0";
        if (this.schemaVersion == null) this.schemaVersion = "v1";
        if (this.status == null) this.status = ParsingStatus.PENDING;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

