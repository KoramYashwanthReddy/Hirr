package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.service.ReferralSchemaReadinessService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReferralSchemaControllerTest {

    @Mock
    private ReferralSchemaReadinessService schemaReadinessService;

    @InjectMocks
    private ReferralSchemaController controller;

    @Test
    @DisplayName("Should return 200 OK with schema status")
    void shouldReturnSchemaStatus() {
        ReferralSchemaStatusDto mockStatus = ReferralSchemaStatusDto.builder()
                .overallStatus("READY")
                .databaseEngine("PostgreSQL 15+")
                .migrationFramework("Spring SQL Schema Init / Versioned DDL Ledger")
                .totalManagedTables(8)
                .readyTablesCount(8)
                .appliedMigrationsCount(2)
                .latestAppliedVersion("V165_1")
                .multiTenantIsolationVerified(true)
                .decoupledRewardSchemaVerified(true)
                .build();

        when(schemaReadinessService.getSchemaStatus()).thenReturn(mockStatus);

        ResponseEntity<ApiResponse<ReferralSchemaStatusDto>> response = controller.getSchemaStatus();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().getTotalManagedTables()).isEqualTo(8);
        assertThat(response.getBody().getData().getLatestAppliedVersion()).isEqualTo("V165_1");
    }

    @Test
    @DisplayName("Should return 200 OK with managed tables inventory")
    void shouldReturnManagedTables() {
        ReferralTableMetadataDto table = ReferralTableMetadataDto.builder()
                .tableName("referral_submissions")
                .entityClass("ReferralSubmissionEntity")
                .primaryKey("id (BIGSERIAL)")
                .columnCount(20)
                .tenantScoped(true)
                .tenantColumn("company_id")
                .status("VERIFIED_MAPPED")
                .build();

        when(schemaReadinessService.getManagedTables()).thenReturn(List.of(table));

        ResponseEntity<ApiResponse<List<ReferralTableMetadataDto>>> response = controller.getManagedTables();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData()).hasSize(1);
        assertThat(response.getBody().getData().getFirst().getTableName()).isEqualTo("referral_submissions");
        assertThat(response.getBody().getData().getFirst().isTenantScoped()).isTrue();
    }

    @Test
    @DisplayName("Should return 200 OK with migration history ledger")
    void shouldReturnMigrationHistory() {
        ReferralMigrationHistoryDto migration = ReferralMigrationHistoryDto.builder()
                .versionRank(2)
                .versionScript("V165_1__referral_database_schema_and_versioned_migration_framework.sql")
                .moduleNumber(3)
                .description("Referral Database Schema & Versioned Migration Framework")
                .success(true)
                .status("SUCCESS")
                .build();

        when(schemaReadinessService.getMigrationHistory()).thenReturn(List.of(migration));

        ResponseEntity<ApiResponse<List<ReferralMigrationHistoryDto>>> response = controller.getMigrationHistory();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData()).hasSize(1);
        assertThat(response.getBody().getData().getFirst().getVersionRank()).isEqualTo(2);
        assertThat(response.getBody().getData().getFirst().getStatus()).isEqualTo("SUCCESS");
    }

    @Test
    @DisplayName("Should return 200 OK when running schema validation sweep via GET")
    void shouldValidateSchemaViaGet() {
        ReferralSchemaValidationResultDto mockResult = ReferralSchemaValidationResultDto.builder()
                .valid(true)
                .overallStatus("READY")
                .validationTimestamp(LocalDateTime.now())
                .tablesChecked(8)
                .tablesPassed(8)
                .verifiedTables(List.of("referral_campaigns", "referral_submissions"))
                .issuesFound(Collections.emptyList())
                .referentialIntegrityPassed(true)
                .tenantIsolationPassed(true)
                .decoupledRewardPassed(true)
                .operationalGuidance("Schema objects verified.")
                .build();

        when(schemaReadinessService.validateSchema()).thenReturn(mockResult);

        ResponseEntity<ApiResponse<ReferralSchemaValidationResultDto>> response = controller.validateSchema();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().isValid()).isTrue();
        assertThat(response.getBody().getData().getTablesPassed()).isEqualTo(8);
        assertThat(response.getBody().getData().isTenantIsolationPassed()).isTrue();
    }

    @Test
    @DisplayName("Should return 200 OK when triggering schema validation sweep via POST")
    void shouldTriggerValidationSweepViaPost() {
        ReferralSchemaValidationResultDto mockResult = ReferralSchemaValidationResultDto.builder()
                .valid(true)
                .overallStatus("READY")
                .validationTimestamp(LocalDateTime.now())
                .tablesChecked(8)
                .tablesPassed(8)
                .verifiedTables(List.of("referral_campaigns", "referral_submissions"))
                .issuesFound(Collections.emptyList())
                .referentialIntegrityPassed(true)
                .tenantIsolationPassed(true)
                .decoupledRewardPassed(true)
                .operationalGuidance("Schema objects verified.")
                .build();

        when(schemaReadinessService.validateSchema()).thenReturn(mockResult);

        ResponseEntity<ApiResponse<ReferralSchemaValidationResultDto>> response = controller.triggerValidationSweep();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().isValid()).isTrue();
    }
}

