package com.hyrrapp.modules.recruitment.talentpool.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "saved_candidate_cohorts",
        indexes = {
                @Index(name = "idx_saved_cohorts_company_status", columnList = "company_id, status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SavedCandidateCohort {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "cohort_name", nullable = false, length = 150)
    private String cohortName;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "cohort_type", nullable = false, length = 30)
    @Builder.Default
    private CohortType cohortType = CohortType.DYNAMIC;

    @Column(name = "search_criteria_json", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private String searchCriteriaJson = "{}";

    @Column(name = "pool_id")
    private Long poolId;

    @Enumerated(EnumType.STRING)
    @Column(name = "sharing_scope", nullable = false, length = 30)
    @Builder.Default
    private NoteVisibility sharingScope = NoteVisibility.TEAM;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private TalentPoolStatus status = TalentPoolStatus.ACTIVE;

    @Column(name = "created_by_user_id", nullable = false)
    private Long createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) this.status = TalentPoolStatus.ACTIVE;
        if (this.cohortType == null) this.cohortType = CohortType.DYNAMIC;
        if (this.sharingScope == null) this.sharingScope = NoteVisibility.TEAM;
        if (this.searchCriteriaJson == null || this.searchCriteriaJson.isBlank()) {
            this.searchCriteriaJson = "{}";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

