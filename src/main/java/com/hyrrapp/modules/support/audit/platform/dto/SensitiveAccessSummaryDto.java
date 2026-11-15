package com.hyrrapp.modules.support.audit.platform.dto;

import lombok.*;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SensitiveAccessSummaryDto {

    private String companyScope;
    private long totalAuditEvents;
    private long sensitiveAccessEvents;
    private long deniedAccessAttempts;
    private long dataExportEvents;
    private long activeSuspiciousAlerts;
    private Map<String, Long> eventsByCategory;
    private Map<String, Long> eventsByOutcome;
    private List<Map<String, Object>> topSensitiveTargets;
    private List<Map<String, Object>> topActors;
}

