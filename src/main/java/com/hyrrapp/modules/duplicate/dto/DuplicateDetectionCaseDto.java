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
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DuplicateDetectionCaseDto {

    private Long id;
    private String detectionReference;
    private Long companyId;
    private DuplicateSubjectType subjectType;
    private Long subjectId;
    private String detectionStatus;
    private DuplicateReviewStatus overallClassification;
    private DuplicateConfidence confidenceLevel;
    private Double confidenceScore;
    private String matchRationale;
    private String evidenceSummary;
    private String summaryOutcome;
    private String algorithmVersion;
    private String normalizationVersion;
    private String correlationId;
    private Integer totalMatchesCount;
    private Integer totalFindingsCount;
    private LocalDateTime createdAt;
    private List<DuplicateMatchDto> matches;
    private List<DuplicateFindingDto> findings;
}

