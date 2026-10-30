package com.hyrrapp.modules.recruitment.calibration.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewerProgressDto {

    private Long interviewerId;
    private String interviewerName;
    private String interviewerEmail;
    private String roundName;
    private String roundType;
    private Long interviewId;
    private String interviewStatus;
    private LocalDateTime scheduledAt;
    private String state; // ReviewerProgressState
    private boolean hasSubmittedEvaluation;
    private BigDecimal overallScore;
    private String recommendation;
    private LocalDateTime submittedAt;
}
