package com.hyrrapp.modules.recruitment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recruitment.enums.EvaluationOutcome;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Complete evaluation summary for a candidate application evaluated against job screening criteria.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CandidateScreeningEvaluationResultDto {

    private Long applicationId;
    private Long jobId;
    private Long companyId;
    private Integer criteriaVersion;
    private LocalDateTime evaluatedAt;
    private EvaluationOutcome overallResult;
    private BigDecimal totalScore;
    private BigDecimal passingScore;
    private Boolean isQualified;
    private Integer passedCriteriaCount;
    private Integer failedCriteriaCount;
    private Integer needsReviewCount;
    private Integer incompleteCount;
    private String summary;

    @Builder.Default
    private List<ScreeningItemEvaluationOutcomeDto> itemOutcomes = new ArrayList<>();
}

