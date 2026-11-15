package com.hyrrapp.modules.support.ai.provider;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiRawResponse {
    private String requestId;
    private String providerId;
    private String modelIdentifier;
    private String content;
    private boolean isSuccess;
    private String errorCategory;
    private String errorMessage;
    private Long latencyMs;
    private Integer promptTokens;
    private Integer completionTokens;
    private Integer totalTokens;
    private BigDecimal estimatedCostUsd;
    private Double confidenceScore;
    private Map<String, Object> metadata;
}

