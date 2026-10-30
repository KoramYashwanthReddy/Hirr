package com.hyrrapp.modules.evaluation.dto;

import com.hyrrapp.modules.evaluation.entity.EvaluationStatus;
import com.hyrrapp.modules.interview.entity.EvaluationRecommendation;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StructuredEvaluationResponse {
    private Long id;
    private Long interviewId;
    private Long interviewerId;
    private String interviewerName;
    private String interviewerEmail;

    private Long scorecardId;
    private String scorecardTitle;
    private Integer scorecardVersion;

    private EvaluationStatus status;
    private Boolean isLocked;

    private Integer technicalScore;
    private Integer communicationScore;
    private Integer problemSolvingScore;
    private Integer systemDesignScore;
    private BigDecimal overallScore;

    private EvaluationRecommendation recommendation;
    private String feedback;
    private String strengths;
    private String weaknessesOrConcerns;
    private Boolean isConfidential;

    private List<EvaluationCriterionResponseDto> criterionResponses;

    private Long version;
    private LocalDateTime submittedAt;
    private LocalDateTime updatedAt;
    private LocalDateTime reopenedAt;
    private String reopenReason;
}

