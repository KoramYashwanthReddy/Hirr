package com.hyrrapp.modules.support.trustsafety.appeals.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_reviewer_conflict_declarations", indexes = {
        @Index(name = "idx_tsrcd_appeal_id", columnList = "appeal_id"),
        @Index(name = "idx_tsrcd_reviewer_id", columnList = "reviewer_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyReviewerConflictDeclarationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "appeal_id", nullable = false)
    private Long appealId;

    @Column(name = "appeal_reference", nullable = false, length = 64)
    private String appealReference;

    @Column(name = "reviewer_id", nullable = false, length = 64)
    private String reviewerId;

    @Column(name = "reviewer_name", nullable = false, length = 255)
    private String reviewerName;

    @Column(name = "conflict_category", nullable = false, length = 64)
    private String conflictCategory; // PRIOR_INVOLVEMENT, PERSONAL_RELATIONSHIP, ORGANIZATIONAL_AFFILIATION, PREVIOUS_DECISION_MAKER, OTHER

    @Column(name = "conflict_description", nullable = false, columnDefinition = "TEXT")
    private String conflictDescription;

    @Column(name = "reassignment_action", nullable = false, length = 64)
    @Builder.Default
    private String reassignmentAction = "UNASSIGNED";

    @Column(name = "reassigned_to_id", length = 64)
    private String reassignedToId;

    @Column(name = "declared_at", nullable = false)
    @Builder.Default
    private LocalDateTime declaredAt = LocalDateTime.now();
}

