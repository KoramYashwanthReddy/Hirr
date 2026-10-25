package com.hyrrapp.modules.persistence;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.persistence.migration.DataReconciliationService;
import com.hyrrapp.modules.persistence.migration.ReconciliationSummary;
import com.hyrrapp.modules.persistence.migration.SchemaIsolationStrategy;
import com.hyrrapp.modules.persistence.ownership.DatabaseDomain;
import com.hyrrapp.modules.persistence.ownership.DatabaseOwnershipRegistry;
import com.hyrrapp.modules.persistence.ownership.TableOwnershipDescriptor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@DisplayName("Module 13: Database-per-Service Ownership and Data Migration Test")
class DatabaseOwnershipAndMigrationTest {

    @Autowired
    private DatabaseOwnershipRegistry ownershipRegistry;

    @Autowired
    private DataReconciliationService reconciliationService;

    @Autowired
    private SchemaIsolationStrategy schemaIsolationStrategy;

    @Test
    @DisplayName("Module 13.1: All 10 canonical database domains are properly defined and registered")
    void testAllCanonicalDomainsRegistered() {
        for (DatabaseDomain domain : DatabaseDomain.values()) {
            assertThat(domain.getTargetSchema()).isNotBlank();
            assertThat(domain.getDisplayName()).isNotBlank();
            assertThat(domain.getDescription()).isNotBlank();
        }
        assertThat(DatabaseDomain.values()).hasSize(10);
    }

    @Test
    @DisplayName("Module 13.2: Core tables map to authoritative domain owners and schemas")
    void testCoreTableOwnershipMappings() {
        TableOwnershipDescriptor usersDesc = ownershipRegistry.getDescriptor("users").orElseThrow();
        assertThat(usersDesc.getOwnerDomain()).isEqualTo(DatabaseDomain.IAM);
        assertThat(usersDesc.getTargetSchema()).isEqualTo("iam");
        assertThat(usersDesc.isTenantScoped()).isFalse();

        TableOwnershipDescriptor companiesDesc = ownershipRegistry.getDescriptor("companies").orElseThrow();
        assertThat(companiesDesc.getOwnerDomain()).isEqualTo(DatabaseDomain.COMPANY_TENANT);
        assertThat(companiesDesc.getTargetSchema()).isEqualTo("company");
        assertThat(companiesDesc.isTenantScoped()).isTrue();

        TableOwnershipDescriptor jobsDesc = ownershipRegistry.getDescriptor("job_postings").orElseThrow();
        assertThat(jobsDesc.getOwnerDomain()).isEqualTo(DatabaseDomain.JOB_MANAGEMENT);
        assertThat(jobsDesc.getTargetSchema()).isEqualTo("jobs");
        assertThat(jobsDesc.isTenantScoped()).isTrue();

        TableOwnershipDescriptor invoicesDesc = ownershipRegistry.getDescriptor("billing_invoices").orElseThrow();
        assertThat(invoicesDesc.getOwnerDomain()).isEqualTo(DatabaseDomain.BILLING_ENTITLEMENT);
        assertThat(invoicesDesc.getTargetSchema()).isEqualTo("billing");
    }

    @Test
    @DisplayName("Module 13.3: Write permissions are granted to the authoritative domain owner")
    void testWriteOwnershipPermittedForAuthoritativeDomain() {
        boolean permitted = ownershipRegistry.isWritePermitted("users", DatabaseDomain.IAM);
        assertThat(permitted).isTrue();

        // Validating write ownership should complete without exception
        ownershipRegistry.validateWriteOwnership("users", DatabaseDomain.IAM);
    }

    @Test
    @DisplayName("Module 13.4: Cross-domain write violation is rejected with UnauthorizedException")
    void testCrossDomainWriteViolationBlocked() {
        boolean permitted = ownershipRegistry.isWritePermitted("users", DatabaseDomain.JOB_MANAGEMENT);
        assertThat(permitted).isFalse();

        assertThatThrownBy(() -> ownershipRegistry.validateWriteOwnership("users", DatabaseDomain.JOB_MANAGEMENT))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Cross-domain write violation")
                .hasMessageContaining("JOB_MANAGEMENT")
                .hasMessageContaining("IAM");
    }

