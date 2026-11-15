package com.hyrrapp.modules.support.quality.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QualityReviewDto {
    private String reviewId;
    private String ticketReference;
    private Long ticketId;
    private Long companyId;
    private String companyName;
    private Long agentId;
    private String agentName;
    private Long reviewerId;
    private String reviewerName;
    private String formId;
    private String formName;
    private Integer formVersion;
    private String status;
    private Double finalScore;
    private Boolean passed;
    private Boolean criticalFailure;
    private String criticalFailureReason;
    private String resolutionAccuracy;
    private String accuracyNotes;
    private String reviewSummary;
    private String reviewerNotes;
    private Long approverId;
    private String approverName;
    private LocalDateTime assignedAt;
    private LocalDateTime startedAt;
    private LocalDateTime submittedAt;
    private LocalDateTime approvedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<QualityCriterionResponseDto> responses;
}

