package com.hyrrapp.search.personalization.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Authoritative PostgreSQL persistent entity for user-specific search personalization preferences (Module 71).
 */
@Entity
@Table(name = "user_search_preferences")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserSearchPreferences {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "personalization_enabled", nullable = false)
    @Builder.Default
    private boolean personalizationEnabled = true;

    // =========================================================================
    // Category A: Location Preferences
    // =========================================================================
    @Column(name = "preferred_locations", columnDefinition = "TEXT")
    private String preferredLocations; // JSON string of List<String>

    @Column(name = "remote_only")
    @Builder.Default
    private boolean remoteOnly = false;

    @Column(name = "location_boost_weight")
    @Builder.Default
    private Double locationBoostWeight = 0.25;

    // =========================================================================
    // Category B: Employment Preferences
    // =========================================================================
    @Column(name = "preferred_employment_types", columnDefinition = "TEXT")
    private String preferredEmploymentTypes; // JSON string of List<String>

    @Column(name = "employment_boost_weight")
    @Builder.Default
    private Double employmentBoostWeight = 0.20;

    // =========================================================================
    // Category C: Experience Preferences
    // =========================================================================
    @Column(name = "min_experience_years")
    @Builder.Default
    private Double minExperienceYears = 0.0;

    @Column(name = "max_experience_years")
    @Builder.Default
    private Double maxExperienceYears = 30.0;

    @Column(name = "experience_boost_weight")
    @Builder.Default
    private Double experienceBoostWeight = 0.20;

    // =========================================================================
    // Category D: Skill Preferences
    // =========================================================================
    @Column(name = "preferred_skills", columnDefinition = "TEXT")
    private String preferredSkills; // JSON string of List<String>

    @Column(name = "required_skills", columnDefinition = "TEXT")
    private String requiredSkills; // JSON string of List<String>

    @Column(name = "skill_boost_weight")
    @Builder.Default
    private Double skillBoostWeight = 0.35;

    // =========================================================================
    // Category E: Industry and Department Preferences
    // =========================================================================
    @Column(name = "preferred_industries", columnDefinition = "TEXT")
    private String preferredIndustries; // JSON string of List<String>

    @Column(name = "preferred_departments", columnDefinition = "TEXT")
    private String preferredDepartments; // JSON string of List<String>

    @Column(name = "industry_boost_weight")
    @Builder.Default
    private Double industryBoostWeight = 0.15;

    // =========================================================================
    // Category F: Search Presentation Preferences
    // =========================================================================
    @Column(name = "default_sort", length = 50)
    @Builder.Default
    private String defaultSort = "relevance";

    @Column(name = "default_page_size")
    @Builder.Default
    private Integer defaultPageSize = 20;

    @Column(name = "default_domain", length = 50)
    @Builder.Default
    private String defaultDomain = "JOB";

    @Column(name = "filter_sidebar_default_open")
    @Builder.Default
    private boolean filterSidebarDefaultOpen = true;

    @Column(name = "compact_card_view")
    @Builder.Default
    private boolean compactCardView = false;

    // =========================================================================
    // Audit & Versioning
    // =========================================================================
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version")
    private Long version;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

