package com.hyrrapp.modules.support.config.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.config.dto.*;
import com.hyrrapp.modules.support.config.service.impl.ConfigurationGovernanceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ConfigurationGovernanceServiceTest {

    private ConfigurationGovernanceServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ConfigurationGovernanceServiceImpl(new DefaultResourceLoader(), new ObjectMapper());
        service.init();
    }

    @Test
    void testGetSummary() {
        ConfigurationGovernanceSummaryDto summary = service.getSummary();
        assertNotNull(summary);
        assertEquals("REPOSITORY_GIT_GOVERNED_EXTERNALIZATION", summary.getCentralizationStrategy());
        assertTrue(summary.getTotalProperties() >= 14);
        assertTrue(summary.getRequiredProperties() >= 10);
        assertTrue(summary.getSecretProperties() >= 3);
        assertEquals(4, summary.getTotalEnvironments());
        assertTrue(summary.isGovernanceValid());
        assertFalse(summary.getPropertiesByCategory().isEmpty());
    }

    @Test
    void testGetAllPropertiesAndFindById() {
        List<ConfigurationPropertyDto> properties = service.getAllProperties();
        assertFalse(properties.isEmpty());

        Optional<ConfigurationPropertyDto> dbUrl = service.getPropertyById("CFG-DB-URL");
        assertTrue(dbUrl.isPresent());
        assertEquals("spring.datasource.url", dbUrl.get().getPropertyKey());
        assertEquals("INFRASTRUCTURE", dbUrl.get().getCategory());
        assertFalse(dbUrl.get().isSecret());

        Optional<ConfigurationPropertyDto> notFound = service.getPropertyById("NON_EXISTENT");
        assertTrue(notFound.isEmpty());
    }

    @Test
    void testCompareEnvironments() {
        List<EnvironmentComparisonDto> comparisons = service.compareEnvironments();
        assertFalse(comparisons.isEmpty());

        for (EnvironmentComparisonDto comp : comparisons) {
            assertNotNull(comp.getValuesByEnvironment());
            assertTrue(comp.getValuesByEnvironment().containsKey("dev"));
            assertTrue(comp.getValuesByEnvironment().containsKey("prod"));
            if (comp.isSecret()) {
                assertEquals("***MASKED_SECRET***", comp.getValuesByEnvironment().get("prod"));
            }
        }
    }

    @Test
    void testSecretGovernanceMasking() {
        List<SecretGovernanceItemDto> secrets = service.getSecretGovernance();
        assertFalse(secrets.isEmpty());

        for (SecretGovernanceItemDto s : secrets) {
            assertTrue(s.getMaskedValue().contains("*"));
            assertFalse(s.getMaskedValue().contains("password"));
            assertFalse(s.getMaskedValue().contains("secret"));
            assertTrue(s.isCompliant());
        }
    }

    @Test
    void testValidateConfigurationGovernanceBaseline() {
        ConfigurationValidationReportDto report = service.validateConfigurationGovernance();
        assertNotNull(report);
        assertTrue(report.isValid(), "Canonical configuration catalog must be valid: " + report.getIssues());
        assertEquals(0, report.getMissingMandatoryPropertiesCount());
        assertEquals(0, report.getUnsafeProductionDefaultsCount());
        assertEquals(0, report.getDuplicateOwnershipCount());
        assertEquals(0, report.getMissingDocumentationCount());
    }
}

