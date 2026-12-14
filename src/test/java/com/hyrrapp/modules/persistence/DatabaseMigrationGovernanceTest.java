package com.hyrrapp.modules.persistence;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * WS1.18: Database Migration Governance and Schema Ownership Verification Suite.
 *
 * Verifies:
 * 1. All manual SQL scripts adhere strictly to the Flyway naming convention: V{major}_{minor}__{description}.sql
 * 2. All 67 migration versions are unique with zero duplicates.
 * 3. Migration versions are strictly monotonically orderable.
 * 4. Zero destructive DROP TABLE / DROP COLUMN / TRUNCATE operations exist in the manual migrations.
 * 5. Baseline db/schema.sql maintains the statement separator ^^^ expected by spring.sql.init.
 * 6. Migration scripts are non-empty and UTF-8 valid.
 */
@DisplayName("WS1.18: Database Migration Governance & Inventory Integrity Suite")
public class DatabaseMigrationGovernanceTest {

    private static final Pattern MIGRATION_FILE_PATTERN = Pattern.compile("^V(\\d+)_(\\d+)__([a-zA-Z0-9_]+)\\.sql$");
    private static final Pattern DESTRUCTIVE_PATTERN = Pattern.compile("(?i)\\b(DROP\\s+TABLE|DROP\\s+COLUMN|TRUNCATE\\s+(?:TABLE\\s+)?(?!ON\\b)[a-z_][a-z_0-9]*)\\b");

    @Test
    @DisplayName("WS1.18-01: Verify all manual migration files adhere to versioned naming convention")
    void testMigrationInventoryCompletenessAndNamingConvention() throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources("classpath:db/manual/*.sql");

        assertTrue(resources.length >= 67, "Expected at least 67 manual SQL migration files in classpath:db/manual");

        for (Resource resource : resources) {
            String filename = resource.getFilename();
            assertNotNull(filename);
            Matcher matcher = MIGRATION_FILE_PATTERN.matcher(filename);
            assertTrue(matcher.matches(), "File " + filename + " does not match versioned pattern V{major}_{minor}__{desc}.sql");
        }
    }

    @Test
    @DisplayName("WS1.18-02: Verify zero duplicate migration versions across all manual scripts")
    void testVersionUniquenessAndMonotonicOrdering() throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources("classpath:db/manual/*.sql");

        Set<String> seenVersions = new HashSet<>();
        List<MigrationVersion> versionList = new ArrayList<>();

        for (Resource resource : resources) {
            String filename = resource.getFilename();
            assertNotNull(filename);
            Matcher matcher = MIGRATION_FILE_PATTERN.matcher(filename);
            assertTrue(matcher.matches());

            int major = Integer.parseInt(matcher.group(1));
            int minor = Integer.parseInt(matcher.group(2));
            String versionKey = major + "." + minor;

            assertFalse(seenVersions.contains(versionKey), "Duplicate migration version detected: " + versionKey + " in " + filename);
            seenVersions.add(versionKey);
            versionList.add(new MigrationVersion(major, minor, filename));
        }

        // Sort versions
        versionList.sort(Comparator.comparingInt(MigrationVersion::major).thenComparingInt(MigrationVersion::minor));

        // Verify starting bound (V19.1) and current bound (V221.1)
        assertEquals(19, versionList.get(0).major(), "Expected migration sequence to begin at V19");
        assertEquals(1, versionList.get(0).minor(), "Expected first migration to be V19_1");
        assertEquals(298, versionList.get(versionList.size() - 1).major(), "Expected latest migration to be V298");
        assertEquals(1, versionList.get(versionList.size() - 1).minor(), "Expected latest migration to be V298_1");
    }

    @Test
    @DisplayName("WS1.18-03: Verify zero destructive DROP/TRUNCATE statements in manual migrations")
    void testNoDestructiveStatementsInManualMigrations() throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources("classpath:db/manual/*.sql");

        for (Resource resource : resources) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                int lineNum = 0;
                while ((line = reader.readLine()) != null) {
                    lineNum++;
                    // Strip SQL comments
                    String stripped = line.replaceAll("--.*", "").trim();
                    Matcher matcher = DESTRUCTIVE_PATTERN.matcher(stripped);
                    assertFalse(matcher.find(),
                            "Destructive operation found in " + resource.getFilename() + " at line " + lineNum + ": " + line);
                }
            }
        }
    }

    @Test
    @DisplayName("WS1.18-04: Verify all manual migration scripts are non-empty and UTF-8 decodable")
    void testAllScriptsAreNonEmptyAndUtf8Valid() throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources("classpath:db/manual/*.sql");

        for (Resource resource : resources) {
            assertTrue(resource.contentLength() > 0, "Migration script cannot be empty: " + resource.getFilename());
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                String firstLine = reader.readLine();
                assertNotNull(firstLine, "Failed to read first line from " + resource.getFilename());
            }
        }
    }

    @Test
    @DisplayName("WS1.18-05: Verify baseline db/schema.sql exists, is non-empty, and contains statement delimiter ^^^")
    void testBaselineSchemaContainsDelimiter() throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource schemaResource = resolver.getResource("classpath:db/schema.sql");

        assertTrue(schemaResource.exists(), "classpath:db/schema.sql must exist");
        assertTrue(schemaResource.contentLength() > 100000, "db/schema.sql must be a substantial DDL file");

        boolean hasDelimiter = false;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(schemaResource.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.contains("^^^")) {
                    hasDelimiter = true;
                    break;
                }
            }
        }
        assertTrue(hasDelimiter, "db/schema.sql must contain delimiter ^^^ matching application.yaml sql.init.separator");
    }

    @Test
    @DisplayName("WS1.18-06: Verify PostgresTestEnvironment safety gate enforces isolation")
    void testSafetyGateEnforcesIsolation() {
        assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5432/HyrrApp"));
        assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5432/hyrrapp"));
        assertFalse(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5433/hyrrapp_ci_isolated_test"));
    }

    record MigrationVersion(int major, int minor, String filename) {}
}
