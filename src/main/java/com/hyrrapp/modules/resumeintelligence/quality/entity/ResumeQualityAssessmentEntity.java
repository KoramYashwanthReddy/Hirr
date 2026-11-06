package com.hyrrapp.modules.resumeintelligence.quality.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.resumeintelligence.quality.enums.AssessmentStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.user.entity.UserDocument;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persisted resume quality and completeness assessment result for a specific resume version.
 */
@Entity
@Table(name = "resume_quality_assessments", uniqueConstraints = {
        @UniqueConstraint(name = "uk_resume_quality_version", columnNames = {"resume_version_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeQualityAssessmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resume_version_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private ResumeVersion resumeVersion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private UserDocument document;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User candidate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private AssessmentStatus status;

    @Column(name = "overall_score", nullable = false)
    @Builder.Default
    private int overallScore = 0;

    @Column(name = "rule_set_version", nullable = false, length = 20)
    @Builder.Default
    private String ruleSetVersion = "v1.0";

    @Column(name = "passed_rules_count", nullable = false)
    @Builder.Default
    private int passedRulesCount = 0;

    @Column(name = "failed_rules_count", nullable = false)
    @Builder.Default
    private int failedRulesCount = 0;

    @Column(name = "skipped_rules_count", nullable = false)
    @Builder.Default
    private int skippedRulesCount = 0;

    @Column(name = "total_issues_count", nullable = false)
    @Builder.Default
    private int totalIssuesCount = 0;

    @Column(name = "critical_issues_count", nullable = false)
    @Builder.Default
    private int criticalIssuesCount = 0;

    @Column(name = "error_issues_count", nullable = false)
    @Builder.Default
    private int errorIssuesCount = 0;

    @Column(name = "warning_issues_count", nullable = false)
    @Builder.Default
    private int warningIssuesCount = 0;

    @Column(name = "info_issues_count", nullable = false)
    @Builder.Default
    private int infoIssuesCount = 0;

    @Lob
    @Column(name = "category_results_json", columnDefinition = "TEXT")
    private String categoryResultsJson;

    @Lob
    @Column(name = "issues_json", columnDefinition = "TEXT")
    private String issuesJson;

    @Lob
    @Column(name = "recommendations_json", columnDefinition = "TEXT")
    private String recommendationsJson;

    @Column(name = "duration_ms", nullable = false)
    @Builder.Default
    private long durationMs = 0;

    @Column(name = "calculated_at", nullable = false)
    private LocalDateTime calculatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.calculatedAt == null) {
            this.calculatedAt = LocalDateTime.now();
        }
    }
}

