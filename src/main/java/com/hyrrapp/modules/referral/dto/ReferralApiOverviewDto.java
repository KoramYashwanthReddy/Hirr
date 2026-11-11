package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Aggregated overview of the HirrApp Referral API Architecture & Standardized Error Handling framework (Module 04).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralApiOverviewDto {

    private String architectureStatus;
    private int totalEndpoints;
    private int totalErrorCodes;
    private List<String> supportedVersions;
    private String correlationHeader;
    private String altCorrelationHeader;
    private String traceparentHeader;
    private String responseWrapperPattern;
    private String errorContractPattern;
    private boolean correlationTracingActive;
    private boolean centralizedExceptionHandlingActive;
    private LocalDateTime auditTimestamp;
}

