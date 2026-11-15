package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_billing_investigations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sbinv_ref", columnNames = {"investigation_reference"})
        },
        indexes = {
                @Index(name = "idx_sbinv_case_id", columnList = "case_id"),
                @Index(name = "idx_sbinv_type", columnList = "investigation_type"),
                @Index(name = "idx_sbinv_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportBillingInvestigationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investigation_reference", nullable = false, unique = true, length = 64)
    private String investigationReference;

    @Column(name = "case_id", nullable = false)
    private Long caseId;

    @Column(name = "investigation_type", nullable = false, length = 64)
    private String investigationType;

    @Column(name = "diagnostic_findings", nullable = false, columnDefinition = "TEXT")
    private String diagnosticFindings;

    @Column(name = "discrepancy_details", columnDefinition = "TEXT")
    private String discrepancyDetails;

    @Column(name = "recommended_action", length = 255)
    private String recommendedAction;

    @Column(name = "corrective_action_executed")
    @Builder.Default
    private Boolean correctiveActionExecuted = false;

    @Column(name = "action_result_summary", columnDefinition = "TEXT")
    private String actionResultSummary;

    @Column(name = "investigator_id", nullable = false, length = 64)
    private String investigatorId;

    @Column(name = "investigator_name", nullable = false, length = 255)
    private String investigatorName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

