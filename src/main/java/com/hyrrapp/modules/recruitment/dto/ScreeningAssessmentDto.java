package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.ScreeningAssessmentStatus;
import com.hyrrapp.modules.recruitment.enums.ScreeningRecommendation;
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
public class ScreeningAssessmentDto {

    private Long id;
    private Long applicationId;
    private Long jobId;
    private Long companyId;
    private Long reviewerId;
    private String reviewerName;
    private String reviewerEmail;
    private Integer criteriaVersion;
    private ScreeningAssessmentStatus status;
    private BigDecimal totalScore;
    private BigDecimal percentageScore;
    private Integer passedCriteriaCount;
    private Integer failedCriteriaCount;
    private Boolean isQualified;
    private Boolean passedRequiredCriteria;
    private ScreeningRecommendation recommendation;
    private String summaryNotes;
    private Boolean isSecondReviewRequested;
    private Boolean requestSecondReview;
    private Long secondReviewerId;
    private LocalDateTime submittedAt;

    public BigDecimal getPercentageScore() {
        return percentageScore != null ? percentageScore : totalScore;
    }

    public Boolean getPassedRequiredCriteria() {
        return passedRequiredCriteria != null ? passedRequiredCriteria : isQualified;
    }

    public Boolean getRequestSecondReview() {
        return requestSecondReview != null ? requestSecondReview : isSecondReviewRequested;
    }

    @Builder.Default
    private List<ScreeningAssessmentItemDto> items = new ArrayList<>();

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
