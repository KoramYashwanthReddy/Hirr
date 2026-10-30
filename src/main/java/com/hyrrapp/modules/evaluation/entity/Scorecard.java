package com.hyrrapp.modules.evaluation.entity;

import com.hyrrapp.modules.interview.enums.InterviewRoundType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "scorecards",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_scorecard_company_title_version", columnNames = {"company_id", "title", "version"})
        },
        indexes = {
                @Index(name = "idx_scorecards_company_id", columnList = "company_id"),
                @Index(name = "idx_scorecards_round_type", columnList = "round_type"),
                @Index(name = "idx_scorecards_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Scorecard {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "round_type", nullable = false, length = 50)
    private InterviewRoundType roundType;

    @Column(name = "version", nullable = false)
    @Builder.Default
    private Integer version = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private ScorecardStatus status = ScorecardStatus.DRAFT;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "is_custom", nullable = false)
    @Builder.Default
    private Boolean isCustom = false;

    @OneToMany(mappedBy = "scorecard", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sequenceOrder ASC")
    @Builder.Default
    private List<ScorecardCriterion> criteria = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.version == null) {
            this.version = 1;
        }
        if (this.status == null) {
            this.status = ScorecardStatus.DRAFT;
        }
        if (this.isCustom == null) {
            this.isCustom = false;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public void addCriterion(ScorecardCriterion criterion) {
        criteria.add(criterion);
        criterion.setScorecard(this);
    }

    public void removeCriterion(ScorecardCriterion criterion) {
        criteria.remove(criterion);
        criterion.setScorecard(null);
    }
}