    @Test
    @DisplayName("Module 13.5: DataReconciliationService reports MATCHED on equal source and target counts")
    void testDataReconciliationFullMatch() {
        ReconciliationSummary summary = reconciliationService.reconcileTable("users", 1000L, 1000L, 0L);

        assertThat(summary.isConsistent()).isTrue();
        assertThat(summary.getStatus()).isEqualTo(ReconciliationSummary.ReconciliationStatus.MATCHED);
        assertThat(summary.getDiscrepancyCount()).isEqualTo(0);
        assertThat(summary.getOrphanedCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("Module 13.6: DataReconciliationService detects discrepancy when source and target differ")
    void testDataReconciliationDetectsDiscrepancy() {
        ReconciliationSummary summary = reconciliationService.reconcileTable("job_postings", 500L, 480L, 0L);

        assertThat(summary.isConsistent()).isFalse();
        assertThat(summary.getStatus()).isEqualTo(ReconciliationSummary.ReconciliationStatus.DISCREPANCY);
        assertThat(summary.getDiscrepancyCount()).isEqualTo(20L);
    }

    @Test
    @DisplayName("Module 13.7: DataReconciliationService detects orphaned records")
    void testDataReconciliationDetectsOrphanedRecords() {
        ReconciliationSummary summary = reconciliationService.reconcileTable("company_members", 300L, 300L, 5L);

        assertThat(summary.isConsistent()).isFalse();
        assertThat(summary.getStatus()).isEqualTo(ReconciliationSummary.ReconciliationStatus.ORPHANED_DATA);
        assertThat(summary.getOrphanedCount()).isEqualTo(5L);
    }

    @Test
    @DisplayName("Module 13.8: Tenant isolation invariants are verified across datasets")
    void testTenantIsolationInvariantVerification() {
        boolean matched = reconciliationService.verifyTenantIsolationInvariant("job_postings", 42L, 42L);
        assertThat(matched).isTrue();

        boolean mismatched = reconciliationService.verifyTenantIsolationInvariant("job_postings", 42L, 99L);
        assertThat(mismatched).isFalse();
    }

    @Test
    @DisplayName("Module 13.9: Foreign-key referential consistency validation succeeds when no orphans exist")
    void testForeignKeyConsistencyVerification() {
        boolean valid = reconciliationService.verifyForeignKeyConsistency("job_applications", "interviews", 100L, 50L, 0L);
        assertThat(valid).isTrue();

        boolean broken = reconciliationService.verifyForeignKeyConsistency("job_applications", "interviews", 100L, 50L, 3L);
        assertThat(broken).isFalse();
    }

    @Test
    @DisplayName("Module 13.10: SchemaIsolationStrategy generates idempotent schema and table migration DDL")
    void testSchemaIsolationStrategyDdlGeneration() {
        List<String> schemaDdls = schemaIsolationStrategy.generateSchemaCreationDdl();

        assertThat(schemaDdls).hasSize(10);
        assertThat(schemaDdls).allMatch(ddl -> ddl.startsWith("CREATE SCHEMA IF NOT EXISTS") && ddl.endsWith(";"));
        assertThat(schemaDdls).anyMatch(ddl -> ddl.contains("iam"));
        assertThat(schemaDdls).anyMatch(ddl -> ddl.contains("company"));
        assertThat(schemaDdls).anyMatch(ddl -> ddl.contains("billing"));

        String moveDdl = schemaIsolationStrategy.generateTableMoveDdl("public", "iam", "users");
        assertThat(moveDdl).isEqualTo("ALTER TABLE IF EXISTS public.users SET SCHEMA iam;");
    }
}
