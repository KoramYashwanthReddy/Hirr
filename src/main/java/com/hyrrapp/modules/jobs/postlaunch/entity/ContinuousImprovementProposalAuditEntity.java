package com.hyrrapp.modules.jobs.postlaunch.entity;

import com.hyrrapp.modules.jobs.postlaunch.enums.ProposalStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Immutable audit history for proposal decisions and state transitions (Module 50).
 */
@Entity
@Table(
        name = "continuous_improvement_proposal_audits",
        indexes = {
                @Index(name = "idx_cipa_proposal_id", columnList = "proposal_id, created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContinuousImprovementProposalAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "proposal_id", nullable = false)
    private Long proposalId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 50)
    private ProposalStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 50)
    private ProposalStatus toStatus;

    @Column(name = "actor_email", nullable = false, length = 150)
    private String actorEmail;

    @Column(name = "decision_rationale", length = 2000)
    private String decisionRationale;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}

