package com.hyrrapp.modules.support.improvement.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "qip_process_initiatives")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProcessInitiativeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "initiative_id", nullable = false, unique = true, length = 64)
    private String initiativeId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "problem_statement", nullable = false, columnDefinition = "TEXT")
    private String problemStatement;

    @Column(name = "business_justification", nullable = false, columnDefinition = "TEXT")
    private String businessJustification;

    @Column(name = "affected_process", nullable = false, length = 128)
    private String affectedProcess;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "affected_queue_or_team", length = 128)
    private String affectedQueueOrTeam;

    @Column(name = "proposed_change", nullable = false, columnDefinition = "TEXT")
    private String proposedChange;

    @Column(name = "expected_benefits", nullable = false, columnDefinition = "TEXT")
    private String expectedBenefits;

    @Column(name = "risk_assessment", nullable = false, columnDefinition = "TEXT")
    private String riskAssessment;

    @Column(name = "dependencies", columnDefinition = "TEXT")
    private String dependencies;

    @Column(name = "success_criteria", nullable = false, columnDefinition = "TEXT")
    private String successCriteria;

    @Column(name = "pilot_scope", columnDefinition = "TEXT")
    private String pilotScope;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "DRAFT"; // DRAFT, SUBMITTED, UNDER_REVIEW, APPROVED, REJECTED, PLANNED, IN_PROGRESS, VALIDATING, COMPLETED, ROLLED_BACK, CANCELLED

    @Column(name = "proposer_id", nullable = false)
    private Long proposerId;

    @Column(name = "approver_id")
    private Long approverId;

    @Column(name = "planned_start_date")
    private LocalDate plannedStartDate;

    @Column(name = "target_completion_date")
    private LocalDate targetCompletionDate;

    @Column(name = "actual_completion_date")
    private LocalDate actualCompletionDate;

    @Column(name = "outcome_summary", columnDefinition = "TEXT")
    private String outcomeSummary;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @OneToMany(mappedBy = "initiative", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ProcessApprovalEntity> approvals = new ArrayList<>();

    @OneToMany(mappedBy = "initiative", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ProcessRollbackEntity> rollbacks = new ArrayList<>();
}

