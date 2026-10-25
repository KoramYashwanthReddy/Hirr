package com.hyrrapp.modules.company.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "verification_reviews",
        indexes = {
                @Index(name = "idx_verif_reviews_case_id", columnList = "verification_case_id"),
                @Index(name = "idx_verif_reviews_stage_id", columnList = "verification_stage_id"),
                @Index(name = "idx_verif_reviews_created", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "verification_case_id", nullable = false)
    @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE)
    private CompanyVerificationCase verificationCase;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verification_stage_id")
    private VerificationStage verificationStage;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reviewer_id", nullable = false)
    private User reviewer;

    @Column(name = "action", nullable = false, length = 50)
    private String action;

    @Column(name = "decision_type", length = 50)
    private String decisionType;

    @Enumerated(EnumType.STRING)
    @Column(name = "stage_type", length = 50)
    private VerificationStageType stageType;

    @Column(name = "stage_key", length = 64)
    private String stageKey;

    @Column(name = "internal_notes", columnDefinition = "TEXT")
    private String internalNotes;

    @Column(name = "applicant_feedback", columnDefinition = "TEXT")
    private String applicantFeedback;

    @Column(name = "associated_evidence_ids")
    private String associatedEvidenceIds;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
