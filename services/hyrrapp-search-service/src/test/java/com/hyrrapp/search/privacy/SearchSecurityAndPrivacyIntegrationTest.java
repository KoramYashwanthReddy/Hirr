package com.hyrrapp.search.privacy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.search.kafka.HuspKafkaTopicCatalog;
import com.hyrrapp.common.search.outbox.SearchOutboxAction;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.history.SearchHistoryService;
import com.hyrrapp.search.ingestion.SearchIngestionResult;
import com.hyrrapp.search.ingestion.SearchIngestionWorker;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.model.RecentSearchHistory;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.repository.PopularSearchQueryRepository;
import com.hyrrapp.search.repository.RecentSearchHistoryRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 44 — Search Security, Privacy, and Data Deletion Integration Tests")
class SearchSecurityAndPrivacyIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private SearchDataDeletionService deletionService;

    @Autowired
    private SearchTombstoneRepository tombstoneRepository;

    @Autowired
    private JobSearchProjectionRepository jobRepository;

    @Autowired
    private CandidateSearchProjectionRepository candidateRepository;

    @Autowired
    private RecentSearchHistoryRepository recentSearchHistoryRepository;

    @Autowired
    private PopularSearchQueryRepository popularSearchQueryRepository;

    @Autowired
    private SearchHistoryService searchHistoryService;

    @Autowired
    private SearchIngestionWorker ingestionWorker;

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

        cacheService.clearAll();
        jobRepository.deleteAll();
        candidateRepository.deleteAll();
        recentSearchHistoryRepository.deleteAll();
        popularSearchQueryRepository.deleteAll();
        tombstoneRepository.deleteAll();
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

    @Test
    @DisplayName("AC-01 & AC-02: Candidate Search Data Minimization & Role Authorization Enforcement")
    void testCandidateSearchDataMinimizationAndRoleSecurity() throws Exception {
        // Seed candidate profile
        candidateRepository.save(CandidateSearchProjection.builder()
                .id(901L)
                .userId(555L)
                .fullName("Alice Candidate")
                .headline("Staff Security Engineer")
                .location("Seattle, WA")
                .skills("Java, Application Security, OAuth2")
                .experienceYears(10)
                .currentCompany("CyberCorp")
                .avatarUrl("https://cdn.hyrrapp.com/avatars/alice.png")
                .publicProfile(true)
                .searchable(true)
                .updatedAt(LocalDateTime.now())
                .build());

        // 1. Unauthenticated request to /api/v1/search/candidates must be rejected (401 or 403)
        mockMvc.perform(get("/api/v1/search/candidates")
                        .param("q", "Security"))
                .andExpect(status().isForbidden());

        // 2. Candidate role (ROLE_CANDIDATE) must be rejected with 403 Forbidden
        String candidateToken = generateToken(555L, "alice@candidate.com", "CANDIDATE", null);
        mockMvc.perform(get("/api/v1/search/candidates")
                        .header("Authorization", "Bearer " + candidateToken)
                        .param("q", "Security"))
                .andExpect(status().isForbidden());

        // 3. Recruiter role (ROLE_RECRUITER) must be permitted, and results must not expose private PII
        String recruiterToken = generateToken(101L, "recruiter@hyrr.com", "RECRUITER", 10L);
        mockMvc.perform(get("/api/v1/search/candidates")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .param("q", "Security"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].fullName").value("Alice Candidate"))
                .andExpect(jsonPath("$.data.items[0].headline").value("Staff Security Engineer"))
                .andExpect(jsonPath("$.data.items[0].email").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].phone").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].ssn").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].salaryExpectation").doesNotExist());
    }

    @Test
    @DisplayName("AC-03 & AC-04: Privacy Ingestion & Popular Search Aggregation PII Filtering")
    void testPopularSearchAggregationPiiFiltering() {
        // Record non-PII search
        searchHistoryService.recordSearch(1L, 10L, "Kubernetes Architect", "JOBS");
        assertThat(popularSearchQueryRepository.count()).isEqualTo(1);

        // Record search containing email PII -> MUST NOT enter popular query aggregations
        searchHistoryService.recordSearch(1L, 10L, "candidate.contact@gmail.com", "JOBS");
        assertThat(popularSearchQueryRepository.findByNormalizedQueryAndCategoryAndTenantId(
                "candidate.contact@gmail.com", "JOBS", 10L)).isEmpty();

        // Record search containing phone PII -> MUST NOT enter popular query aggregations
        searchHistoryService.recordSearch(1L, 10L, "+1-555-432-1098", "CANDIDATE");
        assertThat(popularSearchQueryRepository.findByNormalizedQueryAndCategoryAndTenantId(
                "+1-555-432-1098", "CANDIDATE", 10L)).isEmpty();
    }

    @Test
    @DisplayName("AC-05 & AC-06: Authoritative Deletion & Anti-Resurrection Tombstone Protection")
    void testAuthoritativeDeletionAndTombstoneAntiResurrection() {
        // 1. Seed job
        jobRepository.save(JobSearchProjection.builder()
                .id(301L)
                .title("Distributed Systems Engineer")
                .companyName("Hyrr Systems")
                .companyId(10L)
                .status("ACTIVE")
                .postedAt(LocalDateTime.now())
                .build());

        assertThat(jobRepository.existsById(301L)).isTrue();

        // 2. Authoritative deletion with version 3
        DeletionOutcome outcome = deletionService.deleteEntity(
                SearchEntityType.JOB, 301L, 10L, 3L, "JOB_REQUISITION_DELETED"
        );

        assertThat(outcome.isProjectionDeleted()).isTrue();
        assertThat(jobRepository.existsById(301L)).isFalse();
        assertThat(tombstoneRepository.existsByEntityTypeAndEntityId(SearchEntityType.JOB, 301L)).isTrue();

        // 3. Stale Kafka update event with version 2 arrives (out-of-order replay)
        String stalePayload = "{\"eventId\":\"evt-stale-replay-001\",\"aggregateId\":\"301\",\"aggregateType\":\"JOB_POSTING\"," +
                "\"aggregateVersion\":2,\"action\":\"UPDATED\",\"tenantId\":\"10\"," +
                "\"occurredAt\":\"2026-11-01T20:00:00Z\",\"payload\":{\"title\":\"Distributed Systems Engineer\",\"status\":\"ACTIVE\"}}";

        ConsumerRecord<String, String> staleRecord = new ConsumerRecord<>(
                HuspKafkaTopicCatalog.TOPIC_JOBS, 0, 50L, "10:301", stalePayload
        );
        staleRecord.headers().add(new RecordHeader(HuspKafkaTopicCatalog.HEADER_EVENT_ID, "evt-stale-replay-001".getBytes(StandardCharsets.UTF_8)));
        staleRecord.headers().add(new RecordHeader(HuspKafkaTopicCatalog.HEADER_TENANT_ID, "10".getBytes(StandardCharsets.UTF_8)));
        staleRecord.headers().add(new RecordHeader(HuspKafkaTopicCatalog.HEADER_AGGREGATE_TYPE, "JOB_POSTING".getBytes(StandardCharsets.UTF_8)));
        staleRecord.headers().add(new RecordHeader(HuspKafkaTopicCatalog.HEADER_AGGREGATE_ID, "301".getBytes(StandardCharsets.UTF_8)));

        SearchIngestionResult result = ingestionWorker.processEvent(staleRecord);

        // Verify that the stale event was blocked by the tombstone guard and job was NOT resurrected
        assertThat(result).isEqualTo(SearchIngestionResult.SUCCESS_SKIPPED_DUPLICATE);
        assertThat(jobRepository.existsById(301L)).isFalse();
    }

    @Test
    @DisplayName("AC-07 & AC-08: GDPR User Erasure via Admin Privacy API")
    void testUserPrivacyPurgeViaAdminApi() throws Exception {
        // Seed user search history
        searchHistoryService.recordSearch(888L, null, "Frontend Engineer", "ALL");
        searchHistoryService.recordSearch(888L, null, "React Developer", "ALL");
        assertThat(recentSearchHistoryRepository.countByUserId(888L)).isEqualTo(2);

        // Seed candidate profile for user 888
        candidateRepository.save(CandidateSearchProjection.builder()
                .id(888L)
                .userId(888L)
                .fullName("Bob Candidate")
                .publicProfile(true)
                .searchable(true)
                .build());
        assertThat(candidateRepository.findByUserId(888L)).isPresent();

        // Admin token
        String adminToken = generateToken(1L, "admin@hyrr.com", "ADMIN", null);

        // Call admin GDPR purge
        mockMvc.perform(post("/api/v1/search/admin/privacy/purge/user/888")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("reason", "USER_GDPR_RIGHT_TO_ERASURE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.userId").value(888))
                .andExpect(jsonPath("$.data.searchHistoryPurged").value(true))
                .andExpect(jsonPath("$.data.candidateProfileDeleted").value(true))
                .andExpect(jsonPath("$.data.auditReference").value(startsWith("GDPR-PURGE-")));

        // Verify history and candidate profile are completely removed
        assertThat(recentSearchHistoryRepository.countByUserId(888L)).isEqualTo(0);
        assertThat(candidateRepository.findByUserId(888L)).isEmpty();
    }

    @Test
    @DisplayName("AC-09 & AC-10: Tenant Search Data Purge via Admin Privacy API")
    void testTenantSearchPurgeViaAdminApi() throws Exception {
        // Seed jobs for tenant 42
        jobRepository.save(JobSearchProjection.builder().id(401L).title("Job 1").companyName("Tenant 42 Corp").companyId(42L).status("ACTIVE").build());
        jobRepository.save(JobSearchProjection.builder().id(402L).title("Job 2").companyName("Tenant 42 Corp").companyId(42L).status("ACTIVE").build());
        // Seed job for another tenant 99
        jobRepository.save(JobSearchProjection.builder().id(501L).title("Job Other").companyName("Other Corp").companyId(99L).status("ACTIVE").build());

        String adminToken = generateToken(1L, "admin@hyrr.com", "ADMIN", null);

        mockMvc.perform(post("/api/v1/search/admin/privacy/purge/tenant/42")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("reason", "TENANT_ACCOUNT_TERMINATION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.tenantId").value(42))
                .andExpect(jsonPath("$.data.deletedJobsCount").value(2));

        assertThat(jobRepository.findByCompanyId(42L)).isEmpty();
        assertThat(jobRepository.existsById(501L)).isTrue(); // Other tenant preserved
    }

    @Test
    @DisplayName("AC-11: Privileged Admin Privacy API Authorization Boundary")
    void testAdminPrivacyApiAccessControl() throws Exception {
        // 1. Unauthenticated caller is rejected (401 or 403)
        mockMvc.perform(post("/api/v1/search/admin/privacy/purge/user/100"))
                .andExpect(status().isForbidden());

        // 2. Candidate caller is rejected (403)
        String candidateToken = generateToken(100L, "cand@test.com", "CANDIDATE", null);
        mockMvc.perform(post("/api/v1/search/admin/privacy/purge/user/100")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        // 3. Recruiter caller is rejected (403)
        String recruiterToken = generateToken(101L, "rec@test.com", "RECRUITER", 10L);
        mockMvc.perform(post("/api/v1/search/admin/privacy/purge/user/100")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isForbidden());
    }
}

