package com.hyrrapp.modules.resumeintelligence.provenance.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.resumeintelligence.provenance.enums.ProvenanceProcessingStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.user.entity.UserDocument;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persisted extraction evidence and provenance entity for a specific resume version.
 */
@Entity
@Table(name = "resume_extraction_provenances", uniqueConstraints = {
        @UniqueConstraint(name = "uk_resume_provenance_version", columnNames = {"resume_version_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeExtractionProvenanceEntity {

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

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private ProvenanceProcessingStatus status;

    @Column(name = "methodology_version", nullable = false, length = 20)
    @Builder.Default
    private String methodologyVersion = "v1.0";

    @Column(name = "total_fields_count", nullable = false)
    @Builder.Default
    private int totalFieldsCount = 0;

    @Column(name = "fields_with_evidence_count", nullable = false)
    @Builder.Default
    private int fieldsWithEvidenceCount = 0;

    @Column(name = "high_confidence_count", nullable = false)
    @Builder.Default
    private int highConfidenceCount = 0;

    @Column(name = "moderate_confidence_count", nullable = false)
    @Builder.Default
    private int moderateConfidenceCount = 0;

    @Column(name = "low_confidence_count", nullable = false)
    @Builder.Default
    private int lowConfidenceCount = 0;

    @Column(name = "unassessed_count", nullable = false)
    @Builder.Default
    private int unassessedCount = 0;

    @Column(name = "requires_review_count", nullable = false)
    @Builder.Default
    private int requiresReviewCount = 0;

    @Column(name = "coverage_percentage", nullable = false, columnDefinition = "NUMERIC(5, 2)")
    @Builder.Default
    private double coveragePercentage = 0.0;

    @Column(name = "average_confidence_score", nullable = false, columnDefinition = "NUMERIC(5, 2)")
    @Builder.Default
    private double averageConfidenceScore = 0.0;

    @Lob
    @Column(name = "provenance_records_json", columnDefinition = "TEXT")
    private String provenanceRecordsJson;

    @Lob
    @Column(name = "summary_stats_json", columnDefinition = "TEXT")
    private String summaryStatsJson;

    @Column(name = "duration_ms", nullable = false)
    @Builder.Default
    private long durationMs = 0;

    @Column(name = "extracted_at", nullable = false)
    private LocalDateTime extractedAt;

    @PrePersist
    protected void onCreate() {
        if (this.extractedAt == null) {
            this.extractedAt = LocalDateTime.now();
        }
    }
}

