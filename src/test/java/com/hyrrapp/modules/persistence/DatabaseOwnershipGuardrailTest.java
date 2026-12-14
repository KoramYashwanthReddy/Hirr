package com.hyrrapp.modules.persistence;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.persistence.PostgresTestEnvironment;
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
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Module 03 Architectural Guardrail Suite:
 * Enforces database ownership invariants, migration governance, non-destructive schema rules,
 * ORM production safety gates, and host database protection.
 */
@DisplayName("Module 03: Database Ownership & Migration Governance Guardrail Suite")
public class DatabaseOwnershipGuardrailTest {

    private static final Pattern MIGRATION_FILE_PATTERN = Pattern.compile("^V(\\d+)_(\\d+)__([a-zA-Z0-9_]+)\\.sql$");
    private static final Pattern DESTRUCTIVE_PATTERN = Pattern.compile("(?i)\\b(DROP\\s+TABLE|DROP\\s+COLUMN|TRUNCATE\\s+(?:TABLE\\s+)?(?!ON\\b)[a-z_][a-z_0-9]*)\\b");

    @Nested
    @DisplayName("1. Migration Inventory Governance & Immutability Rules")
    class MigrationGovernanceTests {

        @Test
        @DisplayName("All manual SQL migration scripts match standard Flyway V{major}_{minor}__{desc}.sql pattern")
        void testMigrationFileNamingConvention() throws Exception {
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources("classpath:db/manual/*.sql");

            assertTrue(resources.length >= 67, "Expected at least 67 manual SQL migration files in classpath:db/manual");

            for (Resource resource : resources) {
                String filename = resource.getFilename();
                assertNotNull(filename);
                Matcher matcher = MIGRATION_FILE_PATTERN.matcher(filename);
                assertTrue(matcher.matches(), "File " + filename + " does not match pattern V{major}_{minor}__{desc}.sql");
            }
        }

