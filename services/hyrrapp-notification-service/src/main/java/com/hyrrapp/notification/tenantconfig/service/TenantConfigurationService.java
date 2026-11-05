package com.hyrrapp.notification.tenantconfig.service;

import com.hyrrapp.notification.tenantconfig.dto.*;

import java.util.List;

public interface TenantConfigurationService {

    EffectiveTenantConfigurationDto resolveEffectiveConfiguration(Long tenantId);

    TenantConfigurationDto getTenantOverrides(Long tenantId);

    TenantConfigurationDto updateTenantConfiguration(
            Long tenantId,
            UpdateTenantConfigurationRequest request,
            String actor,
            String reason,
            String correlationId
    );

    TenantConfigurationPreviewResponse previewConfiguration(
            Long tenantId,
            UpdateTenantConfigurationRequest request
    );

    TenantConfigurationDto resetTenantConfiguration(
            Long tenantId,
            String settingName,
            String actor,
            String reason,
            String correlationId
    );

    List<TenantConfigurationAuditDto> getAuditHistory(Long tenantId);
}

