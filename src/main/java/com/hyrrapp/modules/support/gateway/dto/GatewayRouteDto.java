package com.hyrrapp.modules.support.gateway.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GatewayRouteDto {
    private String id;
    private String name;
    private String pathPattern;
    private String routeGroup;
    private String targetType;
    private String targetDestination;
    private boolean authRequired;
    private List<String> allowedRoles;
    private List<String> allowedMethods;
    private String rateLimitTier;
    private int rateLimitRps;
    private int timeoutMs;
    private boolean internalOnly;
    private boolean enabled;
    private String description;
}

