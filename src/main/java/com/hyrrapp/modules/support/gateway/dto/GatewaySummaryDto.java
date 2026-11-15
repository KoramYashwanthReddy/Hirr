package com.hyrrapp.modules.support.gateway.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GatewaySummaryDto {
    private String gatewayModel;
    private String rationale;
    private String publicApiPrefix;
    private boolean enforceTls;
    private boolean stripUntrustedHeaders;
    private boolean blockDirectInternalAccess;
    private int totalRoutes;
    private int authenticatedRoutes;
    private int publicRoutes;
    private int internalOnlyRoutes;
    private int proxyRoutes;
    private int rateLimitTiersCount;
    private Map<String, Integer> routesByGroup;
}

