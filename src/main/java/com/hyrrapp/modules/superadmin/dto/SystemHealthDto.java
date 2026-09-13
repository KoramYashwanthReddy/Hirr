package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemHealthDto {
    private String overallStatus;
    private String statusColor;
    private String uptimePercentage;
    private String avgLatency;
    private int activeWebhooksCount;
    private int totalIntegrationsCount;
    private int operationalIntegrationsCount;
    private String lastChecked;
    private List<SystemComponentHealthDto> components;
}
