package com.hyrrapp.modules.evaluation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewerScorecardDetailDto {
    private Long evaluationId;
    private Long interviewId;
    private String roundName;
    private Long interviewerId;
    private String interviewerName;
    private String interviewerEmail;
    private String interviewerRole;
    private Long scorecardId;
    private String scorecardTitle;
    private Integer scorecardVersion;
    private BigDecimal overallScore;
    private String recommendation;
    private String feedback;
    private String strengths;
    private String weaknessesOrConcerns;
    private Boolean isConfidential;
    private Boolean isMasked; // True if confidential details were masked for current viewer
    private LocalDateTime submittedAt;

    @Builder.Default
    private List<EvaluationCriterionResponseDto> criterionResponses = new ArrayList<>();
}

