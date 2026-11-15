package com.hyrrapp.modules.support.trustsafety.misconduct.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MisconductRecommendationResponse {

    private Long id;
    private Long reportId;
    private String reportReference;
    private Long investigationId;
    private String recommendationType;
    private String justification;
    private String targetType;
    private Long targetId;
    private String status;
    private String requestedById;
    private String requestedByName;
    private String reviewedById;
    private String reviewedByName;
    private String reviewNotes;
    private LocalDateTime reviewedAt;
    private String executedById;
    private String executedByName;
    private String executionNotes;
    private LocalDateTime executedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

