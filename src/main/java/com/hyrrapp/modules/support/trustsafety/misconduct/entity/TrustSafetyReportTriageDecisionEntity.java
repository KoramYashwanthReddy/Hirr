package com.hyrrapp.modules.support.trustsafety.misconduct.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_report_triage_decisions", indexes = {
        @Index(name = "idx_tsrtd_report_id", columnList = "report_id"),
        @Index(name = "idx_tsrtd_decision", columnList = "decision")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyReportTriageDecisionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "report_id", nullable = false)
    private Long reportId;

    @Column(name = "report_reference", nullable = false, length = 64)
    private String reportReference;

    @Column(name = "decision", nullable = false, length = 64)
    private String decision; // ACCEPT_FOR_REVIEW, REQUEST_ADDITIONAL_INFO, LINK_TO_INVESTIGATION, REFER_TO_MODULE_72, ESCALATE_TO_SENIOR, CLOSE_OUT_OF_SCOPE, CLOSE_DUPLICATE, CLOSE_AFTER_REVIEW

    @Column(name = "decision_reason", nullable = false, columnDefinition = "TEXT")
    private String decisionReason;

    @Column(name = "decided_by_id", nullable = false, length = 64)
    private String decidedById;

    @Column(name = "decided_by_name", nullable = false)
    private String decidedByName;

    @Column(name = "previous_status", length = 64)
    private String previousStatus;

    @Column(name = "new_status", nullable = false, length = 64)
    private String newStatus;

    @Column(name = "previous_priority", length = 64)
    private String previousPriority;

    @Column(name = "new_priority", length = 64)
    private String newPriority;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}

