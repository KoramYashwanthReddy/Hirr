package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralSchemaMigrationEntity;
import com.hyrrapp.modules.referral.repository.ReferralSchemaMigrationRepository;
import com.hyrrapp.modules.referral.service.impl.ReferralSchemaReadinessServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReferralSchemaReadinessServiceTest {

    @Mock
    private ReferralSchemaMigrationRepository migrationRepository;

    @Mock
    private ObjectProvider<DataSource> dataSourceProvider;

    private ReferralSchemaReadinessService schemaReadinessService;

    @BeforeEach
    void setUp() {
        schemaReadinessService = new ReferralSchemaReadinessServiceImpl(migrationRepository, dataSourceProvider);
    }

    @Test
    @DisplayName("Should return complete schema status with 8 managed tables and latest V165_1 migration")
    void shouldReturnCompleteSchemaStatus() {
        ReferralSchemaMigrationEntity mig1 = ReferralSchemaMigrationEntity.builder()
                .versionRank(1)
                .versionScript("V164_1__referral_architecture_and_integration_readiness.sql")
                .moduleNumber(1)
                .description("Enterprise Referral Architecture")
                .checksum("chk1")
                .installedBy("SYSTEM")
                .executionTimeMs(50L)
                .success(true)
                .installedOn(LocalDateTime.now())
                .build();

        ReferralSchemaMigrationEntity mig2 = ReferralSchemaMigrationEntity.builder()
                .versionRank(2)
                .versionScript("V165_1__referral_database_schema_and_versioned_migration_framework.sql")
                .moduleNumber(3)
                .description("Referral Database Schema")
                .checksum("chk2")
                .installedBy("SYSTEM")
                .executionTimeMs(80L)
                .success(true)
                .installedOn(LocalDateTime.now())
                .build();

        when(migrationRepository.findAllByOrderByVersionRankAsc()).thenReturn(List.of(mig1, mig2));

        ReferralSchemaStatusDto status = schemaReadinessService.getSchemaStatus();

        assertThat(status).isNotNull();
        assertThat(status.getOverallStatus()).isEqualTo("READY");
        assertThat(status.getDatabaseEngine()).contains("PostgreSQL");
        assertThat(status.getTotalManagedTables()).isEqualTo(schemaReadinessService.getManagedTables().size());
        assertThat(status.getAppliedMigrationsCount()).isEqualTo(2);
        assertThat(status.getLatestAppliedVersion()).isEqualTo("V165_1");
        assertThat(status.isMultiTenantIsolationVerified()).isTrue();
        assertThat(status.isDecoupledRewardSchemaVerified()).isTrue();
        assertThat(status.getReadyForNextModule()).contains("Module 04");
    }

    @Test
    @DisplayName("Should return 8 managed tables with proper tenant isolation metadata")
    void shouldReturnEightManagedTables() {
        List<ReferralTableMetadataDto> tables = schemaReadinessService.getManagedTables();

        assertThat(tables).hasSizeGreaterThanOrEqualTo(8);
        assertThat(tables).extracting(ReferralTableMetadataDto::getTableName)
                .contains(
                        "company_referral_policies",
                        "referral_campaigns",
                        "referral_links",
                        "referral_submissions",
                        "referral_reward_eligibilities",
                        "referral_schema_migrations",
                        "referral_audit_findings",
                        "referral_audit_histories"
                );

        // Verify company_referral_policies is tenant-scoped
        ReferralTableMetadataDto policyTable = tables.stream()
                .filter(t -> t.getTableName().equals("company_referral_policies"))
                .findFirst()
                .orElseThrow();
        assertThat(policyTable.isTenantScoped()).isTrue();
        assertThat(policyTable.getTenantColumn()).isEqualTo("company_id");

        // Verify referral_submissions has anti-self-referral check constraint
        ReferralTableMetadataDto submissionsTable = tables.stream()
                .filter(t -> t.getTableName().equals("referral_submissions"))
                .findFirst()
                .orElseThrow();
        assertThat(submissionsTable.isTenantScoped()).isTrue();
        assertThat(submissionsTable.getKeyConstraints()).anyMatch(c -> c.contains("chk_ref_sub_not_self"));

        // Verify referral_reward_eligibilities is tenant-scoped with currency check constraint
        ReferralTableMetadataDto rewardTable = tables.stream()
                .filter(t -> t.getTableName().equals("referral_reward_eligibilities"))
                .findFirst()
                .orElseThrow();
        assertThat(rewardTable.isTenantScoped()).isTrue();
        assertThat(rewardTable.getKeyConstraints()).anyMatch(c -> c.contains("chk_ref_rew_bounty_positive"));
    }

    @Test
    @DisplayName("Should return migration history from repository when records exist")
    void shouldReturnMigrationHistoryFromRepository() {
        ReferralSchemaMigrationEntity mig = ReferralSchemaMigrationEntity.builder()
                .versionRank(2)
                .versionScript("V165_1__referral_database_schema_and_versioned_migration_framework.sql")
                .moduleNumber(3)
                .description("Referral Database Schema & Versioned Migration Framework")
                .checksum("e4d909c290d0fb1ca068ffaddf22cbd0")
                .installedBy("SYSTEM_BOOTSTRAP")
                .executionTimeMs(82L)
                .success(true)
                .installedOn(LocalDateTime.now())
                .build();

        when(migrationRepository.findAllByOrderByVersionRankAsc()).thenReturn(List.of(mig));

        List<ReferralMigrationHistoryDto> history = schemaReadinessService.getMigrationHistory();

        assertThat(history).hasSize(1);
        assertThat(history.getFirst().getVersionRank()).isEqualTo(2);
        assertThat(history.getFirst().getVersionScript()).isEqualTo("V165_1__referral_database_schema_and_versioned_migration_framework.sql");
        assertThat(history.getFirst().getModuleNumber()).isEqualTo(3);
        assertThat(history.getFirst().getStatus()).isEqualTo("SUCCESS");
    }

    @Test
    @DisplayName("Should return fallback baseline migrations if database table query throws exception")
    void shouldReturnFallbackBaselineOnException() {
        when(migrationRepository.findAllByOrderByVersionRankAsc()).thenThrow(new RuntimeException("Table not initialized"));

        List<ReferralMigrationHistoryDto> history = schemaReadinessService.getMigrationHistory();

        assertThat(history).hasSize(2);
        assertThat(history).extracting(ReferralMigrationHistoryDto::getVersionScript)
                .contains(
                        "V164_1__referral_architecture_and_integration_readiness.sql",
                        "V165_1__referral_database_schema_and_versioned_migration_framework.sql"
                );
    }

    @Test
    @DisplayName("Should perform schema validation and pass all checks")
    void shouldValidateSchemaSuccessfully() {
        ReferralSchemaValidationResultDto result = schemaReadinessService.validateSchema();

        assertThat(result).isNotNull();
        assertThat(result.isValid()).isTrue();
        assertThat(result.getOverallStatus()).isEqualTo("READY");
        assertThat(result.getTablesChecked()).isEqualTo(schemaReadinessService.getManagedTables().size());
        assertThat(result.getTablesPassed()).isEqualTo(schemaReadinessService.getManagedTables().size());
        assertThat(result.isReferentialIntegrityPassed()).isTrue();
        assertThat(result.isTenantIsolationPassed()).isTrue();
        assertThat(result.isDecoupledRewardPassed()).isTrue();
        assertThat(result.getIssuesFound()).isEmpty();
    }
}

