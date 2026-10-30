package com.hyrrapp.modules.evaluation.dto;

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
public class RoundEvaluationSummaryDto {
    private Long interviewId;
    private String roundName;
    private InterviewRoundType roundType;
    private String interviewerName;
    private String interviewerEmail;
    private LocalDateTime scheduledAt;
    private String status; // "COMPLETED", "SCHEDULED", "CANCELLED", "PENDING_FEEDBACK"
    private BigDecimal roundScore;
    private String roundRecommendation;
    private Boolean isCompleted;
    private Boolean isOverdue;
}

