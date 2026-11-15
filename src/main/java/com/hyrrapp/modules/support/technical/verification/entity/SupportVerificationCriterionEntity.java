package com.hyrrapp.modules.support.technical.verification.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_verification_criteria",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_svc_crit_ref", columnNames = {"criterion_reference"})
        },
        indexes = {
                @Index(name = "idx_svc_crit_ref", columnList = "criterion_reference"),
                @Index(name = "idx_svc_plan_id", columnList = "plan_id"),
                @Index(name = "idx_svc_status", columnList = "status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportVerificationCriterionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "criterion_reference", nullable = false, unique = true, length = 64)
    private String criterionReference;

    @Column(name = "plan_id", nullable = false)
    private Long planId;

    @Column(name = "criterion_order", nullable = false)
    @Builder.Default
    private Integer criterionOrder = 1;

    @Column(name = "category", nullable = false, length = 64)
    @Builder.Default
    private String category = "FUNCTIONAL_CORRECTNESS";

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "procedure_steps", nullable = false, columnDefinition = "TEXT")
    private String procedureSteps;

    @Column(name = "expected_outcome", nullable = false, columnDefinition = "TEXT")
    private String expectedOutcome;

    @Column(name = "is_mandatory", nullable = false)
    @Builder.Default
    private Boolean isMandatory = true;

    @Column(name = "requires_evidence", nullable = false)
    @Builder.Default
    private Boolean requiresEvidence = false;

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "PENDING";

    @Column(name = "actual_outcome", columnDefinition = "TEXT")
    private String actualOutcome;

    @Column(name = "execution_notes", columnDefinition = "TEXT")
    private String executionNotes;

    @Column(name = "last_executed_at")
    private LocalDateTime lastExecutedAt;

    @Column(name = "last_executed_by_id", length = 64)
    private String lastExecutedById;

    @Column(name = "last_executed_by_name", length = 128)
    private String lastExecutedByName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

