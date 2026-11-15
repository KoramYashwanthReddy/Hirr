package com.hyrrapp.modules.support.build.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.build.dto.*;
import com.hyrrapp.modules.support.build.service.impl.ServiceBuildServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ServiceBuildServiceTest {

    private ServiceBuildServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ServiceBuildServiceImpl(new DefaultResourceLoader(), new ObjectMapper());
        service.init();
    }

    @Test
    void testGetSummary() {
        ServiceBuildSummaryDto summary = service.getSummary();
        assertNotNull(summary);
        assertEquals("MODULAR_MONOLITH", summary.getArchitectureBaseline());
        assertEquals("21", summary.getJavaVersion());
        assertTrue(summary.getTotalProjects() >= 10);
        assertTrue(summary.getTotalDependencies() >= 5);
        assertTrue(summary.getTotalBoundaryRules() >= 4);
        assertTrue(summary.isBuildHealthy());
    }

    @Test
    void testGetAllProjectsAndFindById() {
        List<ServiceBuildProjectDto> projects = service.getAllProjects();
        assertFalse(projects.isEmpty());

        Optional<ServiceBuildProjectDto> coreProject = service.getProjectById("PRJ-HYRRAPP-CORE");
        assertTrue(coreProject.isPresent());
        assertEquals("com.hyrrapp.HyrrAppApplication", coreProject.get().getEntryPoint());
        assertEquals("jar", coreProject.get().getPackaging());

        Optional<ServiceBuildProjectDto> notFound = service.getProjectById("NON_EXISTENT");
        assertTrue(notFound.isEmpty());
    }

    @Test
    void testGetDependenciesAndConventions() {
        List<BuildDependencyDto> dependencies = service.getAllDependencies();
        assertFalse(dependencies.isEmpty());

        BuildConventionDto conventions = service.getBuildConventions();
        assertNotNull(conventions);
        assertEquals("21", conventions.getJavaVersion());
        assertEquals("4.1.1", conventions.getSpringBootVersion());
    }

    @Test
    void testValidateBuildGovernanceBaseline() {
        BuildValidationReportDto report = service.validateBuildGovernance();
        assertNotNull(report);
        assertTrue(report.isValid(), "Canonical build inventory must be valid: " + report.getIssues());
        assertEquals(0, report.getCircularDependencyCount());
        assertEquals(0, report.getForbiddenDependencyCount());
        assertEquals(0, report.getMetadataErrorCount());
    }

    @Test
    void testBoundaryRulesEnforcement() {
        List<DependencyBoundaryRuleDto> rules = service.getBoundaryRules();
        assertFalse(rules.isEmpty());
        assertTrue(rules.stream().anyMatch(r -> "RULE-NO-DIRECT-BILLING-MUTATION".equals(r.getRuleId())));
        assertTrue(rules.stream().anyMatch(r -> "RULE-NO-CIRCULAR-MODULE-DEPENDENCIES".equals(r.getRuleId())));
    }
}

