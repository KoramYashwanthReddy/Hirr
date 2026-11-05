package com.hyrrapp.notification.tenantconfig.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantConfigurationPreviewResponse {

    private Long tenantId;
    private EffectiveTenantConfigurationDto currentEffective;
    private EffectiveTenantConfigurationDto proposedEffective;
    private List<String> modifiedSettings;
    private List<String> warnings;
}

