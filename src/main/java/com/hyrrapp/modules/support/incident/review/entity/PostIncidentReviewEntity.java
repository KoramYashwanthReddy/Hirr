package com.hyrrapp.modules.support.incident.review.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "post_incident_reviews",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_pir_ref", columnNames = {"review_reference"})
        },
        indexes = {
                @Index(name = "idx_pir_ref", columnList = "review_reference"),
                @Index(name = "idx_pir_incident_id", columnList = "incident_id"),
                @Index(name = "idx_pir_status", columnList = "status"),
                @Index(name = "idx_pir_lead", columnList = "review_lead_user_id"),
                @Index(name = "idx_pir_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PostIncidentReviewEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "review_reference", nullable = false, unique = true, length = 64)
    private String reviewReference;

    @Column(name = "incident_id", nullable = false)
    private Long incidentId;

    @Column(name = "incident_reference", nullable = false, length = 64)
    private String incidentReference;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "summary", columnDefinition = "TEXT")
    private String summary;

    @Column(name = "scope_description", columnDefinition = "TEXT")
    private String scopeDescription;

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "INITIATED";

    @Column(name = "severity_snapshot", nullable = false, length = 32)
    @Builder.Default
    private String severitySnapshot = "SEV2";

    @Column(name = "review_lead_user_id", length = 64)
    private String reviewLeadUserId;

    @Column(name = "review_lead_name", length = 255)
    private String reviewLeadName;

    @Column(name = "review_lead_email", length = 255)
    private String reviewLeadEmail;

    @Column(name = "target_completion_date")
    private LocalDateTime targetCompletionDate;

    @Column(name = "actual_completion_date")
    private LocalDateTime actualCompletionDate;

    @Column(name = "meeting_scheduled_at")
    private LocalDateTime meetingScheduledAt;

    @Column(name = "meeting_conducted_at")
    private LocalDateTime meetingConductedAt;

    @Column(name = "meeting_notes", columnDefinition = "TEXT")
    private String meetingNotes;

    @Column(name = "executive_summary", columnDefinition = "TEXT")
    private String executiveSummary;

    @Column(name = "time_to_detect_minutes")
    private Integer timeToDetectMinutes;

    @Column(name = "time_to_acknowledge_minutes")
    private Integer timeToAcknowledgeMinutes;

    @Column(name = "time_to_mitigate_minutes")
    private Integer timeToMitigateMinutes;

    @Column(name = "time_to_restore_minutes")
    private Integer timeToRestoreMinutes;

    @Column(name = "time_to_resolve_minutes")
    private Integer timeToResolveMinutes;

    @Column(name = "what_worked_well", columnDefinition = "TEXT")
    private String whatWorkedWell;

    @Column(name = "what_did_not_work_well", columnDefinition = "TEXT")
    private String whatDidNotWorkWell;

    @Column(name = "lessons_learned", columnDefinition = "TEXT")
    private String lessonsLearned;

    @Column(name = "root_cause_status", length = 64)
    @Builder.Default
    private String rootCauseStatus = "SUSPECTED";

    @Column(name = "current_report_version")
    @Builder.Default
    private Integer currentReportVersion = 1;

    @Column(name = "approved_report_version")
    private Integer approvedReportVersion;

    @Column(name = "approved_by_user_id", length = 64)
    private String approvedByUserId;

    @Column(name = "approved_by_name", length = 255)
    private String approvedByName;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "approval_notes", columnDefinition = "TEXT")
    private String approvalNotes;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "closure_decision", length = 64)
    private String closureDecision;

    @Column(name = "closure_reason", columnDefinition = "TEXT")
    private String closureReason;

    @Column(name = "closed_by_user_id", length = 64)
    private String closedByUserId;

    @Column(name = "closed_by_name", length = 255)
    private String closedByName;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "has_outstanding_actions")
    @Builder.Default
    private Boolean hasOutstandingActions = false;

    @Column(name = "residual_risk_assessment", length = 64)
    @Builder.Default
    private String residualRiskAssessment = "LOW";

    @Column(name = "created_by_user_id", length = 64)
    private String createdByUserId;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // Convenience alias
    public String getClosureSummary() {
        return closureReason;
    }

    public void setClosureSummary(String summary) {
        this.closureReason = summary;
    }
}
