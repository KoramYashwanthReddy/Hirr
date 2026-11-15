package com.hyrrapp.modules.support.deployment.service;

import com.hyrrapp.modules.support.deployment.dto.*;
import com.hyrrapp.modules.support.deployment.service.impl.DeploymentBaselineServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DeploymentBaselineServiceTest {

    private DeploymentBaselineServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new DeploymentBaselineServiceImpl();
        service.init();
    }

    @Test
    @DisplayName("Should load deployment summary with modular monolith baseline and safeguards")
    void testGetSummary() {
        DeploymentSummaryDto summary = service.getSummary();
        assertNotNull(summary);
        assertEquals("CONTAINERIZED_MODULAR_MONOLITH_WITH_DOCKER_COMPOSE", summary.getSelectedStrategy());
        assertEquals(2, summary.getTotalDeployableUnits());
        assertEquals(2, summary.getContainerizedUnits());
        assertEquals(2, summary.getTotalBackingServices());
        assertEquals(4, summary.getConfiguredEnvironments());
        assertTrue(summary.isMultiStageBuildEnabled());
        assertTrue(summary.isNonRootExecutionEnforced());
        assertTrue(summary.isGracefulShutdownEnabled());
        assertFalse(summary.getSecuritySafeguards().isEmpty());
    }

    @Test
    @DisplayName("Should retrieve deployable units and find backend unit by ID")
    void testGetAllDeployableUnitsAndFindById() {
        List<DeployableUnitDto> units = service.getAllDeployableUnits();
        assertEquals(2, units.size());

        Optional<DeployableUnitDto> backendOpt = service.getDeployableUnitById("UNIT-HYRRAPP-CORE");
        assertTrue(backendOpt.isPresent());
        DeployableUnitDto backend = backendOpt.get();
        assertEquals("HirrApp Core Monolith & Support Platform", backend.getName());
        assertEquals(8080, backend.getExposedPort());
        assertTrue(backend.isContainerized());
        assertEquals("10001:10001 (hyrrapp)", backend.getNonRootUser());
        assertEquals("/actuator/health/readiness", backend.getHealthCheckReadiness());
        assertTrue(backend.getRequiredBackingServices().contains("postgres"));
        assertTrue(backend.getRequiredBackingServices().contains("redis"));
    }

    @Test
    @DisplayName("Should retrieve backing infrastructure dependencies (PostgreSQL and Redis)")
    void testGetInfrastructureDependencies() {
        List<InfrastructureDependencyDto> infra = service.getInfrastructureDependencies();
        assertEquals(2, infra.size());

        Optional<InfrastructureDependencyDto> pg = infra.stream()
                .filter(i -> "postgres".equals(i.getServiceIdentifier()))
                .findFirst();
        assertTrue(pg.isPresent());
        assertEquals(5432, pg.get().getDefaultPort());

        Optional<InfrastructureDependencyDto> redis = infra.stream()
                .filter(i -> "redis".equals(i.getServiceIdentifier()))
                .findFirst();
        assertTrue(redis.isPresent());
        assertEquals(6379, redis.get().getDefaultPort());
    }

    @Test
    @DisplayName("Should retrieve configured environments for comparison")
    void testGetEnvironments() {
        List<EnvironmentComparisonDto> envs = service.getEnvironments();
        assertEquals(4, envs.size());

        Optional<EnvironmentComparisonDto> prod = envs.stream()
                .filter(e -> "production".equals(e.getEnvironmentName()))
                .findFirst();
        assertTrue(prod.isPresent());
        assertEquals("prod", prod.get().getSpringProfile());
        assertTrue(prod.get().isRedisEnabled());
        assertEquals("validate", prod.get().getDdlAuto());
    }

    @Test
    @DisplayName("Should validate deployment configuration and assert invariants")
    void testValidateDeploymentConfiguration() {
        DeploymentValidationReportDto report = service.validateDeploymentConfiguration();
        assertNotNull(report);
        assertTrue(report.isValid());
        assertEquals(0, report.getErrorCount());
        assertTrue(report.getTotalChecks() >= 5);
        assertFalse(report.getVerifiedInvariants().isEmpty());
        assertTrue(report.getVerifiedInvariants().stream().anyMatch(inv -> inv.contains("Non-root user")));
    }
}

