package com.hyrrapp.modules.duplicate.entity;

import com.hyrrapp.modules.duplicate.model.DuplicateConfidence;
import com.hyrrapp.modules.duplicate.model.DuplicateMatchCategory;
import com.hyrrapp.modules.duplicate.model.DuplicateSubjectType;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "duplicate_matches",
        indexes = {
                @Index(name = "idx_dup_matches_case", columnList = "case_id"),
                @Index(name = "idx_dup_matches_company", columnList = "company_id"),
                @Index(name = "idx_dup_matches_source", columnList = "source_record_type, source_record_id"),
                @Index(name = "idx_dup_matches_matched", columnList = "matched_record_type, matched_record_id"),
                @Index(name = "idx_dup_matches_category", columnList = "match_category"),
                @Index(name = "idx_dup_matches_status", columnList = "match_status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DuplicateMatchEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "case_id", nullable = false)
    private Long caseId;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_record_type", nullable = false, length = 50)
    private DuplicateSubjectType sourceRecordType;

    @Column(name = "source_record_id", nullable = false)
    private Long sourceRecordId;

    @Enumerated(EnumType.STRING)
    @Column(name = "matched_record_type", nullable = false, length = 50)
    private DuplicateSubjectType matchedRecordType;

    @Column(name = "matched_record_id", nullable = false)
    private Long matchedRecordId;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_category", nullable = false, length = 50)
    private DuplicateMatchCategory matchCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "confidence_level", nullable = false, length = 50)
    private DuplicateConfidence confidenceLevel;

    @Column(name = "confidence_score", nullable = false)
    @Builder.Default
    private Double confidenceScore = 0.0;

    @Column(name = "evidence_summary", columnDefinition = "TEXT")
    private String evidenceSummary;

    @Column(name = "matched_signals", columnDefinition = "TEXT")
    private String matchedSignals;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_status", nullable = false, length = 50)
    @Builder.Default
    private DuplicateReviewStatus matchStatus = DuplicateReviewStatus.POTENTIAL_DUPLICATE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.matchStatus == null) {
            this.matchStatus = DuplicateReviewStatus.POTENTIAL_DUPLICATE;
        }
        if (this.confidenceScore == null) {
            this.confidenceScore = 0.0;
        }
    }
}

