package com.hyrrapp.modules.support.authorization.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportAuthorizationSummaryDto {
    private int totalPermissions;
    private int totalMappedRoles;
    private int totalRoleMappings;
    private List<String> supportedScopes;
    private int totalAccessDenialsLogged;
    private String cacheStatus;
    private String defaultDecision;
    private String registryVersion;
}

