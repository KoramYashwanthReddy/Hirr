package com.hyrrapp.search.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persistent snapshot of a saved candidate search result comparison (Module 70).
 * <p>
 * Stores references and evaluation metadata for a cohort of candidates compared
 * against a common job requisition. Strictly tenant-isolated.
 */
@Entity
@Table(name = "search_saved_candidate_comparisons")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SavedCandidateComparison {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "comparison_id", nullable = false, unique = true, length = 64)
    private String comparisonId;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "job_title", length = 255)
    private String jobTitle;

    @Column(name = "candidate_ids_json", nullable = false, columnDefinition = "TEXT")
    private String candidateIdsJson;

    @Column(name = "candidate_count", nullable = false)
    private Integer candidateCount;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "owner_user_id", nullable = false)
    private Long ownerUserId;

    @Column(name = "evaluation_summary_json", columnDefinition = "TEXT")
    private String evaluationSummaryJson;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "last_viewed_at")
    private LocalDateTime lastViewedAt;
}

