package com.hyrrapp.interview.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "interview_evaluations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_eval_interview_interviewer", columnNames = {"interview_id", "interviewer_id"})
        },
        indexes = {
                @Index(name = "idx_eval_interview_id", columnList = "interview_id"),
                @Index(name = "idx_eval_interviewer_id", columnList = "interviewer_id"),
                @Index(name = "idx_eval_status", columnList = "evaluation_status")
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

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interview_id", nullable = false)
    private Interview interview;

    @Column(name = "interviewer_id", nullable = false)
    private Long interviewerId;

    @Column(name = "interviewer_name", length = 150)
    private String interviewerName;

    @Column(name = "interviewer_email", length = 150)
    private String interviewerEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "evaluation_status", nullable = false, length = 30)
    @Builder.Default
    private EvaluationStatus evaluationStatus = EvaluationStatus.DRAFT;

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

    @Column(name = "feedback", length = 4000)
    private String feedback;

    @Column(name = "strengths", length = 2000)
    private String strengths;

    @Column(name = "areas_of_improvement", length = 2000)
    private String areasOfImprovement;

    @Version
    @Column(name = "version")
    private Long version;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.evaluationStatus == EvaluationStatus.SUBMITTED && this.submittedAt == null) {
            this.submittedAt = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
        if (this.evaluationStatus == EvaluationStatus.SUBMITTED && this.submittedAt == null) {
            this.submittedAt = LocalDateTime.now();
        }
    }
}
