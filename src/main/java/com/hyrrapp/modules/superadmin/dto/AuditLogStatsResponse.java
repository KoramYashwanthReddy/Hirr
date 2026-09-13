package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditLogStatsResponse {
    private long totalLogs;
    private long securityEvents;
    private long adminActions;
    private long criticalEvents;
}
