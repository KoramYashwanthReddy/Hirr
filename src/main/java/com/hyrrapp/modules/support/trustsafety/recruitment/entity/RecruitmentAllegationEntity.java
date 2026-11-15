package com.hyrrapp.modules.support.trustsafety.recruitment.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_recruitment_allegations", indexes = {
        @Index(name = "idx_tsra_investigation_id", columnList = "investigation_id"),
        @Index(name = "idx_tsra_category", columnList = "allegation_category"),
        @Index(name = "idx_tsra_status", columnList = "allegation_status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentAllegationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investigation_id", nullable = false)
    private Long investigationId;

    @Column(name = "investigation_reference", nullable = false, length = 64)
    private String investigationReference;

    @Column(name = "allegation_category", nullable = false, length = 64)
    private String allegationCategory; // ADVANCE_FEE_SCAM, APPLICANT_PAYMENT_REQUEST, FAKE_JOB_OFFER, MISLEADING_COMPENSATION, IMPERSONATING_EMPLOYER, SUSPICIOUS_APPLICATION_DESTINATION, CREDENTIAL_SOLICITATION, SENSITIVE_INFO_REQUEST, DECEPTIVE_COMMUNICATION, OTHER_RECRUITMENT_SCAM

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "target_job_id")
    private Long targetJobId;

    @Column(name = "target_company_id")
    private Long targetCompanyId;

    @Column(name = "source_report_id")
    private Long sourceReportId;

    @Column(name = "is_payment_requested", nullable = false)
    @Builder.Default
    private Boolean isPaymentRequested = false;

    @Column(name = "reported_payment_amount", precision = 12, scale = 2)
    private BigDecimal reportedPaymentAmount;

    @Column(name = "reported_payment_currency", length = 8)
    @Builder.Default
    private String reportedPaymentCurrency = "USD";

    @Column(name = "reported_payment_purpose", length = 255)
    private String reportedPaymentPurpose;

    @Column(name = "allegation_status", nullable = false, length = 64)
    @Builder.Default
    private String allegationStatus = "UNVERIFIED"; // UNVERIFIED, UNDER_REVIEW, SUBSTANTIATED, UNSUBSTANTIATED, REFUTED

    @Column(name = "supporting_evidence_notes", columnDefinition = "TEXT")
    private String supportingEvidenceNotes;

    @Column(name = "contradicting_evidence_notes", columnDefinition = "TEXT")
    private String contradictingEvidenceNotes;

    @Column(name = "investigator_conclusion", columnDefinition = "TEXT")
    private String investigatorConclusion;

    @Column(name = "created_by_id", nullable = false, length = 64)
    private String createdById;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

