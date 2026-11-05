package com.hyrrapp.search.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.CompanySearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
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

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 18 — Unified Search API (POST /api/v1/search) Integration Tests")
class UnifiedSearchApiIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobSearchProjectionRepository jobRepository;

    @Autowired
    private CompanySearchProjectionRepository companyRepository;

    @Autowired
    private CandidateSearchProjectionRepository candidateRepository;

    @Autowired
    private DefaultUnifiedSearchExecutionAdapter executionAdapter;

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
        executionAdapter.setExecutionAvailable(true);

        jobRepository.deleteAll();
        companyRepository.deleteAll();
        candidateRepository.deleteAll();

        jobRepository.save(JobSearchProjection.builder()
                .id(501L)
                .title("Principal Distributed Systems Engineer")
                .companyName("Apex Cloud Systems")
                .companyId(10L)
                .location("Bengaluru, India")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .department("Platform")
                .skills("Java, Kafka, OpenSearch, PostgreSQL")
                .salaryMin(200000)
                .salaryMax(300000)
                .currency("INR")
                .description("Design resilient search and event streaming pipelines.")
                .status("ACTIVE")
                .postedAt(LocalDateTime.now().minusDays(1))
                .easyApply(true)
                .applicantCount(8)
                .build());

        companyRepository.save(CompanySearchProjection.builder()
                .id(10L)
                .name("Apex Cloud Systems")
                .industry("Enterprise Software")
                .location("Bengaluru, India")
                .description("Cloud native platform engineering.")
                .activeJobsCount(4)
                .verified(true)
                .status("ACTIVE")
                .build());

        candidateRepository.save(CandidateSearchProjection.builder()
                .id(10L)
                .userId(10L)
                .fullName("Ananya Sharma")
                .headline("Senior Search & Kafka Architect")
                .location("Bengaluru")
                .skills("Java, OpenSearch, Kafka, Spring Boot")
                .experienceYears(9)
                .currentCompany("Apex Cloud Systems")
                .publicProfile(true)
                .searchable(true)
                .build());

        candidateRepository.save(CandidateSearchProjection.builder()
                .id(11L)
                .userId(11L)
                .fullName("Private Candidate")
                .headline("Confidential Profile")
                .location("Mumbai")
                .skills("Java, Kafka")
                .experienceYears(7)
                .publicProfile(false)
                .searchable(false)
                .build());
    }

    @AfterEach
    void tearDown() {
        executionAdapter.setExecutionAvailable(true);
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
    @DisplayName("POST /api/v1/search executes validated multi-domain search for jobs and companies")
    void testPostUnifiedSearch_Success() throws Exception {
        UnifiedSearchRequest req = UnifiedSearchRequest.builder()
                .query("Apex")
                .entityTypes(List.of("job", "company"))
                .filters(List.of(
                        SearchFilterCriterion.builder().field("workMode").operator("EQ").value("REMOTE").build()
                ))
                .page(0)
                .size(10)
                .sort("relevance")
                .build();

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.executionStatus").value("SUCCESS"))
                .andExpect(jsonPath("$.data.query").value("Apex"))
                .andExpect(jsonPath("$.data.correlationId").isNotEmpty())
                .andExpect(jsonPath("$.data.totalCount").value(2))
                .andExpect(jsonPath("$.data.categories.jobs.total").value(1))
                .andExpect(jsonPath("$.data.categories.jobs.items[0].title").value("Principal Distributed Systems Engineer"))
                .andExpect(jsonPath("$.data.categories.companies.total").value(1))
                .andExpect(jsonPath("$.data.categories.companies.items[0].name").value("Apex Cloud Systems"));
    }

    @Test
    @DisplayName("POST /api/v1/search rejects blank query, unknown entityType, or invalid filter with HTTP 400 VALIDATION_ERROR")
    void testPostUnifiedSearch_ValidationErrors() throws Exception {
        UnifiedSearchRequest invalidReq = UnifiedSearchRequest.builder()
                .query("   ")
                .entityTypes(List.of("unknown_domain"))
                .page(-2)
                .size(999)
                .build();

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.data.query").exists())
                .andExpect(jsonPath("$.data.entityTypes").exists())
                .andExpect(jsonPath("$.data.page").exists())
                .andExpect(jsonPath("$.data.size").exists());
    }

    @Test
    @DisplayName("POST /api/v1/search rejects unrecognized top-level JSON DSL fields with HTTP 400")
    void testPostUnifiedSearch_RejectsUnrecognizedDslFields() throws Exception {
        String rawDslPayload = "{\"query\":\"Java\",\"_index\":\"hirrapp_jobs_v1\",\"rawDsl\":{\"match_all\":{}}}";

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rawDslPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.data.request", containsString("_index")));
    }

    @Test
    @DisplayName("POST /api/v1/search rejects malformed JSON body with HTTP 400 MALFORMED_JSON")
    void testPostUnifiedSearch_MalformedJson() throws Exception {
        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{bad-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("MALFORMED_JSON"));
    }

    @Test
    @DisplayName("POST /api/v1/search enforces role-based access control on CANDIDATE entity type")
    void testPostUnifiedSearch_CandidateDomainSecurity() throws Exception {
        UnifiedSearchRequest candidateReq = UnifiedSearchRequest.builder()
                .query("Kafka")
                .entityTypes(List.of("candidate"))
                .build();

        // 1. Unauthenticated caller -> 403 Forbidden
        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(candidateReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // 2. Authenticated CANDIDATE role -> 403 Forbidden
        String candidateToken = generateToken(200L, "cand@hyrr.com", "CANDIDATE", null);
        mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(candidateReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // 3. Authenticated RECRUITER role -> 200 OK (returns only public searchable candidate)
        String recruiterToken = generateToken(201L, "recruiter@apex.com", "RECRUITER", 10L);
        mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(candidateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.categories.candidates.total").value(1))
                .andExpect(jsonPath("$.data.categories.candidates.items[0].fullName").value("Ananya Sharma"));
    }

    @Test
    @DisplayName("POST /api/v1/search blocks client-supplied tenantId from overriding server-side principal tenant")
    void testPostUnifiedSearch_BlocksClientTenantOverride() throws Exception {
        String recruiterToken = generateToken(202L, "recruiter@apex.com", "RECRUITER", 10L);

        UnifiedSearchRequest spoofedTenantReq = UnifiedSearchRequest.builder()
                .query("Engineer")
                .entityTypes(List.of("job"))
                .tenantId(999L) // Attempts to spoof tenant 999 while authenticated under tenant 10!
                .build();

        mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(spoofedTenantReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("POST /api/v1/search returns HTTP 503 SEARCH_EXECUTION_UNAVAILABLE without fabricating results when domain retrieval or engine is not ready")
    void testPostUnifiedSearch_UnavailableExecutionReturns503() throws Exception {
        String recruiterToken = generateToken(203L, "recruiter@apex.com", "RECRUITER", 10L);

        // 1. Requesting 'document' entity type (registered in Module 06/10, retrieval scheduled for Module 20)
        UnifiedSearchRequest docReq = UnifiedSearchRequest.builder()
                .query("Resume")
                .entityTypes(List.of("document"))
                .build();

        mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(docReq)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("SEARCH_EXECUTION_UNAVAILABLE"));

        // 2. When execution engine availability is disabled -> HTTP 503
        executionAdapter.setExecutionAvailable(false);
        UnifiedSearchRequest jobReq = UnifiedSearchRequest.builder()
                .query("Apex")
                .entityTypes(List.of("job"))
                .build();

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(jobReq)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("SEARCH_EXECUTION_UNAVAILABLE"));
    }
}

