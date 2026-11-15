package com.hyrrapp.modules.support.trustsafety.misconduct.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_misconduct_reports", indexes = {
        @Index(name = "idx_tsmr_reference", columnList = "report_reference"),
        @Index(name = "idx_tsmr_reporter_id", columnList = "reporter_user_id"),
        @Index(name = "idx_tsmr_type_category", columnList = "report_type, report_category"),
        @Index(name = "idx_tsmr_target", columnList = "target_type, target_id"),
        @Index(name = "idx_tsmr_status", columnList = "status"),
        @Index(name = "idx_tsmr_priority", columnList = "priority"),
        @Index(name = "idx_tsmr_urgency", columnList = "urgency_indicator"),
        @Index(name = "idx_tsmr_investigation_id", columnList = "investigation_id"),
        @Index(name = "idx_tsmr_created_at", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyMisconductReportEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "report_reference", nullable = false, unique = true, length = 64)
    private String reportReference;

    @Column(name = "reporter_user_id", nullable = false)
    private Long reporterUserId;

    @Column(name = "reporter_email")
    private String reporterEmail;

    @Column(name = "reporter_role", nullable = false, length = 64)
    @Builder.Default
    private String reporterRole = "USER";

    @Column(name = "report_type", nullable = false, length = 64)
    private String reportType; // HARASSMENT, ABUSE, IMPERSONATION, MISCONDUCT, OTHER_POLICY_CONCERN

    @Column(name = "report_category", nullable = false, length = 64)
    private String reportCategory;

    @Column(name = "target_type", nullable = false, length = 64)
    private String targetType; // USER, RECRUITER, COMPANY, JOB_POSTING, COMMUNICATION_MESSAGE, OTHER

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "target_name")
    private String targetName;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "incident_date")
    private LocalDateTime incidentDate;

    @Column(name = "incident_context", columnDefinition = "TEXT")
    private String incidentContext;

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "SUBMITTED"; // SUBMITTED, AWAITING_TRIAGE, UNDER_REVIEW, ADDITIONAL_INFO_REQUESTED, LINKED_TO_INVESTIGATION, RESOLVED, CLOSED

    @Column(name = "user_visible_status", nullable = false, length = 64)
    @Builder.Default
    private String userVisibleStatus = "RECEIVED"; // RECEIVED, UNDER_REVIEW, INFORMATION_REQUESTED, RESOLVED, CLOSED

    @Column(name = "priority", nullable = false, length = 64)
    @Builder.Default
    private String priority = "STANDARD"; // STANDARD, ELEVATED, HIGH, URGENT

    @Column(name = "urgency_indicator", nullable = false, length = 64)
    @Builder.Default
    private String urgencyIndicator = "NONE"; // CREDIBLE_THREAT_ALLEGED, INTIMIDATION_OR_RETALIATION, REPEATED_UNWANTED_CONTACT, SENSITIVE_INFO_HARVESTING, ONGOING_IMMINENT_HARM, NONE

    @Column(name = "urgency_rationale", columnDefinition = "TEXT")
    private String urgencyRationale;

    @Column(name = "requires_confidentiality_handling", nullable = false)
    @Builder.Default
    private Boolean requiresConfidentialityHandling = false;

    @Column(name = "good_faith_confirmed", nullable = false)
    @Builder.Default
    private Boolean goodFaithConfirmed = true;

    @Column(name = "evidence_reference_url", length = 512)
    private String evidenceReferenceUrl;

    @Column(name = "evidence_notes", columnDefinition = "TEXT")
    private String evidenceNotes;

    @Column(name = "assigned_investigator_id", length = 64)
    private String assignedInvestigatorId;

    @Column(name = "assigned_investigator_name")
    private String assignedInvestigatorName;

    @Column(name = "investigation_id")
    private Long investigationId;

    @Column(name = "investigation_reference", length = 64)
    private String investigationReference;

    @Column(name = "module72_investigation_id")
    private Long module72InvestigationId;

    @Column(name = "is_duplicate", nullable = false)
    @Builder.Default
    private Boolean isDuplicate = false;

    @Column(name = "duplicate_of_report_id")
    private Long duplicateOfReportId;

    @Column(name = "safe_closure_summary", columnDefinition = "TEXT")
    private String safeClosureSummary;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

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

