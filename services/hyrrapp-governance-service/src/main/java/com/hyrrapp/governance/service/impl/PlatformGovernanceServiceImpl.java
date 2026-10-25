package com.hyrrapp.governance.service.impl;

import com.hyrrapp.governance.dto.CreateAuditLogRequest;
import com.hyrrapp.governance.dto.PlatformSettingsResponse;
import com.hyrrapp.governance.dto.SystemHealthResponse;
import com.hyrrapp.governance.dto.UpdatePlatformSettingsRequest;
import com.hyrrapp.governance.model.GovernancePlatformSettings;
import com.hyrrapp.governance.repository.GovernancePlatformSettingsRepository;
import com.hyrrapp.governance.service.AuditLogService;
import com.hyrrapp.governance.service.PlatformGovernanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.management.ManagementFactory;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlatformGovernanceServiceImpl implements PlatformGovernanceService {

    private final GovernancePlatformSettingsRepository platformSettingsRepository;
    private final AuditLogService auditLogService;

    @Override
    @Transactional
    public PlatformSettingsResponse getPlatformSettings() {
        GovernancePlatformSettings settings = platformSettingsRepository.getGlobalSettings()
                .orElseGet(() -> platformSettingsRepository.save(
                        GovernancePlatformSettings.builder()
                                .id(1L)
                                .platformName("HirrApp")
                                .maintenanceMode(false)
                                .maintenanceMessage("HirrApp is operating normally.")
                                .allowedAdminIps("*")
                                .sessionTimeoutMinutes(60)
                                .maxLoginAttempts(5)
                                .mfaEnforcedForAdmins(true)
                                .updatedAt(LocalDateTime.now())
                                .updatedBy("system")
                                .build()
                ));

        return mapToResponse(settings);
    }

    @Override
    @Transactional
    public PlatformSettingsResponse updatePlatformSettings(UpdatePlatformSettingsRequest request, String actor) {
        GovernancePlatformSettings settings = platformSettingsRepository.getGlobalSettings()
                .orElseGet(() -> GovernancePlatformSettings.builder().id(1L).build());

        if (request.getPlatformName() != null) settings.setPlatformName(request.getPlatformName());
        if (request.getMaintenanceMode() != null) settings.setMaintenanceMode(request.getMaintenanceMode());
        if (request.getMaintenanceMessage() != null) settings.setMaintenanceMessage(request.getMaintenanceMessage());
        if (request.getAllowedAdminIps() != null) settings.setAllowedAdminIps(request.getAllowedAdminIps());
        if (request.getSessionTimeoutMinutes() != null) settings.setSessionTimeoutMinutes(request.getSessionTimeoutMinutes());
        if (request.getMaxLoginAttempts() != null) settings.setMaxLoginAttempts(request.getMaxLoginAttempts());
        if (request.getMfaEnforcedForAdmins() != null) settings.setMfaEnforcedForAdmins(request.getMfaEnforcedForAdmins());

        settings.setUpdatedAt(LocalDateTime.now());
        settings.setUpdatedBy(actor != null ? actor : "system");

        GovernancePlatformSettings saved = platformSettingsRepository.save(settings);

        auditLogService.recordAuditLog(CreateAuditLogRequest.builder()
                .actorEmail(actor != null ? actor : "system@hyrrapp.com")
                .actorRole("SUPER_ADMIN")
                .action("PLATFORM_SETTINGS_UPDATE")
                .resourceType("PLATFORM_SETTINGS")
                .resourceId("1")
                .outcome("SUCCESS")
                .severity("CRITICAL")
                .details("Updated platform settings: maintenanceMode=" + saved.getMaintenanceMode())
                .build());

        return mapToResponse(saved);
    }

    @Override
    public SystemHealthResponse getSystemHealth() {
        long uptimeSeconds = ManagementFactory.getRuntimeMXBean().getUptime() / 1000;
        Runtime runtime = Runtime.getRuntime();

        Map<String, Object> memory = new HashMap<>();
        memory.put("totalMemoryBytes", runtime.totalMemory());
        memory.put("freeMemoryBytes", runtime.freeMemory());
        memory.put("maxMemoryBytes", runtime.maxMemory());
        memory.put("usedMemoryBytes", runtime.totalMemory() - runtime.freeMemory());

        Map<String, Object> components = new HashMap<>();
        components.put("database", "UP");
        components.put("auditIntegrityEngine", "UP");
        components.put("featureEvaluationEngine", "UP");

        return SystemHealthResponse.builder()
                .status("UP")
                .version("1.0.0-MODULE-40")
                .uptimeSeconds(uptimeSeconds)
                .timestamp(LocalDateTime.now())
                .components(components)
                .memoryStats(memory)
                .build();
    }

    private PlatformSettingsResponse mapToResponse(GovernancePlatformSettings settings) {
        return PlatformSettingsResponse.builder()
                .id(settings.getId())
                .platformName(settings.getPlatformName())
                .maintenanceMode(settings.getMaintenanceMode())
                .maintenanceMessage(settings.getMaintenanceMessage())
                .allowedAdminIps(settings.getAllowedAdminIps())
                .sessionTimeoutMinutes(settings.getSessionTimeoutMinutes())
                .maxLoginAttempts(settings.getMaxLoginAttempts())
                .mfaEnforcedForAdmins(settings.getMfaEnforcedForAdmins())
                .updatedAt(settings.getUpdatedAt())
                .updatedBy(settings.getUpdatedBy())
                .build();
    }
}
