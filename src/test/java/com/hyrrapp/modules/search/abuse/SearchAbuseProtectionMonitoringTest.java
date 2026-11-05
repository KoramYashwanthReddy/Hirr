package com.hyrrapp.modules.search.abuse;

import com.hyrrapp.config.RateLimitService.RateLimitResult;
import com.hyrrapp.modules.search.abuse.dto.SearchAbuseDtos.*;
import com.hyrrapp.modules.search.abuse.engine.SearchAbuseDetectionEngine;
import com.hyrrapp.modules.search.abuse.service.SearchAbuseProtectionService;
import com.hyrrapp.modules.search.abuse.service.impl.SearchAbuseProtectionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("HUSP Module 84 — Search Abuse Detection and Intelligent Query Protection Tests")
class SearchAbuseProtectionMonitoringTest {

    private SearchAbuseDetectionEngine engine;
    private SearchAbuseProtectionService service;

    @BeforeEach
    void setUp() {
        engine = new SearchAbuseDetectionEngine();
        service = new SearchAbuseProtectionServiceImpl(engine, null);
    }

    @Test
    @DisplayName("1. Normal legitimate search query passes security complexity validation")
    void testQueryComplexitySecurityValidation_NormalQuery() {
        QuerySecurityValidationRequestDto req = QuerySecurityValidationRequestDto.builder()
                .query("Senior Backend Engineer Java AWS")
                .pageSize(20)
                .pageNumber(0)
                .searchCategory("JOB")
                .actorId("usr_42")
                .clientIp("127.0.0.1")
                .build();

        QuerySecurityValidationResultDto result = service.validateQuerySecurity(req);
        assertTrue(result.isAllowed());
        assertEquals(SearchAbuseRiskLevel.NORMAL, result.getRiskLevel());
        assertEquals(SearchEnforcementAction.ALLOW, result.getRecommendedAction());
        assertEquals(0, result.getFlaggedViolations().size());
        assertTrue(result.getComplexityScore() < 50);
    }

    @Test
    @DisplayName("2. Deeply nested Boolean expression is rejected as computational abuse")
    void testQueryComplexitySecurityValidation_PathologicalNesting() {
        String deepQuery = "((((((((Java OR Kotlin) AND Spring) OR Quarkus) AND AWS) OR GCP) AND Microservices) OR Kubernetes) AND Docker)";
        QuerySecurityValidationRequestDto req = QuerySecurityValidationRequestDto.builder()
                .query(deepQuery)
                .pageSize(20)
                .pageNumber(0)
                .searchCategory("PEOPLE")
                .actorId("usr_attacker_1")
                .clientIp("198.51.100.1")
                .build();

        QuerySecurityValidationResultDto result = service.validateQuerySecurity(req);
        assertFalse(result.isAllowed());
        assertTrue(result.getAstDepth() > 6);
        assertTrue(result.getFlaggedViolations().stream().anyMatch(v -> v.contains("Boolean nesting depth")));
        assertNotNull(result.getRecommendedAlternative());
    }

    @Test
    @DisplayName("3. Excessive wildcards query is throttled to prevent full index scanning")
    void testQueryComplexitySecurityValidation_ExcessiveWildcards() {
        String wildQuery = "eng* dev* soft* lead* tech* sr* prin* java*";
        QuerySecurityValidationRequestDto req = QuerySecurityValidationRequestDto.builder()
                .query(wildQuery)
                .pageSize(20)
                .pageNumber(0)
                .searchCategory("JOB")
                .actorId("usr_attacker_2")
                .clientIp("198.51.100.2")
                .build();

        QuerySecurityValidationResultDto result = service.validateQuerySecurity(req);
        assertFalse(result.isAllowed());
        assertTrue(result.getWildcardCount() > 5);
        assertTrue(result.getFlaggedViolations().stream().anyMatch(v -> v.contains("Wildcard count")));
    }

    @Test
    @DisplayName("4. Oversized page requests and deep window traversal are rejected")
    void testPaginationValidation_DeepWindowAndOversizedPage() {
        // Test oversized page
        QuerySecurityValidationRequestDto req1 = QuerySecurityValidationRequestDto.builder()
                .query("Software Engineer")
                .pageSize(500)
                .pageNumber(0)
                .searchCategory("PEOPLE")
                .actorId("usr_scraper_1")
                .clientIp("198.51.100.3")
                .build();

        QuerySecurityValidationResultDto result1 = service.validateQuerySecurity(req1);
        assertFalse(result1.isAllowed());
        assertTrue(result1.getFlaggedViolations().stream().anyMatch(v -> v.contains("Requested page size")));

        // Test deep pagination window
        QuerySecurityValidationRequestDto req2 = QuerySecurityValidationRequestDto.builder()
                .query("Software Engineer")
                .pageSize(100)
                .pageNumber(150) // offset 15,000 exceeds 10,000 ceiling
                .searchCategory("PEOPLE")
                .actorId("usr_scraper_2")
                .clientIp("198.51.100.4")
                .build();

        QuerySecurityValidationResultDto result2 = service.validateQuerySecurity(req2);
        assertFalse(result2.isAllowed());
        assertTrue(result2.getFlaggedViolations().stream().anyMatch(v -> v.contains("deep pagination")));
    }

