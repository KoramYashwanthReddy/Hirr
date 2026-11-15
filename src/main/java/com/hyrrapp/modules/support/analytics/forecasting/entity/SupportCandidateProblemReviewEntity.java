package com.hyrrapp.modules.support.analytics.forecasting.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_candidate_problem_reviews")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportCandidateProblemReviewEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "candidate_key", nullable = false, length = 128)
    private String candidateKey;

    @Column(name = "company_id", nullable = false, length = 64)
    @Builder.Default
    private String companyId = "GLOBAL";

    @Column(name = "action", nullable = false, length = 32)
    private String action; // CONFIRMED, REJECTED

    @Column(name = "reviewed_by_id", nullable = false)
    private Long reviewedById;

    @Column(name = "reviewed_by_email", nullable = false, length = 128)
    private String reviewedByEmail;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();
}

