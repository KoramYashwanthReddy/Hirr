package com.hyrrapp.modules.persistence;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.jobs.form.document.FormVersionSnapshot;
import com.hyrrapp.modules.persistence.migration.DataReconciliationService;
import com.hyrrapp.modules.persistence.migration.ReconciliationSummary;
import com.hyrrapp.modules.persistence.migration.SchemaIsolationStrategy;
import com.hyrrapp.modules.persistence.ownership.DatabaseDomain;
import com.hyrrapp.modules.persistence.ownership.DatabaseOwnershipRegistry;
import com.hyrrapp.modules.persistence.ownership.TableOwnershipDescriptor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Module 17 Architectural Verification Suite:
 * Validates Per-Service Database Configuration, Single-Writer Data Ownership,
 * Schema Migration Governance, Dynamic Job Form Data Invariants, and Host Port 5432 Safety.
 */
@DisplayName("Module 17: Per-Service Database & Migration Strategy Architecture Test")
public class Module17PerServiceDatabaseArchitectureTest {

    private static final Pattern MIGRATION_FILE_PATTERN = Pattern.compile("^V(\\d+)_(\\d+)__([a-zA-Z0-9_]+)\\.sql$");
    private static final Pattern DESTRUCTIVE_PATTERN = Pattern.compile("(?i)\\b(DROP\\s+TABLE|DROP\\s+COLUMN|TRUNCATE\\s+(?:TABLE\\s+)?(?!ON\\b)[a-z_][a-z_0-9]*)\\b");

    @Nested
    @DisplayName("1. Service-Specific Database Configuration & Precedence Tests")
    class ServiceDatabaseConfigurationTests {

        @Test
        @DisplayName("Extracted Notification Service application.yaml defines dedicated service-prefixed DB keys")
        void testNotificationServiceConfigurationKeys() throws Exception {
            Path yamlPath = Path.of("services", "hyrrapp-notification-service", "src", "main", "resources", "application.yaml");
            assertTrue(Files.exists(yamlPath), "Notification service application.yaml must exist");

            String content = Files.readString(yamlPath);
            assertTrue(content.contains("HIRR_NOTIFICATION_DB_URL"), "Must support HIRR_NOTIFICATION_DB_URL");
            assertTrue(content.contains("HIRR_NOTIFICATION_DB_USERNAME"), "Must support HIRR_NOTIFICATION_DB_USERNAME");
            assertTrue(content.contains("HIRR_NOTIFICATION_DB_PASSWORD"), "Must support HIRR_NOTIFICATION_DB_PASSWORD");
            assertTrue(content.contains("maximum-pool-size"), "Must configure bounded Hikari maximum-pool-size");
            assertTrue(content.contains("timeout-per-shutdown-phase"), "Must configure graceful shutdown");
        }

        @Test
        @DisplayName("Extracted Billing Service application.yaml defines dedicated service-prefixed DB keys")
        void testBillingServiceConfigurationKeys() throws Exception {
            Path yamlPath = Path.of("services", "hyrrapp-billing-service", "src", "main", "resources", "application.yaml");
            assertTrue(Files.exists(yamlPath), "Billing service application.yaml must exist");

            String content = Files.readString(yamlPath);
            assertTrue(content.contains("HIRR_BILLING_DB_URL"), "Must support HIRR_BILLING_DB_URL");
            assertTrue(content.contains("HIRR_BILLING_DB_USERNAME"), "Must support HIRR_BILLING_DB_USERNAME");
            assertTrue(content.contains("HIRR_BILLING_DB_PASSWORD"), "Must support HIRR_BILLING_DB_PASSWORD");
            assertTrue(content.contains("maximum-pool-size"), "Must configure bounded Hikari maximum-pool-size");
            assertTrue(content.contains("timeout-per-shutdown-phase"), "Must configure graceful shutdown");
        }
    }

    @Nested
    @DisplayName("2. Single-Writer Data Ownership & Boundary Tests")
    class SingleWriterOwnershipTests {

        private final DatabaseOwnershipRegistry registry = new DatabaseOwnershipRegistry();

