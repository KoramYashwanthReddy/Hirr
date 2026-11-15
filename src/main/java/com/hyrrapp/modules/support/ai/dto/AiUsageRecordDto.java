package com.hyrrapp.modules.support.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiUsageRecordDto {
    private String requestId;
    private String operationType;
    private String providerId;
    private String modelIdentifier;
    private String requesterUserId;
    private String companyId;
    private String dataClassification;
    private String privacyPolicyApplied;
    private Boolean redactionPerformed;
    private String executionStatus;
    private Long durationMs;
    private Integer promptTokens;
    private Integer completionTokens;
    private Integer totalTokens;
    private BigDecimal estimatedCostUsd;
    private String errorCategory;
    private String errorMessage;
    private LocalDateTime createdAt;
}

