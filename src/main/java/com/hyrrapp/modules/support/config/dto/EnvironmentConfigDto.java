package com.hyrrapp.modules.support.config.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnvironmentConfigDto {
    private String name;
    private String label;
    private String description;
    private String activeProfile;
    private boolean redisEnabled;
    private String ddlAuto;
    private String secretSource;
    private String corsAllowedOrigins;
}

