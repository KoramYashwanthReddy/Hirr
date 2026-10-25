package com.hyrrapp.gateway;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Route definition holding destination target, path pattern, authentication rules,
 * timeout policies, and rate limit tiers for HirrApp API Gateway.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GatewayRouteDefinition {

    private String id;
    private String pathPattern;
    @Builder.Default
    private String target = "local";
    private boolean authRequired;
    @Builder.Default
    private List<String> rolesAllowed = new ArrayList<>();
    @Builder.Default
    private String rateLimitTier = "api";
    private int timeoutMs;
    @Builder.Default
    private boolean enabled = true;
    private boolean internalOnly;
}
