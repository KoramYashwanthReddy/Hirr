package com.hyrrapp.modules.resumeintelligence.duplicate.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.ReconciliationAction;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Immutable audit record tracking candidate reconciliation and account merge operations.
 */
@Entity
@Table(
        name = "candidate_reconciliation_audits",
        indexes = {
                @Index(name = "idx_cand_recon_canonical", columnList = "canonical_candidate_id"),
                @Index(name = "idx_cand_recon_merged", columnList = "merged_candidate_id"),
                @Index(name = "idx_cand_recon_case", columnList = "case_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateReconciliationAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "case_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private DuplicateDetectionCaseEntity detectionCase;

    @Column(name = "case_id", insertable = false, updatable = false)
    private Long caseId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "canonical_candidate_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User canonicalCandidate;

    @Column(name = "canonical_candidate_id", insertable = false, updatable = false)
    private Long canonicalCandidateId;

    public Long getCanonicalCandidateId() {
        if (this.canonicalCandidateId != null) return this.canonicalCandidateId;
        return this.canonicalCandidate != null ? this.canonicalCandidate.getId() : null;
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "merged_candidate_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User mergedCandidate;

    @Column(name = "merged_candidate_id", insertable = false, updatable = false)
    private Long mergedCandidateId;

    public Long getMergedCandidateId() {
        if (this.mergedCandidateId != null) return this.mergedCandidateId;
        return this.mergedCandidate != null ? this.mergedCandidate.getId() : null;
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_user_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User actorUser;

    @Column(name = "actor_user_id", insertable = false, updatable = false)
    private Long actorUserId;

    public Long getActorUserId() {
        if (this.actorUserId != null) return this.actorUserId;
        return this.actorUser != null ? this.actorUser.getId() : null;
    }

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 50)
    private ReconciliationAction action;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "reconciled_entities_count", nullable = false)
    @Builder.Default
    private Integer reconciledEntitiesCount = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.reconciledEntitiesCount == null) this.reconciledEntitiesCount = 0;
    }
}

