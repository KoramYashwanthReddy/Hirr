package com.hyrrapp.notification.delivery.capabilities;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Module 44: Safe, non-delivering diagnostic report for provider configuration and readiness.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProviderDiagnosticsResult {

    private String providerId;
    private boolean healthy;
    private String status;
    private Instant checkedAt;

    @Builder.Default
    private Map<String, Object> details = new LinkedHashMap<>();
}

