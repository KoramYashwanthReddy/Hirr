package com.hyrrapp.modules.evaluation.dto;

import com.hyrrapp.modules.evaluation.entity.EvaluationCompletenessStatus;
import com.hyrrapp.modules.interview.entity.EvaluationRecommendation;
import com.hyrrapp.modules.interview.enums.InterviewRoundType;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluationSummaryContract {
    private Long interviewId;
    private Long applicationId;
    private Long companyId;
    private String roundName;
    private InterviewRoundType roundType;

    private EvaluationCompletenessStatus completenessStatus;
    private Boolean isComplete;
    private Integer assignedInterviewerCount;
    private Integer requiredEvaluationCount;
    private Integer submittedEvaluationCount;

    private BigDecimal aggregateScore;
    private EvaluationRecommendation consensusRecommendation;

    private List<StructuredEvaluationResponse> submittedEvaluations;
    private List<String> outstandingInterviewerNames;

    private Boolean isLockedForHiringDecision;
}

