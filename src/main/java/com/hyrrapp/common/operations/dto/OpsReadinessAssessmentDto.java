package com.hyrrapp.common.operations.dto;

import com.hyrrapp.common.operations.entity.OpsReadinessAssessmentEntity;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsReadinessAssessmentDto {
    private String assessmentId;
    private String title;
    private String releaseVersion;
    private String environment;
    private String lifecycleStatus;
    private BigDecimal readinessScore;
    private int totalItems;
    private int passedItems;
    private int failedItems;
    private int blockingFailures;
    private int pendingReviews;
    private String assessedBy;
    private String approvedBy;
    private Instant approvedAt;
    private String notes;
    private Instant createdAt;
    private Instant updatedAt;
    private List<OpsReadinessItemResultDto> results;

    public static OpsReadinessAssessmentDto fromEntity(OpsReadinessAssessmentEntity entity) {
        if (entity == null) return null;
        List<OpsReadinessItemResultDto> resultDtos = entity.getResults() != null
                ? entity.getResults().stream().map(OpsReadinessItemResultDto::fromEntity).toList()
                : Collections.emptyList();

        return OpsReadinessAssessmentDto.builder()
                .assessmentId(entity.getAssessmentId())
                .title(entity.getTitle())
                .releaseVersion(entity.getReleaseVersion())
                .environment(entity.getEnvironment())
                .lifecycleStatus(entity.getLifecycleStatus())
                .readinessScore(entity.getReadinessScore())
                .totalItems(entity.getTotalItems())
                .passedItems(entity.getPassedItems())
                .failedItems(entity.getFailedItems())
                .blockingFailures(entity.getBlockingFailures())
                .pendingReviews(entity.getPendingReviews())
                .assessedBy(entity.getAssessedBy())
                .approvedBy(entity.getApprovedBy())
                .approvedAt(entity.getApprovedAt())
                .notes(entity.getNotes())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .results(resultDtos)
                .build();
    }
}

