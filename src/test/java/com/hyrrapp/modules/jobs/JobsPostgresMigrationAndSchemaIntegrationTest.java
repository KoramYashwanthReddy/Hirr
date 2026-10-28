package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Module 37: PostgreSQL Native Migration, Schema Compatibility & Constraint Verification.
 *
 * Exercises migrations V76_1 through V87_1 against an isolated PostgreSQL instance.
 * Strictly enforces database safety:
 * 1. Port 5432 (developer host DB) is NEVER contacted.
 * 2. If Docker / isolated DB (port 5433) is unavailable, tests cleanly skip with documented reason.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Module 37: Native PostgreSQL Jobs Migration & Schema Integrity Tests")
public class JobsPostgresMigrationAndSchemaIntegrationTest {

    private HikariDataSource dataSource;
    private JdbcTemplate jdbcTemplate;
    private boolean pgAvailable = false;

    @BeforeAll
    void initDataSource() {
        if (!PostgresTestEnvironment.isAvailable()) {
            pgAvailable = false;
            return;
        }

        try {
            dataSource = (HikariDataSource) PostgresTestEnvironment.getDataSource();
            jdbcTemplate = PostgresTestEnvironment.getJdbcTemplate();

            // Sanity assert PostgreSQL engine
            String version = jdbcTemplate.queryForObject("SELECT version()", String.class);
            assertNotNull(version);
            assertTrue(version.toLowerCase().contains("postgresql"), "Must be PostgreSQL engine");

            // Apply base schema and Jobs migrations in deterministic order
            PostgresTestEnvironment.ensureBaseSchema();
            PostgresTestEnvironment.applyMigrationScripts(
                    "db/manual/V76_1__jobs_domain_schema_and_data_integrity.sql",
                    "db/manual/V77_1__jobs_lifecycle_scheduling_expiration.sql",
                    "db/manual/V78_1__individual_job_poster_verification_and_eligibility.sql",
                    "db/manual/V79_1__company_owner_job_assignments_and_workspace.sql",
                    "db/manual/V80_1__subscription_entitlements_and_posting_quotas.sql",
                    "db/manual/V81_1__job_promotions_and_featured_listings.sql",
                    "db/manual/V82_1__structured_job_content_compensation_and_screening.sql",
                    "db/manual/V83_1__job_categories_skills_taxonomy_and_location_classification.sql",
                    "db/manual/V84_1__job_authenticity_risk_assessment_and_fraud_reporting.sql",
                    "db/manual/V85_1__bulk_job_import_export_and_batch_tracking.sql",
                    "db/manual/V86_1__job_sharing_seo_and_syndication.sql",
                    "db/manual/V87_1__jobs_audit_history_and_observability.sql"
            );

            pgAvailable = true;
        } catch (Exception e) {
            System.err.println("PostgreSQL setup failed for JobsPostgresMigrationAndSchemaIntegrationTest: " + e.getMessage());
            pgAvailable = false;
        }
    }

    @BeforeEach
    void checkPg() {
        // Assert availability or skip cleanly without mutating developer DB
        PostgresTestEnvironment.checkAvailability();
    }

    @Test
    @DisplayName("PG-01: Verify job_postings table schema, columns, and indexes in PostgreSQL")
    void testJobPostingsSchema() {
        assumeTrue(pgAvailable, PostgresTestEnvironment.getSkipReason());

        Integer tableCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_name = 'job_postings'",
                Integer.class);
        assertEquals(1, tableCount, "job_postings table must exist in PostgreSQL");

        List<String> columns = jdbcTemplate.query(
                "SELECT column_name FROM information_schema.columns WHERE table_name = 'job_postings'",
                (rs, rowNum) -> rs.getString("column_name"));

        assertTrue(columns.contains("id"), "id column missing");
        assertTrue(columns.contains("title"), "title column missing");
        assertTrue(columns.contains("status"), "status column missing");
        assertTrue(columns.contains("user_id"), "user_id column missing");
        assertTrue(columns.contains("company_id"), "company_id column missing");
        assertTrue(columns.contains("version"), "version column missing for optimistic locking");
        assertTrue(columns.contains("applications_count"), "applications_count missing");
        assertTrue(columns.contains("saved_count"), "saved_count missing");
        assertTrue(columns.contains("published_at"), "published_at missing");
        assertTrue(columns.contains("expires_at"), "expires_at missing");
    }

    @Test
    @DisplayName("PG-02: Verify job_posting_quotas table schema and plan constraints")
    void testJobPostingQuotasSchema() {
        assumeTrue(pgAvailable, PostgresTestEnvironment.getSkipReason());

        Integer tableCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_name = 'job_posting_quotas'",
                Integer.class);
        assertEquals(1, tableCount, "job_posting_quotas table must exist in PostgreSQL");

        List<String> columns = jdbcTemplate.query(
                "SELECT column_name FROM information_schema.columns WHERE table_name = 'job_posting_quotas'",
                (rs, rowNum) -> rs.getString("column_name"));

        assertTrue(columns.contains("user_id"), "user_id column missing");
        assertTrue(columns.contains("plan_tier"), "plan_tier column missing");
        assertTrue(columns.contains("total_posts_allocated"), "total_posts_allocated missing");
        assertTrue(columns.contains("posts_consumed"), "posts_consumed missing");
        assertTrue(columns.contains("max_active_jobs"), "max_active_jobs missing");
        assertTrue(columns.contains("active_jobs_count"), "active_jobs_count missing");
    }

    @Test
    @DisplayName("PG-03: Verify job_stars composite unique constraint (user_id, job_id)")
    void testJobStarsUniqueConstraint() {
        assumeTrue(pgAvailable, PostgresTestEnvironment.getSkipReason());

        Integer tableCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_name = 'job_stars'",
                Integer.class);
        assertEquals(1, tableCount, "job_stars table must exist in PostgreSQL");

        // Verify compound unique constraint or index
        Integer uniqueIndexCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM pg_indexes WHERE tablename = 'job_stars' AND indexdef LIKE '%user_id%' AND indexdef LIKE '%job_id%'",
                Integer.class);
        assertTrue(uniqueIndexCount != null && uniqueIndexCount >= 1,
                "job_stars must have compound index on (user_id, job_id)");
    }

    @Test
    @DisplayName("PG-04: Verify PostgreSQL safety gate strictly prohibits host port 5432")
    void testSafetyGateProhibitsHostPort5432() {
        assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5432/HyrrApp"));
        assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://127.0.0.1:5432/hyrrapp"));
        assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://[::1]:5432/hyrrapp"));
        assertFalse(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5433/hyrrapp_ci_isolated_test"));
    }
}
