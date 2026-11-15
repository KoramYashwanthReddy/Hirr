package com.hyrrapp.modules.support.triage.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_ticket_duplicate_candidates",
        indexes = {
                @Index(name = "idx_stdc_source_ref", columnList = "source_ticket_reference"),
                @Index(name = "idx_stdc_candidate_ref", columnList = "candidate_ticket_reference"),
                @Index(name = "idx_stdc_company_id", columnList = "company_id"),
                @Index(name = "idx_stdc_status", columnList = "status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketDuplicateCandidateEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "source_ticket_id", nullable = false)
    private Long sourceTicketId;

    @Column(name = "source_ticket_reference", nullable = false, length = 64)
    private String sourceTicketReference;

    @Column(name = "candidate_ticket_id", nullable = false)
    private Long candidateTicketId;

    @Column(name = "candidate_ticket_reference", nullable = false, length = 64)
    private String candidateTicketReference;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "similarity_score", precision = 5, scale = 4, nullable = false)
    private BigDecimal similarityScore;

    @Column(name = "match_type", nullable = false, length = 32)
    private String matchType; // STRONG_DUPLICATE, POSSIBLE_RELATED, WEAK_MATCH

    @Column(name = "similarity_factors", columnDefinition = "TEXT")
    private String similarityFactors; // JSON factors

    @Column(name = "match_rationale", columnDefinition = "TEXT")
    private String matchRationale;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "DETECTED"; // DETECTED, CONFIRMED_DUPLICATE, NOT_DUPLICATE, DISMISSED

    @Column(name = "reviewed_by_user_id", length = 64)
    private String reviewedByUserId;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "review_notes", columnDefinition = "TEXT")
    private String reviewNotes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

