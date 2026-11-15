package com.hyrrapp.modules.support.gateway.service;

import com.hyrrapp.modules.support.gateway.dto.*;
import com.hyrrapp.modules.support.gateway.service.impl.GatewayGovernanceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class GatewayGovernanceServiceTest {

    private GatewayGovernanceServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new GatewayGovernanceServiceImpl();
        service.init();
    }

    @Test
    @DisplayName("Should load gateway summary with correct metrics and modular monolith baseline")
    void testGetSummary() {
        GatewaySummaryDto summary = service.getSummary();
        assertNotNull(summary);
        assertEquals("IN_APPLICATION_MODULAR_MONOLITH_GATEWAY", summary.getGatewayModel());
        assertTrue(summary.getTotalRoutes() >= 15);
        assertTrue(summary.getAuthenticatedRoutes() > 0);
        assertTrue(summary.getPublicRoutes() > 0);
        assertTrue(summary.isStripUntrustedHeaders());
        assertTrue(summary.isBlockDirectInternalAccess());
        assertNotNull(summary.getRoutesByGroup());
    }

    @Test
    @DisplayName("Should retrieve all routes and find route by specific ID")
    void testGetAllRoutesAndFindById() {
        List<GatewayRouteDto> routes = service.getAllRoutes();
        assertFalse(routes.isEmpty());

        Optional<GatewayRouteDto> authRoute = service.getRouteById("AUTH-PUBLIC");
        assertTrue(authRoute.isPresent());
        assertEquals("/api/auth/**", authRoute.get().getPathPattern());
        assertEquals("AUTHENTICATION", authRoute.get().getRouteGroup());
        assertFalse(authRoute.get().isAuthRequired());

        Optional<GatewayRouteDto> gatewayRoute = service.getRouteById("SUPPORT-GATEWAY");
        assertTrue(gatewayRoute.isPresent());
        assertEquals("/api/v1/support/gateway/**", gatewayRoute.get().getPathPattern());
        assertTrue(gatewayRoute.get().isAuthRequired());
        assertTrue(gatewayRoute.get().getAllowedRoles().contains("ADMIN"));
    }

    @Test
    @DisplayName("Should filter routes by route group correctly")
    void testGetRoutesByGroup() {
        List<GatewayRouteDto> supportRoutes = service.getRoutesByGroup("SUPPORT_PLATFORM");
        assertFalse(supportRoutes.isEmpty());
        assertTrue(supportRoutes.stream().allMatch(r -> "SUPPORT_PLATFORM".equals(r.getRouteGroup())));

        List<GatewayRouteDto> proxyRoutes = service.getRoutesByGroup("CANDIDATE_MICROSERVICE");
        assertEquals(2, proxyRoutes.size());
        assertTrue(proxyRoutes.stream().allMatch(r -> "REMOTE_REVERSE_PROXY".equals(r.getTargetType())));
    }

    @Test
    @DisplayName("Should retrieve rate limiting and HTTP security policies")
    void testGetPolicies() {
        List<RateLimitingPolicyDto> rateTiers = service.getRateLimitingPolicies();
        assertFalse(rateTiers.isEmpty());
        assertTrue(rateTiers.stream().anyMatch(t -> "AUTH_STRICT".equals(t.getTierName())));
        assertTrue(rateTiers.stream().anyMatch(t -> "STANDARD_API".equals(t.getTierName())));
        assertTrue(rateTiers.stream().anyMatch(t -> "PAYMENT_SECURE".equals(t.getTierName())));

        HttpSecurityPolicyDto httpSec = service.getHttpSecurityPolicy();
        assertNotNull(httpSec);
        assertTrue(httpSec.getStripUntrustedHeaders().contains("X-Forwarded-User"));
        assertTrue(httpSec.getStripUntrustedHeaders().contains("X-Internal-Service-Key"));
        assertTrue(httpSec.getPreservedTraceHeaders().contains("X-Correlation-Id"));
        assertTrue(httpSec.isSsrfProtectionEnabled());
    }

    @Test
    @DisplayName("Should validate gateway governance report and verify security safeguards")
    void testValidateGatewayGovernance() {
        GatewayRouteValidationReportDto report = service.validateGatewayGovernance();
        assertNotNull(report);
        assertTrue(report.isValid());
        assertEquals(0, report.getErrorCount());
        assertTrue(report.getTotalRoutesChecked() >= 15);
        assertFalse(report.getVerifiedSafeguards().isEmpty());
        assertTrue(report.getVerifiedSafeguards().stream().anyMatch(s -> s.contains("SSRF destination filter")));
    }
}

