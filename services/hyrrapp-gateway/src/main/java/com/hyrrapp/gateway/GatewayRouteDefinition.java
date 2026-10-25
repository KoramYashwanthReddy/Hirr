package com.hyrrapp.gateway;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GatewayRouteDefinition {

    private String id;
    private String pathPattern;
    private String target;

    @Builder.Default
    private boolean authRequired = true;

    @Builder.Default
    private List<String> rolesAllowed = new ArrayList<>();

    @Builder.Default
    private String rateLimitTier = "default";

    @Builder.Default
    private int timeoutMs = 3000;

    @Builder.Default
    private boolean enabled = true;

    @Builder.Default
    private boolean internalOnly = false;

    @Builder.Default
    private String timeoutProfile = "STANDARD_API";

    private Integer connectTimeoutMs;
    private Integer readTimeoutMs;

    @Builder.Default
    private String bodyLimitProfile = "STANDARD";

    private Long maxBodySizeBytes;
}
