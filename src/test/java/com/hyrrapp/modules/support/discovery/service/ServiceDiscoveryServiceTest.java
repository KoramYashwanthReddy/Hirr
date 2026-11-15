package com.hyrrapp.modules.support.discovery.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.discovery.dto.*;
import com.hyrrapp.modules.support.discovery.service.impl.ServiceDiscoveryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ServiceDiscoveryServiceTest {

    private ServiceDiscoveryServiceImpl service;
    private InternalServiceEndpointResolver endpointResolver;

    @BeforeEach
    void setUp() {
        endpointResolver = new InternalServiceEndpointResolver();
        service = new ServiceDiscoveryServiceImpl(new DefaultResourceLoader(), new ObjectMapper(), endpointResolver);
        service.init();
    }

    @Test
    void testGetSummary() {
        ServiceDiscoverySummaryDto summary = service.getSummary();
        assertNotNull(summary);
        assertEquals("DIRECT_CONFIG_AND_IN_PROCESS", summary.getSelectedStrategy());
        assertTrue(summary.getTotalServices() >= 8);
        assertTrue(summary.getInProcessServices() >= 5);
        assertTrue(summary.getDirectConfigServices() >= 2);
        assertTrue(summary.getTotalRelationships() >= 5);
        assertEquals(3000, summary.getDefaultConnectTimeoutMs());
        assertEquals(5000, summary.getDefaultReadTimeoutMs());
        assertTrue(summary.isDiscoveryHealthy());
    }

    @Test
    void testGetAllServicesAndFindById() {
        List<ServiceDiscoveryNodeDto> services = service.getAllServices();
        assertFalse(services.isEmpty());

        Optional<ServiceDiscoveryNodeDto> authService = service.getServiceById("SVC-AUTH-IDENTITY");
        assertTrue(authService.isPresent());
        assertEquals("IN_PROCESS_INTERFACE", authService.get().getDiscoveryStrategy());
        assertEquals("in-process", authService.get().getEndpointAddress());

        Optional<ServiceDiscoveryNodeDto> notFound = service.getServiceById("UNKNOWN_SERVICE");
        assertTrue(notFound.isEmpty());
    }

    @Test
    void testEndpointResolutionSafety() {
        Optional<String> authEndpoint = service.resolveEndpoint("SVC-AUTH-IDENTITY");
        assertTrue(authEndpoint.isPresent());
        assertEquals("in-process", authEndpoint.get());

        Optional<String> tnsEndpoint = service.resolveEndpoint("SVC-TRUST-SAFETY");
        assertTrue(tnsEndpoint.isPresent());
        assertTrue(endpointResolver.isValidUrl(tnsEndpoint.get()));

        // Crucial security test: unknown service IDs MUST fail to prevent SSRF
        Optional<String> unknownEndpoint = service.resolveEndpoint("EVIL-ATTACKER-SERVICE");
        assertTrue(unknownEndpoint.isEmpty());
    }

    @Test
    void testGetDiagnostics() {
        List<CommunicationDiagnosticDto> diagnostics = service.getDiagnostics();
        assertFalse(diagnostics.isEmpty());

        for (CommunicationDiagnosticDto diag : diagnostics) {
            assertTrue(diag.isReachable());
            assertEquals("AUTHENTICATED", diag.getAuthStatus());
            assertNotNull(diag.getLastVerifiedAt());
        }
    }

    @Test
    void testValidateDiscoveryGovernanceBaseline() {
        DiscoveryValidationReportDto report = service.validateDiscoveryGovernance();
        assertNotNull(report);
        assertTrue(report.isValid(), "Canonical service discovery inventory must be valid: " + report.getIssues());
        assertEquals(0, report.getUnknownServicesCount());
        assertEquals(0, report.getUnauthenticatedRelationshipsCount());
        assertEquals(0, report.getInvalidTimeoutCount());
        assertEquals(0, report.getArbitraryUrlVulnerabilitiesCount());
    }
}

