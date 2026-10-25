package com.hyrrapp.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformSettingsResponse {
    private Long id;
    private String platformName;
    private Boolean maintenanceMode;
    private String maintenanceMessage;
    private String allowedAdminIps;
    private Integer sessionTimeoutMinutes;
    private Integer maxLoginAttempts;
    private Boolean mfaEnforcedForAdmins;
    private LocalDateTime updatedAt;
    private String updatedBy;
}
