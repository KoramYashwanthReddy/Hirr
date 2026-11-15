package com.hyrrapp.modules.support.incident.review.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "review_report_versions",
        indexes = {
                @Index(name = "idx_rrv_review_id", columnList = "review_id"),
                @Index(name = "idx_rrv_version", columnList = "review_id, version_number")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewReportVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "review_id", nullable = false)
    private Long reviewId;

    @Column(name = "review_reference", length = 64)
    private String reviewReference;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Column(name = "report_title", length = 255)
    @Builder.Default
    private String reportTitle = "Post-Incident Review Report";

    @Column(name = "executive_summary", columnDefinition = "TEXT")
    private String executiveSummary;

    @Column(name = "incident_overview", columnDefinition = "TEXT")
    private String incidentOverview;

    @Column(name = "timeline_summary", columnDefinition = "TEXT")
    private String timelineSummary;

    @Column(name = "impact_analysis", columnDefinition = "TEXT")
    private String impactAnalysis;

    @Column(name = "detection_analysis", columnDefinition = "TEXT")
    private String detectionAnalysis;

    @Column(name = "response_assessment", columnDefinition = "TEXT")
    private String responseAssessment;

    @Column(name = "recovery_analysis", columnDefinition = "TEXT")
    private String recoveryAnalysis;

    @Column(name = "root_cause_summary", columnDefinition = "TEXT")
    private String rootCauseSummary;

    @Column(name = "contributing_factors_summary", columnDefinition = "TEXT")
    private String contributingFactorsSummary;

    @Column(name = "what_worked_well", columnDefinition = "TEXT")
    private String whatWorkedWell;

    @Column(name = "what_did_not_work_well", columnDefinition = "TEXT")
    private String whatDidNotWorkWell;

    @Column(name = "where_we_got_lucky", columnDefinition = "TEXT")
    private String whereWeGotLucky;

    @Column(name = "lessons_learned", columnDefinition = "TEXT")
    private String lessonsLearned;

    @Column(name = "containment_evaluation", columnDefinition = "TEXT")
    private String containmentEvaluation;

    @Column(name = "communication_evaluation", columnDefinition = "TEXT")
    private String communicationEvaluation;

    @Column(name = "technical_details_json", columnDefinition = "TEXT")
    private String technicalDetailsJson;

    @Column(name = "recommendations_json", columnDefinition = "TEXT")
    private String recommendationsJson;

    @Column(name = "action_plan_summary", columnDefinition = "TEXT")
    private String actionPlanSummary;

    @Column(name = "outstanding_risks", columnDefinition = "TEXT")
    private String outstandingRisks;

    @Column(name = "unresolved_questions", columnDefinition = "TEXT")
    private String unresolvedQuestions;

    @Column(name = "author_user_id", length = 64)
    private String authorUserId;

    @Column(name = "author_name", length = 255)
    private String authorName;

    @Column(name = "submitted_by_user_id", length = 64)
    private String submittedByUserId;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "change_summary", columnDefinition = "TEXT")
    private String changeSummary;

    @Column(name = "approval_status", nullable = false, length = 32)
    @Builder.Default
    private String approvalStatus = "DRAFT";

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

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Aliases
    public String getStatus() {
        return approvalStatus;
    }

    public void setStatus(String status) {
        this.approvalStatus = status;
    }

    public String getAuthoredByUserId() {
        return authorUserId;
    }

    public void setAuthoredByUserId(String id) {
        this.authorUserId = id;
    }

    public String getRootCauseAnalysis() {
        return rootCauseSummary;
    }

    public void setRootCauseAnalysis(String rca) {
        this.rootCauseSummary = rca;
    }

    public String getImpactSummary() {
        return impactAnalysis;
    }

    public void setImpactSummary(String impact) {
        this.impactAnalysis = impact;
    }

    public String getResponseEvaluation() {
        return responseAssessment;
    }

    public void setResponseEvaluation(String resp) {
        this.responseAssessment = resp;
    }

    public String getWhatWentWell() {
        return whatWorkedWell;
    }

    public void setWhatWentWell(String val) {
        this.whatWorkedWell = val;
    }

    public String getWhatWentWrong() {
        return whatDidNotWorkWell;
    }

    public void setWhatWentWrong(String val) {
        this.whatDidNotWorkWell = val;
    }

    public String getDetectionEvaluation() {
        return detectionAnalysis;
    }

    public void setDetectionEvaluation(String val) {
        this.detectionAnalysis = val;
    }

    public String getChangeLog() {
        return changeSummary;
    }

    public void setChangeLog(String val) {
        this.changeSummary = val;
    }
}
