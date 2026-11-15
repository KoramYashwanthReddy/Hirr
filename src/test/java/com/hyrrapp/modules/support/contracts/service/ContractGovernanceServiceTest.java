package com.hyrrapp.modules.support.contracts.service;

import com.hyrrapp.modules.support.contracts.dto.*;
import com.hyrrapp.modules.support.contracts.service.impl.ContractGovernanceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ContractGovernanceServiceTest {

    private ContractGovernanceServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ContractGovernanceServiceImpl();
        service.init();
    }

    @Test
    @DisplayName("Should load contract governance summary with verified metrics")
    void testGetSummary() {
        ContractGovernanceSummaryDto summary = service.getSummary();
        assertNotNull(summary);
        assertEquals("URI_PATH_PREFIX_AND_SEMVER", summary.getVersioningStrategy());
        assertEquals("/api/v1", summary.getCanonicalPrefix());
        assertTrue(summary.getTotalContracts() >= 15);
        assertTrue(summary.getVerifiedContracts() >= 14);
        assertEquals(1, summary.getPlannedContracts());
        assertFalse(summary.getCompatibilityRules().isEmpty());
    }

    @Test
    @DisplayName("Should retrieve all contracts and find contract by specific ID")
    void testGetAllContractsAndFindById() {
        List<ApiContractDto> contracts = service.getAllContracts();
        assertFalse(contracts.isEmpty());

        Optional<ApiContractDto> auth = service.getContractById("CTR-AUTH-V1");
        assertTrue(auth.isPresent());
        assertEquals("/api/auth", auth.get().getBasePath());
        assertEquals("IMPLEMENTED_VERIFIED", auth.get().getStatus());

        Optional<ApiContractDto> support = service.getContractById("CTR-SUPPORT-CONTRACTS-V1");
        assertTrue(support.isPresent());
        assertEquals("/api/v1/support/contracts", support.get().getBasePath());
        assertEquals("ADMINISTRATIVE_RESTRICTED", support.get().getClassification());
    }

    @Test
    @DisplayName("Should filter contracts by classification")
    void testGetContractsByClassification() {
        List<ApiContractDto> adminContracts = service.getContractsByClassification("ADMINISTRATIVE_RESTRICTED");
        assertFalse(adminContracts.isEmpty());
        assertTrue(adminContracts.stream().allMatch(c -> "ADMINISTRATIVE_RESTRICTED".equals(c.getClassification())));

        List<ApiContractDto> meshContracts = service.getContractsByClassification("INTERNAL_MESH_RESTRICTED");
        assertEquals(1, meshContracts.size());
        assertEquals("CTR-INTERNAL-PING-V1", meshContracts.get(0).getContractId());
    }

    @Test
    @DisplayName("Should validate contract governance and assert invariants")
    void testValidateContractGovernance() {
        ContractValidationReportDto report = service.validateContractGovernance();
        assertNotNull(report);
        assertTrue(report.isValid());
        assertEquals(0, report.getErrorCount());
        assertTrue(report.getTotalContractsChecked() >= 15);
        assertFalse(report.getVerifiedInvariants().isEmpty());
        assertTrue(report.getVerifiedInvariants().stream().anyMatch(inv -> inv.contains("Zero JPA entities exposed")));
    }

    @Test
    @DisplayName("Should check contract compatibility and return non-breaking report")
    void testCheckCompatibility() {
        ContractCompatibilityCheckDto check = service.checkCompatibility("CTR-APPLICATIONS-V1");
        assertNotNull(check);
        assertTrue(check.isBackwardCompatible());
        assertTrue(check.getBreakingChanges().isEmpty());
        assertFalse(check.getNonBreakingChanges().isEmpty());
    }
}

