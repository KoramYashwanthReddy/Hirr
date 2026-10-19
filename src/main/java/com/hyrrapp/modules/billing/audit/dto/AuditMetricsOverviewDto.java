package com.hyrrapp.modules.billing.audit.dto;

import lombok.*;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditMetricsOverviewDto {

    private long totalAuditEvents;
    private long successEvents;
    private long failureEvents;
    private long deniedEvents;
    private long securityWarnings;
    private Map<String, Long> eventsByCategory;
    private String auditSystemStatus;
    private String tamperResistance;
    private String lastVerificationStatus;
    private String lastVerificationTimestamp;
    private List<BillingAuditLogDto> recentEvents;
}
