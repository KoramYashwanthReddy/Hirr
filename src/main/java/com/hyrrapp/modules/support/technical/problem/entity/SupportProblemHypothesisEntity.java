package com.hyrrapp.modules.support.technical.problem.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_problem_hypotheses",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sph_reference", columnNames = {"hypothesis_reference"})
        },
        indexes = {
                @Index(name = "idx_sph_problem_id", columnList = "problem_id"),
                @Index(name = "idx_sph_status", columnList = "status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportProblemHypothesisEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "hypothesis_id")
    private Long hypothesisId;

    @Column(name = "hypothesis_reference", nullable = false, unique = true, length = 64)
    private String hypothesisReference;

    @Column(name = "problem_id", nullable = false)
    private Long problemId;

    @Column(name = "hypothesis_order", nullable = false)
    @Builder.Default
    private Integer hypothesisOrder = 1;

    @Column(name = "summary", nullable = false, length = 255)
    private String summary;

    @Column(name = "detailed_explanation", nullable = false, columnDefinition = "TEXT")
    private String detailedExplanation;

    @Column(name = "suspected_component", length = 128)
    private String suspectedComponent;

    @Column(name = "proposed_failure_mechanism", columnDefinition = "TEXT")
    private String proposedFailureMechanism;

    @Column(name = "supporting_evidence", columnDefinition = "TEXT")
    private String supportingEvidence;

    @Column(name = "contradicting_evidence", columnDefinition = "TEXT")
    private String contradictingEvidence;

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "PROPOSED";

    @Column(name = "investigator_id", length = 128)
    private String investigatorId;

    @Column(name = "investigator_name", length = 128)
    private String investigatorName;

    @Column(name = "decision_rationale", columnDefinition = "TEXT")
    private String decisionRationale;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
