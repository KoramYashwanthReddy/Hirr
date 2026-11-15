package com.hyrrapp.modules.support.gateway.service;

import com.hyrrapp.modules.support.gateway.dto.*;

import java.util.List;
import java.util.Optional;

public interface GatewayGovernanceService {
    GatewaySummaryDto getSummary();
    List<GatewayRouteDto> getAllRoutes();
    Optional<GatewayRouteDto> getRouteById(String id);
    List<GatewayRouteDto> getRoutesByGroup(String group);
    List<RateLimitingPolicyDto> getRateLimitingPolicies();
    HttpSecurityPolicyDto getHttpSecurityPolicy();
    GatewayRouteValidationReportDto validateGatewayGovernance();
}

