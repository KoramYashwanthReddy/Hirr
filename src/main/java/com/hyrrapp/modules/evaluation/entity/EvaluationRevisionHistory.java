package com.hyrrapp.modules.evaluation.entity;

import com.hyrrapp.modules.interview.entity.EvaluationRecommendation;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "interview_evaluation_history",
        indexes = {
                @Index(name = "idx_eval_history_eval_id", columnList = "evaluation_id"),
                @Index(name = "idx_eval_history_interview_id", columnList = "interview_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvaluationRevisionHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evaluation_id", nullable = false)
    private Long evaluationId;

    @Column(name = "interview_id", nullable = false)
    private Long interviewId;

    @Column(name = "interviewer_id", nullable = false)
    private Long interviewerId;

    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "technical_score")
    private Integer technicalScore;

    @Column(name = "communication_score")
    private Integer communicationScore;

    @Column(name = "problem_solving_score")
    private Integer problemSolvingScore;

    @Column(name = "system_design_score")
    private Integer systemDesignScore;

    @Column(name = "overall_score", precision = 3, scale = 1)
    private BigDecimal overallScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "recommendation", length = 30)
    private EvaluationRecommendation recommendation;

    @Column(name = "feedback", length = 2000)
    private String feedback;

    @Column(name = "strengths", length = 2000)
    private String strengths;

    @Column(name = "weaknesses_or_concerns", length = 2000)
    private String weaknessesOrConcerns;

    @Column(name = "criterion_responses_json", columnDefinition = "TEXT")
    private String criterionResponsesJson;

    @Column(name = "submitted_at", nullable = false)
    private LocalDateTime submittedAt;

    @Column(name = "superseded_at", nullable = false)
    private LocalDateTime supersededAt;

    @Column(name = "superseded_by_user_id")
    private Long supersededByUserId;

    @Column(name = "reopen_reason", length = 1000)
    private String reopenReason;

    @PrePersist
    protected void onCreate() {
        if (this.supersededAt == null) {
            this.supersededAt = LocalDateTime.now();
        }
    }
}

