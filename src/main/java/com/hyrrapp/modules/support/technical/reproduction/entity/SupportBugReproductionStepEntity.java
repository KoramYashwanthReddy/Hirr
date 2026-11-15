package com.hyrrapp.modules.support.technical.reproduction.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_bug_reproduction_steps",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sbrs_step_id", columnNames = {"step_id"}),
                @UniqueConstraint(name = "uq_sbrs_report_order", columnNames = {"report_id", "step_order"})
        },
        indexes = {
                @Index(name = "idx_sbrs_step_id", columnList = "step_id"),
                @Index(name = "idx_sbrs_report_id", columnList = "report_id"),
                @Index(name = "idx_sbrs_order", columnList = "step_order ASC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportBugReproductionStepEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "step_id", nullable = false, unique = true, length = 64)
    private String stepId;

    @Column(name = "report_id", nullable = false, length = 64)
    private String reportId;

    @Column(name = "step_order", nullable = false)
    private Integer stepOrder;

    @Column(name = "action_performed", nullable = false, columnDefinition = "TEXT")
    private String actionPerformed;

    @Column(name = "input_precondition", columnDefinition = "TEXT")
    private String inputPrecondition;

    @Column(name = "expected_behavior", nullable = false, columnDefinition = "TEXT")
    private String expectedBehavior;

    @Column(name = "observed_behavior", nullable = false, columnDefinition = "TEXT")
    private String observedBehavior;

    @Column(name = "evidence_reference_id", length = 64)
    private String evidenceReferenceId;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

