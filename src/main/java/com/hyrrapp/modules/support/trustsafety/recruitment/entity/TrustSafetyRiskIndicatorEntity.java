package com.hyrrapp.modules.support.trustsafety.recruitment.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_risk_indicators", indexes = {
        @Index(name = "idx_tsri_inv_id", columnList = "investigation_id"),
        @Index(name = "idx_tsri_ind_type", columnList = "indicator_type"),
        @Index(name = "idx_tsri_review_status", columnList = "review_status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyRiskIndicatorEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investigation_id", nullable = false)
    private Long investigationId;

    @Column(name = "investigation_reference", nullable = false, length = 64)
    private String investigationReference;

    @Column(name = "indicator_type", nullable = false, length = 64)
    private String indicatorType; // MULTIPLE_JOB_REPORTS, MULTIPLE_SUSPICIOUS_COMPANY_JOBS, PAYMENT_REQUEST_ALLEGED, CONFLICTING_COMPANY_INFO, SUSPICIOUS_APPLICATION_DESTINATION, UNVERIFIED_RECRUITMENT_DOMAIN, FREQUENT_JOB_DATA_MUTATIONS, RELATED_INVESTIGATION_CONCERNS

    @Column(name = "indicator_description", nullable = false, length = 512)
    private String indicatorDescription;

    @Column(name = "plain_language_explanation", nullable = false, columnDefinition = "TEXT")
    private String plainLanguageExplanation;

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "MEDIUM"; // LOW, MEDIUM, HIGH, CRITICAL

    @Column(name = "is_system_generated", nullable = false)
    @Builder.Default
    private Boolean isSystemGenerated = true;

    @Column(name = "originating_record_ref", length = 128)
    private String originatingRecordRef;

    @Column(name = "detection_timestamp", nullable = false)
    private LocalDateTime detectionTimestamp;

    @Column(name = "review_status", nullable = false, length = 64)
    @Builder.Default
    private String reviewStatus = "ACTIVE"; // ACTIVE, REVIEWED_RELEVANT, REVIEWED_IRRELEVANT, DISMISSED

    @Column(name = "reviewed_by_id", length = 64)
    private String reviewedById;

    @Column(name = "reviewed_by_name", length = 255)
    private String reviewedByName;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "reviewer_assessment", columnDefinition = "TEXT")
    private String reviewerAssessment;

    @Column(name = "dismissal_reason", columnDefinition = "TEXT")
    private String dismissalReason;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (detectionTimestamp == null) {
            detectionTimestamp = LocalDateTime.now();
        }
    }
}

