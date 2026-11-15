package com.hyrrapp.modules.support.deployment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnvironmentComparisonDto {
    private String environmentName;
    private String springProfile;
    private String databaseHost;
    private boolean redisEnabled;
    private String corsAllowedOrigins;
    private String secretManagementStrategy;
    private String ddlAuto;
}