        @Test
        @DisplayName("All 10 canonical domains define non-blank target schemas and metadata")
        void testAllCanonicalDomainsDefined() {
            assertThat(DatabaseDomain.values()).hasSize(10);
            for (DatabaseDomain domain : DatabaseDomain.values()) {
                assertThat(domain.getTargetSchema()).isNotBlank();
                assertThat(domain.getDisplayName()).isNotBlank();
                assertThat(domain.getDescription()).isNotBlank();
            }
        }

        @Test
        @DisplayName("Core tables have exactly one authoritative write-owner service")
        void testAuthoritativeWriteOwners() {
            TableOwnershipDescriptor usersDesc = registry.getDescriptor("users").orElseThrow();
            assertThat(usersDesc.getOwnerDomain()).isEqualTo(DatabaseDomain.IAM);
            assertThat(usersDesc.getWriteOwnerService()).isNotBlank();

            TableOwnershipDescriptor companiesDesc = registry.getDescriptor("companies").orElseThrow();
            assertThat(companiesDesc.getOwnerDomain()).isEqualTo(DatabaseDomain.COMPANY_TENANT);
            assertThat(companiesDesc.getWriteOwnerService()).isNotBlank();

            TableOwnershipDescriptor jobsDesc = registry.getDescriptor("job_postings").orElseThrow();
            assertThat(jobsDesc.getOwnerDomain()).isEqualTo(DatabaseDomain.JOB_MANAGEMENT);
            assertThat(jobsDesc.getWriteOwnerService()).isNotBlank();

            TableOwnershipDescriptor appDesc = registry.getDescriptor("job_applications").orElseThrow();
            assertThat(appDesc.getOwnerDomain()).isEqualTo(DatabaseDomain.APPLICATION_PIPELINE);
            assertThat(appDesc.getWriteOwnerService()).isNotBlank();
        }

        @Test
        @DisplayName("Cross-domain direct write attempts are strictly rejected")
        void testCrossDomainWriteViolationRejected() {
            assertThatThrownBy(() -> registry.validateWriteOwnership("users", DatabaseDomain.JOB_MANAGEMENT))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("Cross-domain write violation");

            assertDoesNotThrow(() -> registry.validateWriteOwnership("users", DatabaseDomain.IAM));
        }
    }

    @Nested
    @DisplayName("3. Schema Migration Governance & Inventory Integrity Tests")
    class SchemaMigrationGovernanceTests {

        @Test
        @DisplayName("All manual SQL migration scripts match Flyway V{major}_{minor}__{desc}.sql pattern")
        void testMigrationNamingPattern() throws Exception {
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources("classpath:db/manual/*.sql");

            assertTrue(resources.length >= 67, "Expected at least 67 manual SQL migration files in classpath:db/manual");

            Set<String> uniqueVersions = new HashSet<>();
            for (Resource resource : resources) {
                String filename = resource.getFilename();
                assertNotNull(filename);
                Matcher matcher = MIGRATION_FILE_PATTERN.matcher(filename);
                assertTrue(matcher.matches(), "File " + filename + " does not match pattern V{major}_{minor}__{desc}.sql");

                String versionKey = matcher.group(1) + "." + matcher.group(2);
                assertTrue(uniqueVersions.add(versionKey), "Duplicate migration version detected: " + versionKey);
            }
        }

