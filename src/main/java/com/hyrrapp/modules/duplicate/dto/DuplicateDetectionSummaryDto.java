package com.hyrrapp.modules.duplicate.dto;

import com.hyrrapp.modules.duplicate.model.DuplicateConfidence;
import com.hyrrapp.modules.duplicate.model.DuplicateMatchCategory;
import com.hyrrapp.modules.duplicate.model.DuplicateSubjectType;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DuplicateDetectionSummaryDto {

    private DuplicateSubjectType subjectType;
    private Long subjectId;
    private boolean hasDuplicates;
    private DuplicateMatchCategory primaryMatchCategory;
    private DuplicateConfidence confidenceLevel;
    private Double confidenceScore;
    private DuplicateReviewStatus overallClassification;
    private String summary;
    private int totalMatches;
    private int totalFindings;
    private LocalDateTime evaluationTimestamp;
}

