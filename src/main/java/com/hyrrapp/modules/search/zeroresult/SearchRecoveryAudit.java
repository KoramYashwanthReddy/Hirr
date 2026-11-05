package com.hyrrapp.modules.search.zeroresult;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Audit log entity for search recovery analysis and user confirmation actions (HUSP Module 78).
 */
@Entity
@Table(name = "search_recovery_audits")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchRecoveryAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "search_domain", nullable = false, length = 32)
    private String searchDomain;

    @Column(name = "original_query", nullable = false, columnDefinition = "TEXT")
    private String originalQuery;

    @Column(name = "result_count", nullable = false)
    private int resultCount;

    @Column(name = "classification", nullable = false, length = 64)
    private String classification;

    @Column(name = "recommendation_count", nullable = false)
    private int recommendationCount;

    @Column(name = "selected_recommendation_id", length = 128)
    private String selectedRecommendationId;

    @Column(name = "selected_category", length = 64)
    private String selectedCategory;

    @Column(name = "applied_query", columnDefinition = "TEXT")
    private String appliedQuery;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "applied_at")
    private LocalDateTime appliedAt;
}

