package com.hyrrapp.modules.superadmin.dto.systemhealth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemHealthOverviewDto {
    private String uptimePercentage;
    private String avgResponseTime;
    private String totalRequests24h;
    private String errorRate;
    private String activeServicesCount;
    
    private int cpuUsagePct;
    private int memoryUsagePct;
    private int diskUsagePct;
    private int networkIoPct;
    
    private List<SystemHealthServiceDto> services;
    private List<SystemHealthIncidentDto> incidents;
    private List<InfraNodeDto> infraNodes;
    private List<DbInstanceDto> dbInstances;
    private List<WorkerQueueDto> workerQueues;
    private List<WorkerDlqDto> workerDlq;
    private List<ThirdPartyProviderDto> thirdPartyProviders;
    private List<AlertRuleDto> alertRules;
    
    private String lastUpdated;
}
