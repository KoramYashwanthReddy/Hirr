package com.hyrrapp.modules.billing.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * High-fidelity architecture and reconciliation status for Module 01.
 * Serves the operational and architecture visibility requirements for HirrApp Subscription Platform.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SubscriptionArchitectureStatusDto {

    private String moduleNumber;
    private String moduleName;
    private String moduleStatus;
    private String overallSubsystemHealth;

    private Map<String, String> domainBoundariesHealth;
    private Map<String, Object> securityPosture;
    private Map<String, Object> databaseIntegrity;
    private Map<String, Object> testVerificationSummary;
    private Map<String, Object> roadmapProgress;

    private List<String> knownGapsAndBlockers;
    private LocalDateTime lastVerifiedTimestamp;
    private String documentationReference;
}
