package com.hyrrapp.common.privacy.dto;

import lombok.Builder;
import lombok.Data;
import java.time.Instant;

@Data
@Builder
public class PrivacyDeletionPlanDto {
    private Long id;
    private String planId;
    private String requestId;
    private String targetSubjectIdentifier;
    private String companyScope;
    private String actionType;
    private Integer affectedTablesCount;
    private Integer affectedRecordsCount;
    private String impactSummaryJson;
    private Boolean hasActiveHold;
    private String status;
    private String executedBy;
    private String executionSummary;
    private Instant createdAt;
    private Instant executedAt;
}

