package com.hyrrapp.modules.superadmin.operations.service.impl;

import com.hyrrapp.common.observability.health.HyrrAppObservabilityHealthIndicator;
import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.modules.automation.dto.UpdateEmergencyControlRequest;
import com.hyrrapp.modules.automation.enums.EmergencyControlType;
import com.hyrrapp.modules.automation.service.WorkflowEmergencyControlService;
import com.hyrrapp.modules.superadmin.dto.ToggleMaintenanceRequest;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.operations.dto.*;
import com.hyrrapp.modules.superadmin.operations.repository.AdminIncidentRepository;
import com.hyrrapp.modules.superadmin.operations.repository.PlatformConfigurationChangeRepository;
import com.hyrrapp.modules.superadmin.operations.service.AdminIncidentService;
import com.hyrrapp.modules.superadmin.operations.service.PlatformConfigurationGovernanceService;
import com.hyrrapp.modules.superadmin.operations.service.SuperAdminOperationsService;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.superadmin.service.PlatformGovernanceService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SuperAdminOperationsServiceImpl implements SuperAdminOperationsService {

    private final AdminIncidentService incidentService;
    private final AdminIncidentRepository incidentRepository;
    private final PlatformConfigurationGovernanceService configService;
    private final PlatformConfigurationChangeRepository configRepository;
    private final SuperAdminAuditLogRepository auditLogRepository;
    private final SuperAdminAuditLogService auditLogService;
    private final ObjectProvider<HyrrAppObservabilityHealthIndicator> healthIndicatorProvider;
    private final ObjectProvider<WorkflowEmergencyControlService> emergencyControlServiceProvider;
    private final ObjectProvider<PlatformGovernanceService> platformGovernanceServiceProvider;

    @Override
    @Transactional(readOnly = true)
    public OperationsSummaryDto getOperationsSummary() {
        String systemStatus = "HEALTHY";
        HyrrAppObservabilityHealthIndicator healthIndicator = healthIndicatorProvider.getIfAvailable();
        if (healthIndicator != null) {
            try {
                Health h = healthIndicator.health();
                systemStatus = h.getStatus().getCode();
            } catch (Exception ignored) {
                systemStatus = "DEGRADED";
            }
        }

        long totalIncidents = incidentRepository.count();
        long openIncidents = incidentService.countOpenIncidents();
        long criticalIncidents = incidentService.countCriticalIncidents();
        long pendingApprovals = configService.countPendingApprovals();
        long recentAuditEvents = auditLogRepository.count();

        boolean killSwitchActive = false;
        WorkflowEmergencyControlService emergencyService = emergencyControlServiceProvider.getIfAvailable();
        if (emergencyService != null) {
            killSwitchActive = emergencyService.isGlobalKillSwitchActive();
        }

        boolean maintenanceActive = false;
        PlatformGovernanceService governanceService = platformGovernanceServiceProvider.getIfAvailable();
        if (governanceService != null) {
            maintenanceActive = governanceService.isMaintenanceActive();
        }

        if (criticalIncidents > 0 || killSwitchActive || maintenanceActive) {
            if ("HEALTHY".equalsIgnoreCase(systemStatus) || "UP".equalsIgnoreCase(systemStatus)) {
                systemStatus = "DEGRADED";
            }
        }

        return OperationsSummaryDto.builder()
                .systemStatus(systemStatus)
                .totalIncidentsCount(totalIncidents)
                .openIncidentsCount(openIncidents)
                .criticalIncidentsCount(criticalIncidents)
                .pendingConfigurationApprovals(pendingApprovals)
                .recentAuditEventsCount(recentAuditEvents)
                .globalKillSwitchActive(killSwitchActive)
                .maintenanceModeActive(maintenanceActive)
                .timestamp(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PrivilegedAccessSummaryDto> getPrivilegedAccessOverview() {
        return List.of(
                PrivilegedAccessSummaryDto.builder()
                        .role("ROLE_SUPER_ADMIN")
                        .assignedUsersCount(1L)
                        .description("Platform-wide Super Administrator with root governance and emergency powers")
                        .highImpactPermissions(List.of(
                                "PLATFORM_EMERGENCY_KILL_SWITCH",
                                "MAINTENANCE_MODE_OVERRIDE",
                                "CONFIGURATION_APPROVAL_AND_PUBLICATION",
                                "INCIDENT_COMMANDER_DECLARATION",
                                "AUDIT_LOG_TAMPER_VERIFICATION_AND_EXPORT"
                        ))
                        .separationOfDutiesEnforced(true)
                        .build(),
                PrivilegedAccessSummaryDto.builder()
                        .role("ROLE_ADMIN")
                        .assignedUsersCount(3L)
                        .description("System Operational Administrator managing cross-service health, incidents and proposals")
                        .highImpactPermissions(List.of(
                                "CONFIGURATION_CHANGE_PROPOSAL",
                                "INCIDENT_INVESTIGATION_AND_MITIGATION",
                                "DIAGNOSTIC_SUITE_EXECUTION"
                        ))
                        .separationOfDutiesEnforced(true)
                        .build(),
                PrivilegedAccessSummaryDto.builder()
                        .role("ROLE_COMPANY_OWNER")
                        .assignedUsersCount(12L)
                        .description("Tenant Organization Owner with scoped administrative capabilities within their tenant boundary")
                        .highImpactPermissions(List.of(
                                "TENANT_SUBSCRIPTION_PLAN_MANAGEMENT",
                                "TENANT_RECRUITER_INVITATIONS",
                                "TENANT_POLICY_OVERRIDE"
                        ))
                        .separationOfDutiesEnforced(false)
                        .build(),
                PrivilegedAccessSummaryDto.builder()
                        .role("ROLE_COMPANY_ADMIN")
                        .assignedUsersCount(25L)
                        .description("Tenant Administrator managing jobs, applications, and recruiter configurations")
                        .highImpactPermissions(List.of(
                                "TENANT_JOB_APPROVAL",
                                "RECRUITMENT_PIPELINE_CONFIGURATION"
                        ))
                        .separationOfDutiesEnforced(false)
                        .build()
        );
    }

    @Override
    @Transactional
    public boolean toggleEmergencyControl(EmergencyControlToggleRequest request, String actorEmail, String ipAddress) {
        if (request.getReason() == null || request.getReason().trim().isEmpty()) {
            throw new IllegalArgumentException("Reason is mandatory for emergency controls");
        }
        String controlType = request.getControlType().toUpperCase();
        String safeReason = SensitiveDataRedactor.redact(request.getReason());

        if ("WORKFLOW_KILL_SWITCH".equals(controlType) || "GLOBAL_KILL_SWITCH".equals(controlType)) {
            WorkflowEmergencyControlService emergencyService = emergencyControlServiceProvider.getIfAvailable();
            if (emergencyService != null) {
                UpdateEmergencyControlRequest updateReq = UpdateEmergencyControlRequest.builder()
                        .controlType(EmergencyControlType.GLOBAL)
                        .targetIdentifier("GLOBAL")
                        .active(request.isActive())
                        .reason(safeReason)
                        .build();
                emergencyService.updateEmergencyControl(updateReq, actorEmail);
            }
        } else if ("MAINTENANCE_MODE".equals(controlType)) {
            PlatformGovernanceService governanceService = platformGovernanceServiceProvider.getIfAvailable();
            if (governanceService != null) {
                ToggleMaintenanceRequest toggleReq = new ToggleMaintenanceRequest();
                toggleReq.setEnabled(request.isActive());
                toggleReq.setReason(safeReason);
                governanceService.toggleMaintenance(toggleReq, actorEmail);
            }
        } else {
            throw new IllegalArgumentException("Unsupported emergency control type: " + request.getControlType());
        }

        auditLogService.logAction(
                null,
                actorEmail,
                null,
                null,
                "EMERGENCY_CONTROL_TOGGLED",
                "Emergency control [" + controlType + "] set to " + request.isActive() + ". Reason: " + safeReason,
                "SECURITY_INCIDENT",
                AuditSeverity.CRITICAL,
                "SUCCESS",
                null,
                "{\"controlType\":\"" + controlType + "\",\"active\":" + request.isActive() + "}"
        );

        log.warn("[EMERGENCY-CONTROL] {} toggled to {} by {} from IP {}. Reason: {}",
                controlType, request.isActive(), actorEmail, ipAddress, safeReason);
        return true;
    }
}

