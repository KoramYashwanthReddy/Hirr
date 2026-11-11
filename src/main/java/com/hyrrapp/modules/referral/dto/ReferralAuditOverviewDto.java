package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Overview telemetry and architecture guarantees for Module 07: Referral Audit Logging & Administrative Action History.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralAuditOverviewDto {

    private String moduleId;
    private String moduleName;
    private String status;
    private int totalEventTypes;
    private int totalCategories;
    private long totalRecordedEventsInScope;
    private Map<String, Long> categoryCounts;
    private Map<String, Long> outcomeCounts;
    private boolean appendOnlyImmutabilityEnforced;
    private boolean databaseTriggerImmutabilityActive;
    private boolean sensitiveFieldRedactionActive;
    private boolean transactionalIntegrityGuaranteed;
    private List<String> excludedSensitiveFields;
    private List<String> auditIntegrityGuarantees;
    private LocalDateTime evaluatedAt;
}

