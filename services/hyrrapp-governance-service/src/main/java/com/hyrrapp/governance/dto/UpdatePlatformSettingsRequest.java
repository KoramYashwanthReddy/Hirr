package com.hyrrapp.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdatePlatformSettingsRequest {
    private String platformName;
    private Boolean maintenanceMode;
    private String maintenanceMessage;
    private String allowedAdminIps;
    private Integer sessionTimeoutMinutes;
    private Integer maxLoginAttempts;
    private Boolean mfaEnforcedForAdmins;
}
