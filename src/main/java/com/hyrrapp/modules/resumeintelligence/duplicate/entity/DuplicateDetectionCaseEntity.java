package com.hyrrapp.modules.resumeintelligence.duplicate.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateCategory;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateConfidenceLevel;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.ReconciliationStatus;
import com.hyrrapp.modules.user.entity.UserDocument;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persisted duplicate detection case holding relationship evidence, confidence ratings,
 * reviewer decisions, and reconciliation tracking.
 */
@Entity
@Table(
        name = "duplicate_detection_cases",
        indexes = {
                @Index(name = "idx_dup_cases_source_cand", columnList = "source_candidate_id"),
                @Index(name = "idx_dup_cases_target_cand", columnList = "target_candidate_id"),
                @Index(name = "idx_dup_cases_source_doc", columnList = "source_document_id"),
                @Index(name = "idx_dup_cases_target_doc", columnList = "target_document_id"),
                @Index(name = "idx_dup_cases_checksum", columnList = "file_checksum"),
                @Index(name = "idx_dup_cases_review_status", columnList = "review_status"),
                @Index(name = "idx_dup_cases_category", columnList = "category")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DuplicateDetectionCaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 50)
    private DuplicateCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "confidence_level", nullable = false, length = 50)
    private DuplicateConfidenceLevel confidenceLevel;

    @Column(name = "confidence_score", nullable = false)
    @Builder.Default
    private Double confidenceScore = 0.0;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_candidate_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User sourceCandidate;

    @Column(name = "source_candidate_id", insertable = false, updatable = false)
    private Long sourceCandidateId;

    public Long getSourceCandidateId() {
        if (this.sourceCandidateId != null) return this.sourceCandidateId;
        return this.sourceCandidate != null ? this.sourceCandidate.getId() : null;
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_candidate_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User targetCandidate;

    @Column(name = "target_candidate_id", insertable = false, updatable = false)
    private Long targetCandidateId;

    public Long getTargetCandidateId() {
        if (this.targetCandidateId != null) return this.targetCandidateId;
        return this.targetCandidate != null ? this.targetCandidate.getId() : null;
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_document_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private UserDocument sourceDocument;

    @Column(name = "source_document_id", insertable = false, updatable = false)
    private Long sourceDocumentId;

    public Long getSourceDocumentId() {
        if (this.sourceDocumentId != null) return this.sourceDocumentId;
        return this.sourceDocument != null ? this.sourceDocument.getId() : null;
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_document_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private UserDocument targetDocument;

    @Column(name = "target_document_id", insertable = false, updatable = false)
    private Long targetDocumentId;

    public Long getTargetDocumentId() {
        if (this.targetDocumentId != null) return this.targetDocumentId;
        return this.targetDocument != null ? this.targetDocument.getId() : null;
    }

    @Column(name = "file_checksum", length = 64)
    private String fileChecksum;

    @Column(name = "match_rationale", nullable = false, columnDefinition = "TEXT")
    private String matchRationale;

    @Column(name = "evidence_summary", columnDefinition = "TEXT")
    private String evidenceSummary;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 50)
    @Builder.Default
    private DuplicateReviewStatus reviewStatus = DuplicateReviewStatus.PENDING_REVIEW;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by_user_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User reviewedByUser;

    @Column(name = "reviewed_by_user_id", insertable = false, updatable = false)
    private Long reviewedByUserId;

    public Long getReviewedByUserId() {
        if (this.reviewedByUserId != null) return this.reviewedByUserId;
        return this.reviewedByUser != null ? this.reviewedByUser.getId() : null;
    }

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "review_notes", columnDefinition = "TEXT")
    private String reviewNotes;

    @Enumerated(EnumType.STRING)
    @Column(name = "reconciliation_status", nullable = false, length = 50)
    @Builder.Default
    private ReconciliationStatus reconciliationStatus = ReconciliationStatus.NOT_RECONCILED;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reconciled_by_user_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User reconciledByUser;

    @Column(name = "reconciled_by_user_id", insertable = false, updatable = false)
    private Long reconciledByUserId;

    public Long getReconciledByUserId() {
        if (this.reconciledByUserId != null) return this.reconciledByUserId;
        return this.reconciledByUser != null ? this.reconciledByUser.getId() : null;
    }

    @Column(name = "reconciled_at")
    private LocalDateTime reconciledAt;

    @Column(name = "reconciliation_notes", columnDefinition = "TEXT")
    private String reconciliationNotes;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "detection_reference", length = 64)
    private String detectionReference;

    @Column(name = "subject_type", length = 50)
    @Builder.Default
    private String subjectType = "RESUME";

    @Column(name = "subject_id")
    private Long subjectId;

    @Column(name = "detection_status", length = 50)
    @Builder.Default
    private String detectionStatus = "COMPLETED";

    @Column(name = "overall_classification", length = 50)
    @Builder.Default
    private String overallClassification = "POTENTIAL_DUPLICATE";

    @Column(name = "algorithm_version", length = 50)
    @Builder.Default
    private String algorithmVersion = "v1.0.0";

    @Column(name = "normalization_version", length = 50)
    @Builder.Default
    private String normalizationVersion = "v1.0.0";

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "total_matches_count")
    @Builder.Default
    private Integer totalMatchesCount = 0;

    @Column(name = "total_findings_count")
    @Builder.Default
    private Integer totalFindingsCount = 0;

    @Column(name = "summary_outcome", columnDefinition = "TEXT")
    private String summaryOutcome;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.reviewStatus == null) this.reviewStatus = DuplicateReviewStatus.PENDING_REVIEW;
        if (this.reconciliationStatus == null) this.reconciliationStatus = ReconciliationStatus.NOT_RECONCILED;
        if (this.confidenceScore == null) this.confidenceScore = 0.0;
        if (this.detectionReference == null) this.detectionReference = java.util.UUID.randomUUID().toString();
        if (this.subjectType == null) this.subjectType = "RESUME";
        if (this.detectionStatus == null) this.detectionStatus = "COMPLETED";
        if (this.overallClassification == null) this.overallClassification = "POTENTIAL_DUPLICATE";
        if (this.algorithmVersion == null) this.algorithmVersion = "v1.0.0";
        if (this.normalizationVersion == null) this.normalizationVersion = "v1.0.0";
        if (this.totalMatchesCount == null) this.totalMatchesCount = 0;
        if (this.totalFindingsCount == null) this.totalFindingsCount = 0;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
