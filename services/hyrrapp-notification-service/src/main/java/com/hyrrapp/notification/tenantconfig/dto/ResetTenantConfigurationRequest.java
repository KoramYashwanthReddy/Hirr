package com.hyrrapp.notification.tenantconfig.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResetTenantConfigurationRequest {

    /**
     * Optional setting name to reset.
     * If null or blank, all settings for the tenant will be reset to platform defaults.
     */
    private String settingName;

    private String reason;
}

