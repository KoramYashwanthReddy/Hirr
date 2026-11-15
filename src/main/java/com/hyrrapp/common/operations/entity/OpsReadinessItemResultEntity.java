package com.hyrrapp.common.operations.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_ops_readiness_item_results")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsReadinessItemResultEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "result_id", nullable = false, unique = true, length = 64)
    private String resultId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assessment_id", referencedColumnName = "assessment_id", nullable = false)
    private OpsReadinessAssessmentEntity assessment;

    @Column(name = "item_id", nullable = false, length = 64)
    private String itemId;

    @Column(name = "outcome", nullable = false, length = 40)
    private String outcome; // PASS, FAIL, BLOCKED, NOT_APPLICABLE, REQUIRES_MANUAL_REVIEW, EVIDENCE_MISSING, STALE_EVIDENCE

    @Column(name = "evidence_reference", length = 255)
    private String evidenceReference;

    @Column(name = "evidence_hash", length = 64)
    private String evidenceHash;

    @Column(name = "verified_by", length = 255)
    private String verifiedBy;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "justification", columnDefinition = "TEXT")
    private String justification;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (outcome == null) outcome = "NOT_STARTED";
    }
}

