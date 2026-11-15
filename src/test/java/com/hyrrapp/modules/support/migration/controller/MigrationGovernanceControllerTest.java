package com.hyrrapp.modules.support.migration.controller;

import com.hyrrapp.modules.support.migration.dto.*;
import com.hyrrapp.modules.support.migration.service.MigrationGovernanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class MigrationGovernanceControllerTest {

    @Mock
    private MigrationGovernanceService migrationGovernanceService;

    @InjectMocks
    private MigrationGovernanceController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/migrations/summary returns 200 with summary payload")
    void testGetSummary() throws Exception {
        MigrationGovernanceSummaryDto summary = MigrationGovernanceSummaryDto.builder()
                .framework("SQL-First Versioned Migration Framework")
                .baselineScript("classpath:db/schema.sql")
                .latestSchemaVersion("V230_1")
                .currentAppVersion("1.2.0")
                .totalRegisteredMigrations(24)
                .appliedMigrations(24)
                .pendingMigrations(0)
                .schemaParityStatus("SYNCHRONIZED")
                .build();

        when(migrationGovernanceService.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/migrations/summary")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.latestSchemaVersion").value("V230_1"))
                .andExpect(jsonPath("$.currentAppVersion").value("1.2.0"))
                .andExpect(jsonPath("$.totalRegisteredMigrations").value(24))
                .andExpect(jsonPath("$.schemaParityStatus").value("SYNCHRONIZED"));
    }

    @Test
    @DisplayName("GET /api/v1/support/migrations/catalog returns 200 with catalog items")
    void testGetCatalog() throws Exception {
        MigrationCatalogItemDto item = MigrationCatalogItemDto.builder()
                .id("MIG-230-1")
                .version("V230_1")
                .name("database_migration_management")
                .domain("infrastructure")
                .phase("EXPAND")
                .riskLevel("LOW")
                .status("APPLIED")
                .build();

        when(migrationGovernanceService.getCatalog(any(), any(), any())).thenReturn(List.of(item));

        mockMvc.perform(get("/api/v1/support/migrations/catalog")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("MIG-230-1"))
                .andExpect(jsonPath("$[0].version").value("V230_1"))
                .andExpect(jsonPath("$[0].phase").value("EXPAND"));
    }

    @Test
    @DisplayName("GET /api/v1/support/migrations/{id} returns 200 when found and 404 when not found")
    void testGetMigrationById() throws Exception {
        MigrationCatalogItemDto item = MigrationCatalogItemDto.builder()
                .id("MIG-230-1")
                .version("V230_1")
                .name("database_migration_management")
                .domain("infrastructure")
                .build();

        when(migrationGovernanceService.getMigrationById("MIG-230-1")).thenReturn(Optional.of(item));
        when(migrationGovernanceService.getMigrationById("UNKNOWN")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/support/migrations/MIG-230-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("MIG-230-1"));

        mockMvc.perform(get("/api/v1/support/migrations/UNKNOWN"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/v1/support/migrations/compatibility returns 200 with compatibility list")
    void testGetCompatibility() throws Exception {
        SchemaCompatibilityDto compat = SchemaCompatibilityDto.builder()
                .appVersion("1.2.0")
                .minSchemaVersion("V228_1")
                .maxSchemaVersion("V230_1")
                .status("ACTIVE")
                .breakingChanges(false)
                .build();

        when(migrationGovernanceService.getCompatibilityMatrix()).thenReturn(List.of(compat));

        mockMvc.perform(get("/api/v1/support/migrations/compatibility"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].appVersion").value("1.2.0"))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$[0].breakingChanges").value(false));
    }

    @Test
    @DisplayName("GET /api/v1/support/migrations/validate returns 200 with parity validation report")
    void testValidateParity() throws Exception {
        SchemaValidationReportDto report = SchemaValidationReportDto.builder()
                .auditId("SVAL-101")
                .overallStatus("PASSED")
                .totalTablesChecked(44)
                .missingTablesCount(0)
                .driftDetected(false)
                .build();

        when(migrationGovernanceService.validateSchemaParity()).thenReturn(report);

        mockMvc.perform(get("/api/v1/support/migrations/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.auditId").value("SVAL-101"))
                .andExpect(jsonPath("$.overallStatus").value("PASSED"))
                .andExpect(jsonPath("$.missingTablesCount").value(0))
                .andExpect(jsonPath("$.driftDetected").value(false));
    }
}

