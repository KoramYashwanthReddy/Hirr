package com.hyrrapp.modules.support.trustsafety.recruitment.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskIndicatorResponse {

    private Long id;
    private Long investigationId;
    private String investigationReference;
    private String indicatorType;
    private String indicatorDescription;
    private String plainLanguageExplanation;
    private String severity;
    private Boolean isSystemGenerated;
    private String originatingRecordRef;
    private LocalDateTime detectionTimestamp;
    private String reviewStatus; // ACTIVE, REVIEWED_RELEVANT, REVIEWED_IRRELEVANT, DISMISSED
    private String reviewedById;
    private String reviewedByName;
    private LocalDateTime reviewedAt;
    private String reviewerAssessment;
    private String dismissalReason;
    private LocalDateTime createdAt;
}

