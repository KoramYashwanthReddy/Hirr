package com.hyrrapp.modules.support.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateAiProviderConfigRequest {
    private String modelIdentifier;
    private String endpointUrl;
    private Boolean isEnabled;
    private Boolean isPrimary;
    private Integer timeoutMs;
    private Integer maxInputTokens;
    private Integer maxOutputTokens;
    private BigDecimal temperature;
    private Integer maxConcurrentRequests;
}

