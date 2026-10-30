package com.hyrrapp.modules.interview.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.evaluation.entity.EvaluationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "interview_evaluations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_interview_eval_interview_interviewer", columnNames = {"interview_id", "interviewer_id"})
        },
        indexes = {
                @Index(name = "idx_interview_eval_interview_id", columnList = "interview_id"),
                @Index(name = "idx_interview_eval_interviewer_id", columnList = "interviewer_id"),
                @Index(name = "idx_interview_eval_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewEvaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interview_id", nullable = false)
    private Interview interview;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interviewer_id", nullable = false)
    private User interviewer;

    @Column(name = "scorecard_id")
    private Long scorecardId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "is_confidential", nullable = false)
    @Builder.Default
    private Boolean isConfidential = false;

    @Column(name = "scorecard_version")
    @Builder.Default
    private Integer scorecardVersion = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 30)
    @Builder.Default
    private EvaluationStatus status = EvaluationStatus.SUBMITTED;

    @Column(name = "is_locked")
    @Builder.Default
    private Boolean isLocked = true;

    @Column(name = "technical_score", nullable = false)
    private Integer technicalScore;

    @Column(name = "communication_score", nullable = false)
    private Integer communicationScore;

    @Column(name = "problem_solving_score", nullable = false)
    private Integer problemSolvingScore;

    @Column(name = "system_design_score")
    private Integer systemDesignScore;

    @Column(name = "overall_score", nullable = false, precision = 3, scale = 1)
    private BigDecimal overallScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "recommendation", nullable = false, length = 30)
    private EvaluationRecommendation recommendation;

    @Column(name = "feedback", length = 2000)
    private String feedback;

    @Column(name = "strengths", length = 2000)
    private String strengths;

    @Column(name = "weaknesses_or_concerns", length = 2000)
    private String weaknessesOrConcerns;

    @Column(name = "criterion_responses_json", columnDefinition = "TEXT")
    private String criterionResponsesJson;

    @Column(name = "reopened_at")
    private LocalDateTime reopenedAt;

    @Column(name = "reopened_by_user_id")
    private Long reopenedByUserId;

    @Column(name = "reopen_reason", length = 1000)
    private String reopenReason;

    @Version
    @Column(name = "version")
    @Builder.Default
    private Long version = 1L;

    @Column(name = "submitted_at", nullable = false)
    private LocalDateTime submittedAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.submittedAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = EvaluationStatus.SUBMITTED;
        }
        if (this.isLocked == null) {
            this.isLocked = true;
        }
        if (this.scorecardVersion == null) {
            this.scorecardVersion = 1;
        }
        if (this.version == null) {
            this.version = 1L;
        }
        if (this.isConfidential == null) {
            this.isConfidential = false;
        }
        if (this.companyId == null && this.interview != null) {
            this.companyId = this.interview.getCompanyId();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
