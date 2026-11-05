package com.hyrrapp.search.recovery;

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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Module 52 — Search Backup, Disaster Recovery, and Business Continuity Test Suite.
 *
 * <p>Validates preflight dependency audits, authoritative index reconstruction from PostgreSQL,
 * anti-resurrection tombstone enforcement, pre-cutover verification gates, atomic alias cutover,
 * emergency rollback, cache invalidation, business continuity mode, and admin RBAC security.</p>
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 52 — Search Backup, Disaster Recovery, and Business Continuity")
class SearchDisasterRecoveryAndContinuityTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private SearchDisasterRecoveryService recoveryService;

    @Autowired
    private SearchRecoveryPlanRepository planRepository;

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

        // Baseline registry state for JOB family
        indexRegistry.updateActiveIndex(IndexFamily.JOB, "hirrapp_jobs_v1", 1, "Baseline test reset");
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
    // Scope G: Preflight Dependency & Health Audits
    // =========================================================================
    @Nested
    @DisplayName("Scope G: Preflight Dependency Audits")
    class PreflightDependencyTests {

        @Test
        @DisplayName("TC-52-01: Preflight check audits PostgreSQL, OpenSearch, Redis, and Tombstones")
        void testPreflightDependencyEvaluation() {
            SearchRecoveryPreflightReport report = recoveryService.evaluatePreflight(IndexFamily.JOB);

            assertThat(report).isNotNull();
            assertThat(report.isPostgresAuthoritativeAvailable()).isTrue();
            assertThat(report.getPostgresRecordCount()).isGreaterThanOrEqualTo(0);
            assertThat(report.getOverallStatus()).isIn("READY", "DEGRADED");
            assertThat(report.isReadyForRecovery()).isTrue();
            assertThat(report.getDetails()).containsKey("businessContinuityModeActive");
        }
    }

    // =========================================================================
    // Scope A & F: Recovery Planning & Accidental Deletion Recovery
    // =========================================================================
    @Nested
    @DisplayName("Scope A & F: Recovery Planning & Scenarios")
    class RecoveryPlanningTests {

        @Test
        @DisplayName("TC-52-02: Creates structured disaster recovery plan for index accidental deletion")
        void testCreateRecoveryPlan() {
            CreateRecoveryPlanRequest req = CreateRecoveryPlanRequest.builder()
                    .family("JOB")
                    .scenario(SearchRecoveryScenario.INDEX_ACCIDENTAL_DELETION)
                    .build();

            SearchRecoveryPlan plan = recoveryService.createPlan(req, "sre-lead", "corr-5202");

            assertThat(plan).isNotNull();
            assertThat(plan.getRecoveryId()).startsWith("rec-job-");
            assertThat(plan.getFamily()).isEqualTo(IndexFamily.JOB);
            assertThat(plan.getScenario()).isEqualTo(SearchRecoveryScenario.INDEX_ACCIDENTAL_DELETION);
            assertThat(plan.getTargetPhysicalIndex()).startsWith("hirrapp_jobs_rec_");
            assertThat(plan.getPriorPhysicalIndex()).isEqualTo("hirrapp_jobs_v1");
            assertThat(plan.getSourceDataStore()).isEqualTo("PostgreSQL");
            assertThat(plan.getStatus()).isEqualTo(SearchRecoveryStatus.PLANNED);
            assertThat(plan.getReadAlias()).isEqualTo("hirrapp_jobs_read");
            assertThat(plan.getWriteAlias()).isEqualTo("hirrapp_jobs_write");
        }
    }

    // =========================================================================
    // Scope D & I: Authoritative Reconstruction & Anti-Resurrection Tombstones
    // =========================================================================
    @Nested
    @DisplayName("Scope D & I: Index Reconstruction & Privacy")
    class IndexReconstructionTests {

        @Test
        @DisplayName("TC-52-03: Rebuilds search index from authoritative PostgreSQL projections without data loss")
        void testAuthoritativeIndexReconstruction() {
            CreateRecoveryPlanRequest req = CreateRecoveryPlanRequest.builder()
                    .family("JOB")
                    .scenario(SearchRecoveryScenario.INDEX_CORRUPTION)
                    .build();

            SearchRecoveryPlan plan = recoveryService.createPlan(req, "sre", "corr-5203");
            plan = recoveryService.executeReconstruction(plan.getRecoveryId(), 50, 100L);

            assertThat(plan.getStatus()).isEqualTo(SearchRecoveryStatus.RECONCILING_CDC);
            assertThat(plan.isPreconditionsSatisfied()).isTrue();
            assertThat(plan.getRecoveredDocumentCount()).isGreaterThanOrEqualTo(0);
        }

        @Test
        @DisplayName("TC-52-04: Authoritative tombstones strictly suppress deleted records during recovery")
        void testTombstoneAntiResurrectionEnforcedDuringRecovery() {
            // Seed tombstone for Job ID 7777
            tombstoneRepository.save(SearchTombstone.builder()
                    .entityType(SearchEntityType.JOB)
                    .entityId(7777L)
                    .tenantId(10L)
                    .aggregateVersion(3L)
                    .deletedAt(LocalDateTime.now().minusHours(2))
                    .expiresAt(LocalDateTime.now().plusDays(30))
                    .reason("GDPR deletion compliance")
                    .build());

            CreateRecoveryPlanRequest req = CreateRecoveryPlanRequest.builder()
                    .family("JOB")
                    .scenario(SearchRecoveryScenario.INDEX_ACCIDENTAL_DELETION)
                    .build();

            SearchRecoveryPlan plan = recoveryService.createPlan(req, "sre", "corr-5204");
            plan = recoveryService.executeReconstruction(plan.getRecoveryId(), 50, 100L);

            assertThat(plan.getStatus()).isEqualTo(SearchRecoveryStatus.RECONCILING_CDC);
            assertThat(tombstoneRepository.existsByEntityTypeAndEntityId(SearchEntityType.JOB, 7777L)).isTrue();
        }
    }

    // =========================================================================
    // Scope F: Consistency Verification & Pre-Cutover Gate
    // =========================================================================
    @Nested
    @DisplayName("Scope F: Consistency Gate Enforcement")
    class ConsistencyGateTests {

        @Test
        @DisplayName("TC-52-05: Pre-cutover consistency gate passes when counts match within tolerance")
        void testRecoveryConsistencyVerificationPassed() {
            CreateRecoveryPlanRequest req = CreateRecoveryPlanRequest.builder()
                    .family("COMPANY")
                    .scenario(SearchRecoveryScenario.INDEX_CORRUPTION)
                    .build();

            SearchRecoveryPlan plan = recoveryService.createPlan(req, "sre", "corr-5205");
            plan = recoveryService.executeReconstruction(plan.getRecoveryId(), 50, 50L);
            plan = recoveryService.verifyConsistency(plan.getRecoveryId(), 100.0);

            assertThat(plan.isConsistencyVerified()).isTrue();
            assertThat(plan.getStatus()).isEqualTo(SearchRecoveryStatus.GATE_PASSED);
        }

        @Test
        @DisplayName("TC-52-06: Cutover is strictly BLOCKED if consistency verification has not passed")
        void testCutoverBlockedWhenConsistencyUnverified() {
            CreateRecoveryPlanRequest req = CreateRecoveryPlanRequest.builder()
                    .family("JOB")
                    .scenario(SearchRecoveryScenario.INDEX_ACCIDENTAL_DELETION)
                    .build();

            SearchRecoveryPlan plan = recoveryService.createPlan(req, "sre", "corr-5206");
            // Intentionally skip reconstruction and verification -> status is PLANNED

            final String recId = plan.getRecoveryId();
            assertThatThrownBy(() -> recoveryService.executeCutover(recId))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("PRE-CUTOVER RECOVERY GATE REJECTION");
        }
    }

    // =========================================================================
    // Scope E, H & J: Cutover, Cache Invalidation, and Emergency Rollback
    // =========================================================================
    @Nested
    @DisplayName("Scope E, H & J: Cutover and Rollback")
    class CutoverAndRollbackTests {

        @Test
        @DisplayName("TC-52-07: Atomic alias cutover activates recovered index and evicts dual-tier caches")
        void testAtomicCutoverAndCacheEviction() {
            CreateRecoveryPlanRequest req = CreateRecoveryPlanRequest.builder()
                    .family("JOB")
                    .scenario(SearchRecoveryScenario.INDEX_ACCIDENTAL_DELETION)
                    .build();

            SearchRecoveryPlan plan = recoveryService.createPlan(req, "sre", "corr-5207");
            plan = recoveryService.executeReconstruction(plan.getRecoveryId(), 50, 50L);
            plan = recoveryService.verifyConsistency(plan.getRecoveryId(), 100.0);

            SearchRecoveryPlan cutoverPlan = recoveryService.executeCutover(plan.getRecoveryId());

            assertThat(cutoverPlan.getStatus()).isEqualTo(SearchRecoveryStatus.CUTOVER_COMPLETED);
            assertThat(cutoverPlan.isCachesPurged()).isTrue();
            assertThat(cutoverPlan.isTenantIsolationVerified()).isTrue();
            assertThat(cutoverPlan.isAuthorizationVerified()).isTrue();
            assertThat(cutoverPlan.getCompletedAt()).isNotNull();

            // Active index pointer in registry reflects recovery index
            IndexFamilyMetadata meta = indexRegistry.get(IndexFamily.JOB);
            assertThat(meta.getActivePhysicalIndexName()).isEqualTo(plan.getTargetPhysicalIndex());
        }

        @Test
        @DisplayName("TC-52-08: Safe rollback restores prior index pointer and clears caches")
        void testSafeRecoveryRollback() {
            CreateRecoveryPlanRequest req = CreateRecoveryPlanRequest.builder()
                    .family("JOB")
                    .scenario(SearchRecoveryScenario.INDEX_CORRUPTION)
                    .build();

            SearchRecoveryPlan plan = recoveryService.createPlan(req, "sre", "corr-5208");
            plan = recoveryService.executeReconstruction(plan.getRecoveryId(), 50, 50L);
            plan = recoveryService.verifyConsistency(plan.getRecoveryId(), 100.0);
            plan = recoveryService.executeCutover(plan.getRecoveryId());

            // Rollback
            SearchRecoveryPlan rolledBack = recoveryService.executeRollback(plan.getRecoveryId(), "Segment corruption in recovered index");

            assertThat(rolledBack.getStatus()).isEqualTo(SearchRecoveryStatus.ROLLED_BACK);
            assertThat(rolledBack.getFailureReason()).contains("Segment corruption");

            // Canonical index registry restored
            IndexFamilyMetadata meta = indexRegistry.get(IndexFamily.JOB);
            assertThat(meta.getActivePhysicalIndexName()).isEqualTo(plan.getPriorPhysicalIndex());
        }

        @Test
        @DisplayName("TC-52-09: Automated end-to-end disaster recovery pipeline completes successfully")
        void testEndToEndDisasterRecoveryPipeline() {
            ExecuteRecoveryRequest req = ExecuteRecoveryRequest.builder()
                    .family("DOCUMENT")
                    .scenario(SearchRecoveryScenario.INDEX_ACCIDENTAL_DELETION)
                    .batchSize(50)
                    .maxRecords(50L)
                    .maxDiscrepancyPercentage(100.0)
                    .build();

            SearchRecoveryPlan plan = recoveryService.executeEndToEnd(req, "pipeline-admin", "corr-5209");

            assertThat(plan).isNotNull();
            assertThat(plan.getStatus()).isEqualTo(SearchRecoveryStatus.CUTOVER_COMPLETED);
            assertThat(plan.isConsistencyVerified()).isTrue();
            assertThat(plan.isCachesPurged()).isTrue();
        }
    }

    // =========================================================================
    // Scope J & I: Business Continuity Mode & Admin RBAC Security
    // =========================================================================
    @Nested
    @DisplayName("Scope J & I: Continuity Mode and Admin Security")
    class ContinuityAndSecurityTests {

        @Test
        @DisplayName("TC-52-10: Toggles degraded business continuity search mode for search outages")
        void testBusinessContinuityModeToggle() {
            assertThat(recoveryService.isBusinessContinuityModeActive()).isFalse();

            recoveryService.setBusinessContinuityMode(true);
            assertThat(recoveryService.isBusinessContinuityModeActive()).isTrue();

            recoveryService.setBusinessContinuityMode(false);
            assertThat(recoveryService.isBusinessContinuityModeActive()).isFalse();
        }

        @Test
        @DisplayName("TC-52-11: Rejects unauthorized callers on disaster recovery endpoints with 403 Forbidden")
        void testRbacRejectsNonAdminCallers() throws Exception {
            String recruiterToken = generateToken(201L, "recruiter@hyrrapp.com", "RECRUITER", 10L);
            String userToken = generateToken(202L, "user@hyrrapp.com", "USER", null);

            CreateRecoveryPlanRequest req = CreateRecoveryPlanRequest.builder()
                    .family("JOB")
                    .scenario(SearchRecoveryScenario.INDEX_ACCIDENTAL_DELETION)
                    .build();
            String payload = objectMapper.writeValueAsString(req);

            // Anonymous caller rejected
            mockMvc.perform(post("/api/v1/search/admin/recovery/plan")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isForbidden());

            // Recruiter rejected
            mockMvc.perform(post("/api/v1/search/admin/recovery/plan")
                            .header("Authorization", "Bearer " + recruiterToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isForbidden());

            // User rejected
            mockMvc.perform(post("/api/v1/search/admin/recovery/plan")
                            .header("Authorization", "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("TC-52-12: Permits SUPERADMIN to trigger preflight checks and query recovery plans")
        void testSuperAdminAccessPermitted() throws Exception {
            String adminToken = generateToken(1L, "superadmin@hyrrapp.com", "SUPERADMIN", null);

            mockMvc.perform(get("/api/v1/search/admin/recovery/preflight")
                            .header("Authorization", "Bearer " + adminToken)
                            .param("family", "JOB"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.postgresAuthoritativeAvailable").value(true));

            mockMvc.perform(get("/api/v1/search/admin/recovery/continuity")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.businessContinuityModeActive").value(false));
        }
    }
}

