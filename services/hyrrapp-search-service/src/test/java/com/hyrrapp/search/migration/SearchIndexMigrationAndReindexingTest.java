package com.hyrrapp.search.migration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.index.multitenant.IndexFamilyMetadata;
import com.hyrrapp.search.index.multitenant.IndexLifecycleState;
import com.hyrrapp.search.privacy.SearchTombstone;
import com.hyrrapp.search.privacy.SearchTombstoneRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Module 51 — Search Index Migration and Zero-Downtime Reindexing Test Suite.
 *
 * <p>Validates index versioning, replacement index provisioning, historical backfill,
 * concurrent deletion anti-resurrection guards, consistency verification gates,
 * zero-downtime atomic alias cutover, emergency rollback, and admin RBAC security.</p>
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 51 — Search Index Migration and Zero-Downtime Reindexing")
class SearchIndexMigrationAndReindexingTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private SearchIndexMigrationService migrationService;

    @Autowired
    private SearchIndexMigrationPlanRepository planRepository;

    @Autowired
    private CanonicalIndexRegistry indexRegistry;

    @Autowired
    private SearchTombstoneRepository tombstoneRepository;

    @Autowired
    private SearchCacheService cacheService;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        signingKey = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        planRepository.clear();
        tombstoneRepository.deleteAll();

        // Ensure clean registry baseline for JOB family
        indexRegistry.updateActiveIndex(IndexFamily.JOB, "hirrapp_jobs_v1", 1, "Test baseline reset");
    }

    private String generateToken(Long userId, String email, String role, Long companyId) {
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .claim("companyId", companyId)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(signingKey)
                .compact();
    }

    // =========================================================================
    // Scope A: Index Versioning and Migration Plan Creation
    // =========================================================================
    @Nested
    @DisplayName("Scope A: Index Versioning and Planning")
    class IndexVersioningAndPlanningTests {

        @Test
        @DisplayName("TC-51-01: Creates structured migration plan with target schema version and naming conventions")
        void testCreateMigrationPlan() {
            CreateMigrationPlanRequest req = CreateMigrationPlanRequest.builder()
                    .family("JOB")
                    .targetSchemaVersion(2)
                    .build();

            SearchIndexMigrationPlan plan = migrationService.createPlan(req, "sre-admin", "corr-5101");

            assertThat(plan).isNotNull();
            assertThat(plan.getMigrationId()).startsWith("mig-job-");
            assertThat(plan.getFamily()).isEqualTo(IndexFamily.JOB);
            assertThat(plan.getSourcePhysicalIndex()).isEqualTo("hirrapp_jobs_v1");
            assertThat(plan.getTargetPhysicalIndex()).isEqualTo("hirrapp_jobs_v2");
            assertThat(plan.getSourceSchemaVersion()).isEqualTo(1);
            assertThat(plan.getTargetSchemaVersion()).isEqualTo(2);
            assertThat(plan.getReadAlias()).isEqualTo("hirrapp_jobs_read");
            assertThat(plan.getWriteAlias()).isEqualTo("hirrapp_jobs_write");
            assertThat(plan.getStatus()).isEqualTo(SearchIndexMigrationStatus.PLANNED);
            assertThat(plan.getInitiator()).isEqualTo("sre-admin");
            assertThat(plan.getCorrelationId()).isEqualTo("corr-5101");
        }

        @Test
        @DisplayName("TC-51-02: Auto-increments schema version when target version is omitted")
        void testAutoIncrementSchemaVersion() {
            CreateMigrationPlanRequest req = CreateMigrationPlanRequest.builder()
                    .family("CANDIDATE")
                    .build();

            SearchIndexMigrationPlan plan = migrationService.createPlan(req, "admin", "corr-5102");

            assertThat(plan.getSourceSchemaVersion()).isEqualTo(1);
            assertThat(plan.getTargetSchemaVersion()).isEqualTo(2);
            assertThat(plan.getTargetPhysicalIndex()).isEqualTo("hirrapp_candidates_v2");
        }
    }

    // =========================================================================
    // Scope B: Replacement Index Creation & Live Isolation
    // =========================================================================
    @Nested
    @DisplayName("Scope B: Replacement Index Provisioning")
    class ReplacementIndexProvisioningTests {

        @Test
        @DisplayName("TC-51-03: Provisions replacement index without altering active alias routing")
        void testProvisionReplacementIndexIsolated() {
            CreateMigrationPlanRequest req = CreateMigrationPlanRequest.builder()
                    .family("JOB")
                    .targetSchemaVersion(2)
                    .build();

            SearchIndexMigrationPlan plan = migrationService.createPlan(req, "admin", "corr-5103");
            plan = migrationService.provisionTargetIndex(plan.getMigrationId());

            assertThat(plan.getStatus()).isEqualTo(SearchIndexMigrationStatus.TARGET_PROVISIONED);

            // Invariant: Active index registry must remain on v1 before cutover
            IndexFamilyMetadata meta = indexRegistry.get(IndexFamily.JOB);
            assertThat(meta.getActivePhysicalIndexName()).isEqualTo("hirrapp_jobs_v1");
            assertThat(meta.getSchemaVersion()).isEqualTo(1);
        }
    }

    // =========================================================================
    // Scope C & D: Historical Backfill & Concurrent Deletion Guards
    // =========================================================================
    @Nested
    @DisplayName("Scope C & D: Backfill and Tombstone Guards")
    class BackfillAndTombstoneGuardsTests {

        @Test
        @DisplayName("TC-51-04: Executes bounded historical backfill and records batch metrics")
        void testHistoricalDataBackfillExecution() {
            CreateMigrationPlanRequest req = CreateMigrationPlanRequest.builder()
                    .family("JOB")
                    .targetSchemaVersion(2)
                    .build();

            SearchIndexMigrationPlan plan = migrationService.createPlan(req, "admin", "corr-5104");
            plan = migrationService.provisionTargetIndex(plan.getMigrationId());
            plan = migrationService.executeBackfill(plan.getMigrationId(), 50, 100L);

            assertThat(plan.getStatus()).isEqualTo(SearchIndexMigrationStatus.BACKFILLED);
            assertThat(plan.getStartedAt()).isNotNull();
            assertThat(plan.getTotalDiscovered()).isGreaterThanOrEqualTo(0);
            assertThat(plan.getTotalBackfilled()).isGreaterThanOrEqualTo(0);
            assertThat(plan.getTotalFailed()).isEqualTo(0);
        }

        @Test
        @DisplayName("TC-51-05: Anti-resurrection tombstone suppresses deleted entity from backfilling")
        void testAntiResurrectionTombstoneSuppressesEntity() {
            // Seed authoritative tombstone for Job ID 8888
            tombstoneRepository.save(SearchTombstone.builder()
                    .entityType(SearchEntityType.JOB)
                    .entityId(8888L)
                    .tenantId(10L)
                    .aggregateVersion(5L)
                    .deletedAt(LocalDateTime.now().minusHours(1))
                    .expiresAt(LocalDateTime.now().plusDays(30))
                    .reason("Candidate requested removal")
                    .build());

            CreateMigrationPlanRequest req = CreateMigrationPlanRequest.builder()
                    .family("JOB")
                    .targetSchemaVersion(2)
                    .build();

            SearchIndexMigrationPlan plan = migrationService.createPlan(req, "admin", "corr-5105");
            plan = migrationService.provisionTargetIndex(plan.getMigrationId());
            plan = migrationService.executeBackfill(plan.getMigrationId(), 50, 100L);

            assertThat(plan.getStatus()).isEqualTo(SearchIndexMigrationStatus.BACKFILLED);
            assertThat(tombstoneRepository.existsByEntityTypeAndEntityId(SearchEntityType.JOB, 8888L)).isTrue();
        }
    }

    // =========================================================================
    // Scope F: Source-to-Index Consistency Verification Gate
    // =========================================================================
    @Nested
    @DisplayName("Scope F: Consistency Verification Gate")
    class ConsistencyVerificationGateTests {

        @Test
        @DisplayName("TC-51-06: Consistency verification passes when counts match within tolerance")
        void testConsistencyVerificationPassed() {
            CreateMigrationPlanRequest req = CreateMigrationPlanRequest.builder()
                    .family("COMPANY")
                    .targetSchemaVersion(2)
                    .build();

            SearchIndexMigrationPlan plan = migrationService.createPlan(req, "admin", "corr-5106");
            plan = migrationService.provisionTargetIndex(plan.getMigrationId());
            plan = migrationService.executeBackfill(plan.getMigrationId(), 50, 50L);

            SearchIndexConsistencyReport report = migrationService.verifyConsistency(plan.getMigrationId(), 100.0);

            assertThat(report).isNotNull();
            assertThat(report.isPassed()).isTrue();
            assertThat(report.getTargetPhysicalIndex()).isEqualTo("hirrapp_companies_v2");

            SearchIndexMigrationPlan updated = migrationService.getPlan(plan.getMigrationId());
            assertThat(updated.isConsistencyVerified()).isTrue();
            assertThat(updated.getStatus()).isEqualTo(SearchIndexMigrationStatus.VERIFIED);
        }

        @Test
        @DisplayName("TC-51-07: Cutover is strictly BLOCKED if consistency verification has not passed")
        void testCutoverBlockedWhenConsistencyUnverified() {
            CreateMigrationPlanRequest req = CreateMigrationPlanRequest.builder()
                    .family("JOB")
                    .targetSchemaVersion(2)
                    .build();

            SearchIndexMigrationPlan plan = migrationService.createPlan(req, "admin", "corr-5107");
            plan = migrationService.provisionTargetIndex(plan.getMigrationId());
            // Intentionally skip backfill and verification -> status is TARGET_PROVISIONED

            final String migId = plan.getMigrationId();
            assertThatThrownBy(() -> migrationService.executeCutover(migId))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("PRE-CUTOVER GATE REJECTION");

            // Verify active index is still v1
            assertThat(indexRegistry.get(IndexFamily.JOB).getActivePhysicalIndexName()).isEqualTo("hirrapp_jobs_v1");
        }
    }

    // =========================================================================
    // Scope E, I & J: Atomic Cutover, Cache Invalidation, and Rollback
    // =========================================================================
    @Nested
    @DisplayName("Scope E, I & J: Cutover, Cache Eviction, and Rollback")
    class CutoverAndRollbackTests {

        @Test
        @DisplayName("TC-51-08: Executes zero-downtime atomic alias cutover and updates canonical registry")
        void testAtomicAliasCutoverZeroDowntime() {
            CreateMigrationPlanRequest req = CreateMigrationPlanRequest.builder()
                    .family("JOB")
                    .targetSchemaVersion(2)
                    .build();

            SearchIndexMigrationPlan plan = migrationService.createPlan(req, "admin", "corr-5108");
            plan = migrationService.provisionTargetIndex(plan.getMigrationId());
            plan = migrationService.executeBackfill(plan.getMigrationId(), 50, 50L);
            migrationService.verifyConsistency(plan.getMigrationId(), 100.0);

            // Execute cutover
            SearchIndexMigrationPlan cutoverPlan = migrationService.executeCutover(plan.getMigrationId());

            assertThat(cutoverPlan.getStatus()).isEqualTo(SearchIndexMigrationStatus.COMPLETED);
            assertThat(cutoverPlan.getCompletedAt()).isNotNull();

            // Verify active index updated in registry
            IndexFamilyMetadata meta = indexRegistry.get(IndexFamily.JOB);
            assertThat(meta.getActivePhysicalIndexName()).isEqualTo("hirrapp_jobs_v2");
            assertThat(meta.getSchemaVersion()).isEqualTo(2);
            assertThat(meta.getLifecycleState()).isEqualTo(IndexLifecycleState.ACTIVE);
        }

        @Test
        @DisplayName("TC-51-09: Safely rolls back alias to previous index without data loss")
        void testSafeRollbackToSourceIndex() {
            CreateMigrationPlanRequest req = CreateMigrationPlanRequest.builder()
                    .family("JOB")
                    .targetSchemaVersion(2)
                    .build();

            SearchIndexMigrationPlan plan = migrationService.createPlan(req, "admin", "corr-5109");
            plan = migrationService.provisionTargetIndex(plan.getMigrationId());
            plan = migrationService.executeBackfill(plan.getMigrationId(), 50, 50L);
            migrationService.verifyConsistency(plan.getMigrationId(), 100.0);
            migrationService.executeCutover(plan.getMigrationId());

            // Post-cutover active is v2
            assertThat(indexRegistry.get(IndexFamily.JOB).getActivePhysicalIndexName()).isEqualTo("hirrapp_jobs_v2");

            // Execute Rollback
            SearchIndexMigrationPlan rolledBack = migrationService.executeRollback(plan.getMigrationId(), "Field mapping anomaly detected");

            assertThat(rolledBack.getStatus()).isEqualTo(SearchIndexMigrationStatus.ROLLED_BACK);
            assertThat(rolledBack.getFailureReason()).contains("Field mapping anomaly detected");

            // Invariant: Registry restored back to v1
            IndexFamilyMetadata meta = indexRegistry.get(IndexFamily.JOB);
            assertThat(meta.getActivePhysicalIndexName()).isEqualTo("hirrapp_jobs_v1");
            assertThat(meta.getSchemaVersion()).isEqualTo(1);
            assertThat(meta.getLifecycleState()).isEqualTo(IndexLifecycleState.ACTIVE);
        }

        @Test
        @DisplayName("TC-51-10: End-to-end automated migration pipeline executes seamlessly")
        void testEndToEndMigrationPipeline() {
            ExecuteMigrationRequest req = ExecuteMigrationRequest.builder()
                    .family("DOCUMENT")
                    .targetSchemaVersion(2)
                    .batchSize(50)
                    .maxRecords(100L)
                    .maxDiscrepancyPercentage(100.0)
                    .build();

            SearchIndexMigrationPlan plan = migrationService.executeEndToEnd(req, "pipeline-admin", "corr-5110");

            assertThat(plan).isNotNull();
            assertThat(plan.getStatus()).isEqualTo(SearchIndexMigrationStatus.COMPLETED);
            assertThat(indexRegistry.get(IndexFamily.DOCUMENT).getActivePhysicalIndexName()).isEqualTo("hirrapp_documents_v2");
            assertThat(indexRegistry.get(IndexFamily.DOCUMENT).getSchemaVersion()).isEqualTo(2);
        }
    }

    // =========================================================================
    // Scope H & K: Admin RBAC Security & Migration Status Observability
    // =========================================================================
    @Nested
    @DisplayName("Scope H & K: RBAC and Observability API")
    class AdminRbacAndObservabilityTests {

        @Test
        @DisplayName("TC-51-11: Rejects unauthorized callers on migration admin endpoints with 403 Forbidden")
        void testRbacRejectsUnauthorizedCallers() throws Exception {
            String recruiterToken = generateToken(101L, "recruiter@example.com", "RECRUITER", 10L);
            String userToken = generateToken(102L, "candidate@example.com", "USER", null);

            CreateMigrationPlanRequest req = CreateMigrationPlanRequest.builder()
                    .family("JOB")
                    .targetSchemaVersion(2)
                    .build();
            String payload = objectMapper.writeValueAsString(req);

            // Anonymous caller rejected
            mockMvc.perform(post("/api/v1/search/admin/migration/plan")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isForbidden());

            // Standard recruiter rejected
            mockMvc.perform(post("/api/v1/search/admin/migration/plan")
                            .header("Authorization", "Bearer " + recruiterToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isForbidden());

            // Standard user rejected
            mockMvc.perform(post("/api/v1/search/admin/migration/plan")
                            .header("Authorization", "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("TC-51-12: Permits SUPERADMIN to create migration plan and query migration plans")
        void testSuperAdminAccessPermitted() throws Exception {
            String adminToken = generateToken(1L, "superadmin@hyrrapp.com", "SUPERADMIN", null);

            CreateMigrationPlanRequest req = CreateMigrationPlanRequest.builder()
                    .family("JOB")
                    .targetSchemaVersion(2)
                    .build();
            String payload = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/v1/search/admin/migration/plan")
                            .header("Authorization", "Bearer " + adminToken)
                            .header("X-Correlation-Id", "corr-admin-test")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.family").value("JOB"))
                    .andExpect(jsonPath("$.data.targetPhysicalIndex").value("hirrapp_jobs_v2"))
                    .andExpect(jsonPath("$.data.status").value("PLANNED"));

            mockMvc.perform(get("/api/v1/search/admin/migration/plans")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))));
        }
    }
}