        @Test
        @DisplayName("Migration sequence is strictly unique, non-overlapping, and monotonically orderable")
        void testMigrationMonotonicOrdering() throws Exception {
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources("classpath:db/manual/*.sql");

            Set<String> seenVersions = new HashSet<>();
            List<int[]> versions = new ArrayList<>();

            for (Resource resource : resources) {
                String filename = resource.getFilename();
                assertNotNull(filename);
                Matcher matcher = MIGRATION_FILE_PATTERN.matcher(filename);
                assertTrue(matcher.matches());

                int major = Integer.parseInt(matcher.group(1));
                int minor = Integer.parseInt(matcher.group(2));
                String key = major + "." + minor;

                assertFalse(seenVersions.contains(key), "Duplicate migration version detected: " + key + " in " + filename);
                seenVersions.add(key);
                versions.add(new int[]{major, minor});
            }

            versions.sort((a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(a[1], b[1]));

            assertEquals(19, versions.get(0)[0], "Earliest migration must start at major version 19");
            assertEquals(1, versions.get(0)[1], "First migration must be V19_1");
            assertEquals(298, versions.get(versions.size() - 1)[0], "Latest migration must be major version 298");
            assertEquals(1, versions.get(versions.size() - 1)[1], "Latest migration must be V298_1");
        }

        @Test
        @DisplayName("Zero destructive SQL operations (DROP TABLE, DROP COLUMN, TRUNCATE) exist in migrations")
        void testNoDestructiveSqlInMigrations() throws Exception {
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources("classpath:db/manual/*.sql");

            for (Resource resource : resources) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    int lineNum = 0;
                    while ((line = reader.readLine()) != null) {
                        lineNum++;
                        String stripped = line.replaceAll("--.*", "").trim();
                        Matcher matcher = DESTRUCTIVE_PATTERN.matcher(stripped);
                        assertFalse(matcher.find(),
                                "Destructive SQL operation found in " + resource.getFilename() + " at line " + lineNum + ": " + line);
                    }
                }
            }
        }
    }

    @Nested
    @DisplayName("2. Database Ownership & Write-Boundary Invariants")
    class DatabaseOwnershipBoundaryTests {

        private final DatabaseOwnershipRegistry registry = new DatabaseOwnershipRegistry();

        @Test
        @DisplayName("All 10 canonical database domains have defined target schemas and descriptors")
        void testCanonicalDomainsDefinition() {
            assertThat(DatabaseDomain.values()).hasSize(10);
            for (DatabaseDomain domain : DatabaseDomain.values()) {
                assertThat(domain.getTargetSchema()).isNotBlank();
                assertThat(domain.getDisplayName()).isNotBlank();
            }
        }

        @Test
        @DisplayName("Core tables have registered single authoritative domain owners")
        void testCoreTableAuthoritativeOwners() {
            assertThat(registry.getOwnerDomain("users")).isEqualTo(DatabaseDomain.IAM);
            assertThat(registry.getOwnerDomain("companies")).isEqualTo(DatabaseDomain.COMPANY_TENANT);
            assertThat(registry.getOwnerDomain("job_postings")).isEqualTo(DatabaseDomain.JOB_MANAGEMENT);
            assertThat(registry.getOwnerDomain("user_documents")).isEqualTo(DatabaseDomain.CANDIDATE_PROFILE);
            assertThat(registry.getOwnerDomain("job_applications")).isEqualTo(DatabaseDomain.APPLICATION_PIPELINE);
            assertThat(registry.getOwnerDomain("interviews")).isEqualTo(DatabaseDomain.INTERVIEW_CALENDAR);
            assertThat(registry.getOwnerDomain("billing_invoices")).isEqualTo(DatabaseDomain.BILLING_ENTITLEMENT);
            assertThat(registry.getOwnerDomain("super_admin_audit_logs")).isEqualTo(DatabaseDomain.GOVERNANCE_AUDIT);
        }

        @Test
        @DisplayName("Cross-domain write attempt without authorization throws UnauthorizedException")
        void testCrossDomainWriteBlocked() {
            assertFalse(registry.isWritePermitted("users", DatabaseDomain.JOB_MANAGEMENT));
            assertThatThrownBy(() -> registry.validateWriteOwnership("users", DatabaseDomain.JOB_MANAGEMENT))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("Cross-domain write violation");
        }

        @Test
        @DisplayName("Authoritative write owner is permitted to perform writes")
        void testAuthoritativeWritePermitted() {
            assertTrue(registry.isWritePermitted("users", DatabaseDomain.IAM));
            assertDoesNotThrow(() -> registry.validateWriteOwnership("users", DatabaseDomain.IAM));
        }
    }

    @Nested
    @DisplayName("3. Service Persistence Isolation & Shared Library Protection")
    class PersistenceIsolationTests {

        @Test
        @DisplayName("Shared technical library hyrrapp-common contains zero persistence entities or repositories")
        void testCommonLibraryHasNoPersistence() throws IOException {
            Path commonDir = Path.of("services/hyrrapp-common/src/main/java");
            if (!Files.exists(commonDir)) {
                return;
            }

            List<String> violations = new ArrayList<>();
            Pattern forbidden = Pattern.compile("(?i)@(Entity|Repository|Table|Document)");

            try (Stream<Path> stream = Files.walk(commonDir)) {
                stream.filter(Files::isRegularFile)
                        .filter(p -> p.toString().endsWith(".java"))
                        .forEach(p -> {
                            try {
                                List<String> lines = Files.readAllLines(p);
                                for (int i = 0; i < lines.size(); i++) {
                                    String line = lines.get(i);
                                    if (forbidden.matcher(line).find() ||
                                            line.contains("extends JpaRepository") ||
                                            line.contains("extends CrudRepository")) {
                                        violations.add(p.getFileName() + ":" + (i + 1) + " -> " + line.trim());
                                    }
                                }
                            } catch (IOException e) {
                                fail("Failed to read " + p + ": " + e.getMessage());
                            }
                        });
            }

            assertThat(violations)
                    .as("hyrrapp-common must never contain database entities or repositories")
                    .isEmpty();
        }

        @Test
        @DisplayName("API Gateway service contains zero database repositories, datasources, or entities")
        void testGatewayHasNoDatabaseEntities() throws IOException {
            Path gatewayDir = Path.of("services/hyrrapp-gateway/src/main/java");
            if (!Files.exists(gatewayDir)) {
                return;
            }

            List<String> violations = new ArrayList<>();
            Pattern forbidden = Pattern.compile("(?i)@(Entity|Repository|Table|Document)");

            try (Stream<Path> stream = Files.walk(gatewayDir)) {
                stream.filter(Files::isRegularFile)
                        .filter(p -> p.toString().endsWith(".java"))
                        .forEach(p -> {
                            try {
                                List<String> lines = Files.readAllLines(p);
                                for (int i = 0; i < lines.size(); i++) {
                                    String line = lines.get(i);
                                    if (forbidden.matcher(line).find() ||
                                            line.contains("extends JpaRepository") ||
                                            line.contains("extends CrudRepository")) {
                                        violations.add(p.getFileName() + ":" + (i + 1) + " -> " + line.trim());
                                    }
                                }
                            } catch (IOException e) {
                                fail("Failed to read " + p + ": " + e.getMessage());
                            }
                        });
            }

            assertThat(violations)
                    .as("hyrrapp-gateway must be completely stateless without persistence entities")
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("4. Database Safety Gate & Host Port 5432 Protection")
    class SafetyGateTests {

        @Test
        @DisplayName("Host database on localhost/127.0.0.1 port 5432 is strictly blocked by safety gate")
        void testSafetyGateBlocksHostPort5432() {
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5432/HyrrApp"));
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://127.0.0.1:5432/hyrrapp_test"));
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://[::1]:5432/any_db"));
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5432/production"));
        }

        @Test
        @DisplayName("Developer database name 'hyrrapp' is blocked on any host or port")
        void testSafetyGateBlocksHyrrAppDbName() {
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://remote-host:5432/hyrrapp"));
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://ci-host:5433/HyrrApp"));
        }

        @Test
        @DisplayName("Isolated CI database on port 5433 is permitted")
        void testSafetyGateAllowsIsolatedCiDatabase() {
            assertFalse(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5433/hyrrapp_ci_isolated_test"));
            assertFalse(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://ephemeral-pg:5432/hyrrapp_ephemeral_test"));
        }
    }

    @Nested
    @DisplayName("5. Schema Isolation DDL Generation")
    class SchemaIsolationStrategyTests {

        private final SchemaIsolationStrategy strategy = new SchemaIsolationStrategy();

        @Test
        @DisplayName("Schema isolation strategy generates idempotent DDL for all canonical schemas")
        void testGenerateSchemaCreationDdl() {
            List<String> ddls = strategy.generateSchemaCreationDdl();
            assertThat(ddls).hasSize(10);
            assertThat(ddls).allMatch(d -> d.startsWith("CREATE SCHEMA IF NOT EXISTS") && d.endsWith(";"));
        }

        @Test
        @DisplayName("Table move DDL preserves table name and specifies source and target schemas")
        void testGenerateTableMoveDdl() {
            String ddl = strategy.generateTableMoveDdl("public", "billing", "billing_invoices");
            assertThat(ddl).isEqualTo("ALTER TABLE IF EXISTS public.billing_invoices SET SCHEMA billing;");
        }
    }
}
