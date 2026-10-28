package com.hyrrapp.modules.recruitment.entity;

import com.hyrrapp.modules.recruitment.enums.ScreeningAssessmentStatus;
import com.hyrrapp.modules.recruitment.enums.ScreeningRecommendation;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "application_screening_assessments",
        indexes = {
                @Index(name = "idx_asa_app_id", columnList = "application_id"),
                @Index(name = "idx_asa_job_id", columnList = "job_id"),
                @Index(name = "idx_asa_company_id", columnList = "company_id"),
                @Index(name = "idx_asa_reviewer_id", columnList = "reviewer_id"),
                @Index(name = "idx_asa_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApplicationScreeningAssessment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "reviewer_id", nullable = false)
    private Long reviewerId;

    @Column(name = "reviewer_name", length = 150)
    private String reviewerName;

    @Column(name = "reviewer_email", length = 150)
    private String reviewerEmail;

    @Column(name = "criteria_version", nullable = false)
    @Builder.Default
    private Integer criteriaVersion = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private ScreeningAssessmentStatus status = ScreeningAssessmentStatus.NOT_STARTED;

    @Column(name = "total_score", precision = 5, scale = 2)
    private BigDecimal totalScore;

    @Column(name = "passed_criteria_count", nullable = false)
    @Builder.Default
    private Integer passedCriteriaCount = 0;

    @Column(name = "failed_criteria_count", nullable = false)
    @Builder.Default
    private Integer failedCriteriaCount = 0;

    @Column(name = "is_qualified", nullable = false)
    @Builder.Default
    private Boolean isQualified = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "recommendation", length = 50)
    private ScreeningRecommendation recommendation;

    @Column(name = "summary_notes", columnDefinition = "TEXT")
    private String summaryNotes;

    @Column(name = "is_second_review_requested", nullable = false)
    @Builder.Default
    private Boolean isSecondReviewRequested = false;

    @Column(name = "second_reviewer_id")
    private Long secondReviewerId;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "assessment", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ApplicationScreeningItemAssessment> itemAssessments = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) this.status = ScreeningAssessmentStatus.NOT_STARTED;
        if (this.passedCriteriaCount == null) this.passedCriteriaCount = 0;
        if (this.failedCriteriaCount == null) this.failedCriteriaCount = 0;
        if (this.isQualified == null) this.isQualified = false;
        if (this.isSecondReviewRequested == null) this.isSecondReviewRequested = false;
        if (this.criteriaVersion == null) this.criteriaVersion = 1;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
