package com.hyrrapp.modules.support.quality.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "sq_review_disputes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QualityReviewDisputeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dispute_id", nullable = false, unique = true, length = 64)
    private String disputeId;

    @Column(name = "review_id", nullable = false, length = 64)
    private String reviewId;

    @Column(name = "disputing_agent_id", nullable = false)
    private Long disputingAgentId;

    @Column(name = "disputing_agent_name", length = 128)
    private String disputingAgentName;

    @Column(name = "dispute_reason", nullable = false, columnDefinition = "TEXT")
    private String disputeReason;

    @Column(name = "supporting_evidence", columnDefinition = "TEXT")
    private String supportingEvidence;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "SUBMITTED"; // SUBMITTED, UNDER_ADJUDICATION, UPHELD, OVERTURNED, REVISED, CANCELLED

    @Column(name = "adjudicator_id")
    private Long adjudicatorId;

    @Column(name = "adjudicator_name", length = 128)
    private String adjudicatorName;

    @Column(name = "adjudication_outcome", length = 64)
    private String adjudicationOutcome; // e.g. UPHELD_ORIGINAL, SCORE_REVISED, REVIEW_OVERTURNED

    @Column(name = "adjudication_notes", columnDefinition = "TEXT")
    private String adjudicationNotes;

    @Column(name = "submitted_at", nullable = false)
    @Builder.Default
    private LocalDateTime submittedAt = LocalDateTime.now();

    @Column(name = "adjudicated_at")
    private LocalDateTime adjudicatedAt;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();
}

