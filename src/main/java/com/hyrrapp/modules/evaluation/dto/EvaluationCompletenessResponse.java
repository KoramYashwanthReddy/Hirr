package com.hyrrapp.modules.evaluation.dto;

import com.hyrrapp.modules.evaluation.entity.EvaluationCompletenessStatus;
import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluationCompletenessResponse {
    private Long interviewId;
    private Long companyId;
    private String roundName;
    private EvaluationCompletenessStatus completenessStatus;
    private Boolean isComplete;
    private Integer assignedCount;
    private Integer requiredCount;
    private Integer submittedCount;
    private List<Long> outstandingInterviewerIds;
    private List<String> outstandingInterviewerNames;
}

