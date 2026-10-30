package com.hyrrapp.modules.evaluation.dto;

import com.hyrrapp.modules.evaluation.entity.EvaluationStatus;
import com.hyrrapp.modules.interview.entity.EvaluationRecommendation;
import com.hyrrapp.modules.interview.enums.InterviewRoundType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruiterFeedbackItemDto {
    private String id; // Format: "fb-" + interviewId or evaluationId
    private Long interviewId;
    private Long evaluationId;
    private Long applicationId;
    private String candidate;
    private String candidateEmail;
    private Long jobId;
    private String jobTitle;
    private String round;
    private InterviewRoundType roundType;
    private Long interviewerId;
    private String interviewer;
    private String interviewerEmail;
    private LocalDateTime scheduledAt;
    private LocalDateTime completed; // When interview took place (date string or ISO)
    private LocalDateTime evaluationDeadlineAt;
    private Boolean isOverdue;
    private Long hoursOverdue;
    private String status; // "Pending", "Submitted", "Reopened"
    private EvaluationStatus evaluationStatus;
    private String rating; // e.g. "4.5 / 5.0"
    private BigDecimal overallScore;
    private String recommendation; // e.g. "Strong Hire", "Hire"
    private EvaluationRecommendation recommendationEnum;
    private LocalDateTime submitted; // submittedAt
    private Boolean isConfidential;
    private Integer reminderSentCount;
    private LocalDateTime lastRemindedAt;
}

