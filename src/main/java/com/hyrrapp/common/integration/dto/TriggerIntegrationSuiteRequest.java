package com.hyrrapp.common.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerIntegrationSuiteRequest {
    private String suiteName;
    private String targetBoundary;
    private Boolean simulateFailure;
    private String environment;
}

