package com.hyrrapp.modules.support.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteAiOperationResponse {
    private String requestId;
    private String operationType;
    private String providerId;
    private String modelIdentifier;
    private String content;
    private String executionStatus; // SUCCESS, FALLBACK, REJECTED_PRIVACY, FAILED_TIMEOUT, FAILED_ERROR
    private Long durationMs;
    private boolean redactionPerformed;
    private String privacyPolicyApplied;
    private Integer promptTokens;
    private Integer completionTokens;
    private Integer totalTokens;
    private BigDecimal estimatedCostUsd;
    private Double confidenceScore;
    private String warningMessage;
    private boolean fallbackUsed;
    private Map<String, Object> metadata;
    private LocalDateTime timestamp;
}

