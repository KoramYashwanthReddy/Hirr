package com.hyrrapp.modules.support.persistence.service;

import com.hyrrapp.modules.support.persistence.dto.*;
import com.hyrrapp.modules.support.persistence.service.impl.PersistenceGovernanceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class PersistenceGovernanceServiceTest {

    private PersistenceGovernanceServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PersistenceGovernanceServiceImpl();
        service.init();
    }

    @Test
    @DisplayName("Should load persistence summary with modular monolith baseline and tables count")
    void testGetSummary() {
        PersistenceGovernanceSummaryDto summary = service.getSummary();
        assertNotNull(summary);
        assertEquals("LOGICAL_AND_SCHEMA_BOUNDARIES_WITHIN_SHARED_POSTGRESQL", summary.getSelectedModel());
        assertEquals(7, summary.getTotalDomains());
        assertEquals(5, summary.getImplementedDomains());
        assertEquals(2, summary.getPlannedDomains());
        assertTrue(summary.getTotalOwnedTables() >= 30);
        assertFalse(summary.getGovernanceRules().isEmpty());
    }

    @Test
    @DisplayName("Should retrieve all domains and find domain by specific ID")
    void testGetAllDomainsAndFindById() {
        List<PersistenceDomainDto> domains = service.getAllDomains();
        assertFalse(domains.isEmpty());

        Optional<PersistenceDomainDto> auth = service.getDomainById("DOM-AUTH-IDENTITY");
        assertTrue(auth.isPresent());
        assertEquals("Platform Authentication & Identity Domain", auth.get().getName());
        assertEquals("com.hyrrapp.modules.auth", auth.get().getAuthoritativeOwner());
        assertTrue(auth.get().getOwnedTables().contains("hyrr_users"));
        assertEquals("PII_CONFIDENTIAL", auth.get().getDataSensitivity());

        Optional<PersistenceDomainDto> billing = service.getDomainById("DOM-BILLING-MONETIZATION");
        assertTrue(billing.isPresent());
        assertTrue(billing.get().getOwnedTables().contains("subscriptions"));
        assertEquals("FINANCIAL_HIGHLY_RESTRICTED", billing.get().getDataSensitivity());
    }

    @Test
    @DisplayName("Should filter domains by isolation model correctly")
    void testGetDomainsByIsolation() {
        List<PersistenceDomainDto> logical = service.getDomainsByIsolation("LOGICAL_PACKAGE_AND_TABLE_LEVEL");
        assertEquals(6, logical.size());
        assertTrue(logical.stream().allMatch(d -> "LOGICAL_PACKAGE_AND_TABLE_LEVEL".equals(d.getIsolationModel())));

        List<PersistenceDomainDto> candidate = service.getDomainsByIsolation("CANDIDATE_SCHEMA_OR_DATABASE_LEVEL");
        assertEquals(1, candidate.size());
        assertEquals("DOM-TRUST-SAFETY", candidate.get(0).getDomainId());
    }

    @Test
    @DisplayName("Should retrieve cross-domain dependencies and evaluate compliance")
    void testGetCrossDomainDependencies() {
        List<CrossDomainDependencyDto> deps = service.getCrossDomainDependencies();
        assertFalse(deps.isEmpty());
        assertTrue(deps.stream().allMatch(CrossDomainDependencyDto::isCompliantWithGovernance));
        assertTrue(deps.stream().anyMatch(d -> "DOM-APPLICATIONS-LIFECYCLE".equals(d.getSourceDomain())));
    }

    @Test
    @DisplayName("Should validate persistence governance and assert invariants")
    void testValidatePersistenceGovernance() {
        PersistenceValidationReportDto report = service.validatePersistenceGovernance();
        assertNotNull(report);
        assertTrue(report.isValid());
        assertEquals(0, report.getErrorCount());
        assertEquals(7, report.getTotalDomainsChecked());
        assertFalse(report.getVerifiedInvariants().isEmpty());
        assertTrue(report.getVerifiedInvariants().stream().anyMatch(inv -> inv.contains("Shared PostgreSQL 16 cluster")));
    }
}

