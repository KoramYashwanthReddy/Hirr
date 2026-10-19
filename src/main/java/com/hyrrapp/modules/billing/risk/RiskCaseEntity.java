package com.hyrrapp.modules.billing.risk;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "billing_risk_cases", indexes = {
        @Index(name = "idx_risk_case_status", columnList = "status, severity, created_at DESC"),
        @Index(name = "idx_risk_case_acc", columnList = "billing_account_id"),
        @Index(name = "idx_risk_case_reviewer", columnList = "assigned_reviewer, status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskCaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "case_id", nullable = false, unique = true, length = 128)
    private String caseId;

    @Column(name = "assessment_id", nullable = false, length = 128)
    private String assessmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, length = 50)
    private RiskSubjectType subjectType;

    @Column(name = "subject_id", nullable = false, length = 128)
    private String subjectId;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "user_id")
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 30)
    @Builder.Default
    private RiskCategory severity = RiskCategory.HIGH;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private RiskCaseStatus status = RiskCaseStatus.OPEN;

    @Column(name = "assigned_reviewer", length = 150)
    private String assignedReviewer;

    @Column(name = "review_reason", length = 500)
    private String reviewReason;

    @Column(name = "reviewer_notes", columnDefinition = "TEXT")
    private String reviewerNotes;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution", length = 50)
    private RiskCaseResolution resolution;

    @Column(name = "resolution_reason", length = 500)
    private String resolutionReason;

    @Column(name = "resolved_by", length = 150)
    private String resolvedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
        if (status == null) {
            status = RiskCaseStatus.OPEN;
        }
        if (severity == null) {
            severity = RiskCategory.HIGH;
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