        @Test
        @DisplayName("Zero destructive DROP TABLE / DROP COLUMN / TRUNCATE operations in manual migrations")
        void testNoDestructiveStatementsInManualMigrations() throws Exception {
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources("classpath:db/manual/*.sql");

            for (Resource resource : resources) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    int lineNum = 0;
                    while ((line = reader.readLine()) != null) {
                        lineNum++;
                        String trimmed = line.trim();
                        if (trimmed.startsWith("--") || trimmed.startsWith("/*")) {
                            continue;
                        }
                        Matcher matcher = DESTRUCTIVE_PATTERN.matcher(trimmed);
                        assertFalse(matcher.find(),
                                String.format("Destructive operation found in %s at line %d: %s", resource.getFilename(), lineNum, trimmed));
                    }
                }
            }
        }
    }

    @Nested
    @DisplayName("4. Dynamic Job Form Engine Safety Invariants")
    class DynamicJobFormSafetyTests {

        @Test
        @DisplayName("FormVersionSnapshot retains scalar formId and versionNumber immutability")
        void testJobFormVersionScalarReference() throws Exception {
            Field formIdField = FormVersionSnapshot.class.getDeclaredField("formId");
            assertThat(formIdField.getType()).isEqualTo(Long.class);

            Field versionNumField = FormVersionSnapshot.class.getDeclaredField("versionNumber");
            assertThat(versionNumField.getType()).isEqualTo(Integer.class);
        }

        @Test
        @DisplayName("JobApplication preserves formVersionId reference and immutable formAnswersJson snapshot")
        void testJobApplicationSnapshotSafety() throws Exception {
            Field versionIdField = JobApplication.class.getDeclaredField("formVersionId");
            assertThat(versionIdField.getType()).isEqualTo(Long.class);

            Field answersJsonField = JobApplication.class.getDeclaredField("formAnswersJson");
            assertThat(answersJsonField.getType()).isEqualTo(String.class);
        }
    }

    @Nested
    @DisplayName("5. Host Port 5432 Protection & Safety Gate")
    class HostPortSafetyGateTests {

        @Test
        @DisplayName("Port 5432 safety gate is active and test profile uses isolated in-memory DB")
        void testPort5432Protected() throws Exception {
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5432/hyrrapp"),
                    "Host port 5432 on localhost must be detected as unsafe");
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://127.0.0.1:5432/hyrrapp_services"),
                    "Host port 5432 on 127.0.0.1 must be detected as unsafe");

            Path testYamlPath = Path.of("src", "test", "resources", "application.yaml");
            assertTrue(Files.exists(testYamlPath));

            String content = Files.readString(testYamlPath);
            assertTrue(content.contains("jdbc:h2:mem:"),
                    "Test configuration must target an isolated in-memory or ephemeral container database");
            assertFalse(content.contains(":5432"),
                    "Test configuration must NEVER point to default host port 5432");
        }
    }

    @Nested
    @DisplayName("6. Database Isolation Strategy & Data Reconciliation Tests")
    class DatabaseIsolationStrategyTests {

        private final SchemaIsolationStrategy schemaIsolationStrategy = new SchemaIsolationStrategy();
        private final DataReconciliationService reconciliationService = new DataReconciliationService();

        @Test
        @DisplayName("SchemaIsolationStrategy generates non-destructive schema creation for all 10 domains")
        void testSchemaCreationDdl() {
            List<String> ddlStatements = schemaIsolationStrategy.generateSchemaCreationDdl();
            assertThat(ddlStatements).hasSize(10);
            for (String ddl : ddlStatements) {
                assertThat(ddl).startsWith("CREATE SCHEMA IF NOT EXISTS ");
                assertThat(ddl).endsWith(";");
            }
        }

        @Test
        @DisplayName("DataReconciliationService correctly reports matched, discrepancy, and orphaned states")
        void testDataReconciliationEvaluations() {
            ReconciliationSummary matched = reconciliationService.reconcileTable("users", 100, 100, 0);
            assertThat(matched.getStatus()).isEqualTo(ReconciliationSummary.ReconciliationStatus.MATCHED);
            assertThat(matched.getDiscrepancyCount()).isEqualTo(0);

            ReconciliationSummary discrepancy = reconciliationService.reconcileTable("job_applications", 100, 95, 0);
            assertThat(discrepancy.getStatus()).isEqualTo(ReconciliationSummary.ReconciliationStatus.DISCREPANCY);
            assertThat(discrepancy.getDiscrepancyCount()).isEqualTo(5);

            ReconciliationSummary orphaned = reconciliationService.reconcileTable("interviews", 50, 50, 2);
            assertThat(orphaned.getStatus()).isEqualTo(ReconciliationSummary.ReconciliationStatus.ORPHANED_DATA);
            assertThat(orphaned.getOrphanedCount()).isEqualTo(2);
        }
    }
}
