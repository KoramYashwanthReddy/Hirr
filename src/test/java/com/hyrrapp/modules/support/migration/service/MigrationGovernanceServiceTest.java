package com.hyrrapp.modules.support.migration.service;

import com.hyrrapp.modules.support.migration.dto.*;
import com.hyrrapp.modules.support.migration.service.impl.MigrationGovernanceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class MigrationGovernanceServiceTest {

    private MigrationGovernanceServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new MigrationGovernanceServiceImpl();
        service.init();
    }

    @Test
    @DisplayName("Should load migration governance summary with expected latest version and counts")
    void testGetSummary() {
        MigrationGovernanceSummaryDto summary = service.getSummary();
        assertNotNull(summary);
        assertEquals("V230_1", summary.getLatestSchemaVersion());
        assertEquals("1.2.0", summary.getCurrentAppVersion());
        assertEquals("SYNCHRONIZED", summary.getSchemaParityStatus());
        assertEquals("validate", summary.getHibernateDdlAuto());
        assertTrue(summary.getTotalRegisteredMigrations() >= 15);
        assertTrue(summary.getExpandPhaseCount() > 0);
        assertFalse(summary.getLedgerTables().isEmpty());
    }

    @Test
    @DisplayName("Should retrieve migration catalog and find specific migration by ID and version")
    void testGetCatalogAndFindById() {
        List<MigrationCatalogItemDto> catalog = service.getCatalog(null, null, null);
        assertFalse(catalog.isEmpty());

        Optional<MigrationCatalogItemDto> m230 = service.getMigrationById("MIG-230-1");
        assertTrue(m230.isPresent());
        assertEquals("V230_1", m230.get().getVersion());
        assertEquals("EXPAND", m230.get().getPhase());
        assertEquals("LOW", m230.get().getRiskLevel());
        assertTrue(m230.get().getAffectsTables().contains("support_migration_history"));

        Optional<MigrationCatalogItemDto> m75 = service.getMigrationById("V75_1");
        assertTrue(m75.isPresent());
        assertEquals("MIG-075-1", m75.get().getId());
    }

    @Test
    @DisplayName("Should filter migrations by domain, phase, and status")
    void testFilterCatalog() {
        List<MigrationCatalogItemDto> infraMigrations = service.getCatalog("infrastructure", null, null);
        assertFalse(infraMigrations.isEmpty());
        assertTrue(infraMigrations.stream().allMatch(m -> m.getDomain().equalsIgnoreCase("infrastructure")));

        List<MigrationCatalogItemDto> expandMigrations = service.getCatalog(null, null, "EXPAND");
        assertFalse(expandMigrations.isEmpty());
        assertTrue(expandMigrations.stream().allMatch(m -> m.getPhase().equalsIgnoreCase("EXPAND")));
    }

    @Test
    @DisplayName("Should return valid application and schema compatibility matrix")
    void testGetCompatibilityMatrix() {
        List<SchemaCompatibilityDto> matrix = service.getCompatibilityMatrix();
        assertFalse(matrix.isEmpty());
        assertTrue(matrix.stream().anyMatch(c -> c.getAppVersion().equals("1.2.0") && c.getStatus().equals("ACTIVE")));
        assertTrue(matrix.stream().anyMatch(c -> c.getAppVersion().equals("1.0.0") && c.getStatus().equals("DEPRECATED")));
    }

    @Test
    @DisplayName("Should execute schema parity and non-destructive script verification without errors")
    void testValidationAndSafetyVerification() {
        SchemaValidationReportDto report = service.validateSchemaParity();
        assertNotNull(report);
        assertEquals("PASSED", report.getOverallStatus());
        assertEquals(0, report.getMissingTablesCount());
        assertFalse(report.isDriftDetected());

        MigrationVerificationResultDto safetyResult = service.verifyMigrationsSafety();
        assertNotNull(safetyResult);
        assertTrue(safetyResult.getNonDestructivePassedCount() >= 0);
        assertNotNull(safetyResult.getVerificationStatus());
    }
}

