package com.hyrrapp.modules.support.trustsafety.recruitment.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_recruitment_investigations", indexes = {
        @Index(name = "idx_tsri_investigation_id", columnList = "investigation_id"),
        @Index(name = "idx_tsri_sub_type", columnList = "investigation_sub_type"),
        @Index(name = "idx_tsri_target_job", columnList = "target_job_id"),
        @Index(name = "idx_tsri_target_company", columnList = "target_company_id"),
        @Index(name = "idx_tsri_final_finding", columnList = "final_finding")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentInvestigationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investigation_id", nullable = false)
    private Long investigationId;

    @Column(name = "investigation_reference", nullable = false, unique = true, length = 64)
    private String investigationReference;

    @Column(name = "investigation_sub_type", nullable = false, length = 64)
    private String investigationSubType; // FRAUDULENT_JOB, SUSPICIOUS_COMPANY, RECRUITMENT_SCAM, EMPLOYMENT_OFFER_FRAUD

    @Column(name = "target_job_id")
    private Long targetJobId;

    @Column(name = "target_company_id")
    private Long targetCompanyId;

    @Column(name = "target_recruiter_user_id")
    private Long targetRecruiterUserId;

    @Column(name = "source_report_id")
    private Long sourceReportId;

    @Column(name = "source_report_type", length = 64)
    @Builder.Default
    private String sourceReportType = "INTERNAL_DETECTION"; // JOB_FEEDBACK, USER_REPORT, SUPPORT_REFERRAL, INTERNAL_DETECTION

    @Column(name = "job_snapshot_title", length = 255)
    private String jobSnapshotTitle;

    @Column(name = "job_snapshot_company_name", length = 255)
    private String jobSnapshotCompanyName;

    @Column(name = "job_snapshot_location", length = 255)
    private String jobSnapshotLocation;

    @Column(name = "job_snapshot_compensation", length = 255)
    private String jobSnapshotCompensation;

    @Column(name = "job_snapshot_status", length = 64)
    private String jobSnapshotStatus;

    @Column(name = "company_snapshot_domain", length = 255)
    private String companySnapshotDomain;

    @Column(name = "company_snapshot_verification_status", length = 64)
    private String companySnapshotVerificationStatus;

    @Column(name = "final_finding", length = 64)
    private String finalFinding; // INSUFFICIENT_INFORMATION, UNABLE_TO_SUBSTANTIATE, POLICY_CONCERN_IDENTIFIED, VIOLATION_SUBSTANTIATED, REFERRED_FOR_REVIEW, NO_VIOLATION_IDENTIFIED, INCONCLUSIVE

    @Column(name = "finding_rationale", columnDefinition = "TEXT")
    private String findingRationale;

    @Column(name = "follow_up_required", nullable = false)
    @Builder.Default
    private Boolean followUpRequired = false;

    @Column(name = "follow_up_notes", columnDefinition = "TEXT")
    private String followUpNotes;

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

