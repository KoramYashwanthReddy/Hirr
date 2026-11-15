package com.hyrrapp.modules.support.technical.verification.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_verification_executions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sve_exec_ref", columnNames = {"execution_reference"})
        },
        indexes = {
                @Index(name = "idx_sve_exec_ref", columnList = "execution_reference"),
                @Index(name = "idx_sve_criterion_id", columnList = "criterion_id"),
                @Index(name = "idx_sve_plan_id", columnList = "plan_id"),
                @Index(name = "idx_sve_resolution_id", columnList = "resolution_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportVerificationExecutionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "execution_reference", nullable = false, unique = true, length = 64)
    private String executionReference;

    @Column(name = "plan_id", nullable = false)
    private Long planId;

    @Column(name = "criterion_id", nullable = false)
    private Long criterionId;

    @Column(name = "resolution_id", nullable = false)
    private Long resolutionId;

    @Column(name = "attempt_number", nullable = false)
    @Builder.Default
    private Integer attemptNumber = 1;

    @Column(name = "executed_by_id", nullable = false, length = 64)
    private String executedById;

    @Column(name = "executed_by_name", nullable = false, length = 128)
    private String executedByName;

    @Column(name = "executed_at", nullable = false)
    private LocalDateTime executedAt;

    @Column(name = "environment", length = 64)
    @Builder.Default
    private String environment = "STAGING";

    @Column(name = "target_version", length = 64)
    private String targetVersion;

    @Column(name = "outcome", nullable = false, length = 64)
    private String outcome;

    @Column(name = "actual_result", nullable = false, columnDefinition = "TEXT")
    private String actualResult;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "blocker_details", columnDefinition = "TEXT")
    private String blockerDetails;

    @Column(name = "justification", columnDefinition = "TEXT")
    private String justification;

    @Column(name = "evidence_references", columnDefinition = "TEXT")
    private String evidenceReferences;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