    @Test
    @DisplayName("5. Rapid sequential pagination patterns trigger automated scraping detection")
    void testScrapingVelocityDetection_RapidSequentialPagination() {
        String ip = "192.0.2.99";
        String actor = "scraper_bot";

        // Simulate rapid sequential pagination 0, 1, 2, ... 22
        QuerySecurityValidationResultDto lastResult = null;
        for (int p = 0; p <= 22; p++) {
            QuerySecurityValidationRequestDto req = QuerySecurityValidationRequestDto.builder()
                    .query("Java")
                    .pageSize(20)
                    .pageNumber(p)
                    .searchCategory("PEOPLE")
                    .actorId(actor)
                    .clientIp(ip)
                    .build();
            lastResult = service.validateQuerySecurity(req);
        }

        assertNotNull(lastResult);
        assertFalse(lastResult.isAllowed());
        assertEquals(SearchAbuseRiskLevel.HIGH_RISK, lastResult.getRiskLevel());
        assertEquals(SearchEnforcementAction.TEMPORARY_RESTRICTION, lastResult.getRecommendedAction());
        assertTrue(lastResult.getFlaggedViolations().stream().anyMatch(v -> v.contains("scraping")));
    }

    @Test
    @DisplayName("6. Endpoint-specific rate limiting protects suggestions, exports, and candidate discovery")
    void testRateLimitEvaluation_Endpoints() {
        String actor = "test_user_rate";
        String ip = "10.0.0.1";

        // Candidate discovery (limit: 60/min)
        RateLimitResult res1 = service.checkSearchRateLimit("CANDIDATE", actor, ip, 101L);
        assertTrue(res1.allowed());
        assertEquals(60, res1.limit());

        // Suggestions (limit: 120/min)
        RateLimitResult res2 = service.checkSearchRateLimit("SUGGESTION", actor, ip, 101L);
        assertTrue(res2.allowed());
        assertEquals(120, res2.limit());

        // Exports (limit: 10/min)
        for (int i = 0; i < 10; i++) {
            RateLimitResult exportRes = service.checkSearchRateLimit("EXPORT", actor, ip, 101L);
            assertTrue(exportRes.allowed());
        }

        // 11th export should be throttled
        RateLimitResult throttledRes = service.checkSearchRateLimit("EXPORT", actor, ip, 101L);
        assertFalse(throttledRes.allowed());
        assertEquals(10, throttledRes.limit());
        assertEquals(0, throttledRes.remaining());
    }

    @Test
    @DisplayName("7. Administrative restriction lifecycle and unblocking functions correctly")
    void testRestrictionLifecycle_CreateAndRelease() {
        String actor = "bad_actor_99";
        String ip = "198.51.100.99";

        assertFalse(service.isRestricted(actor, ip, "ALL_SEARCH"));

        CreateRestrictionRequestDto createReq = CreateRestrictionRequestDto.builder()
                .actorId(actor)
                .clientIp(ip)
                .tenantId(200L)
                .scope("ALL_SEARCH")
                .reason("Confirmed automated candidate harvesting")
                .action(SearchEnforcementAction.BLOCK)
                .durationMinutes(30)
                .build();

        SearchRestrictionDto restriction = service.createRestriction(createReq, "SuperAdminAlice");
        assertNotNull(restriction.getRestrictionId());
        assertTrue(restriction.isActive());
        assertTrue(service.isRestricted(actor, ip, "ALL_SEARCH"));

        // Release restriction
        boolean released = service.releaseRestriction(restriction.getRestrictionId(), "SuperAdminAlice");
        assertTrue(released);
        assertFalse(service.isRestricted(actor, ip, "ALL_SEARCH"));
    }

    @Test
    @DisplayName("8. Overview telemetry aggregates security metrics and incident breakdowns")
    void testServiceOverviewTelemetry() {
        SearchAbuseOverviewDto overview = service.getAbuseOverview();
        assertNotNull(overview);
        assertTrue(overview.getTotalRequestsEvaluated() > 0);
        assertTrue(overview.getRecentIncidents().size() >= 3);
        assertNotNull(overview.getRiskBreakdown());
        assertNotNull(overview.getCategoryBreakdown());
        assertNotNull(overview.getActiveRules());
        assertNotNull(overview.getRedisStatus());
    }
}

