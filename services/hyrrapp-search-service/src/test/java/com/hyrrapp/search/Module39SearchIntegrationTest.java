package com.hyrrapp.search;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.dto.RecentSearchRequest;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.CompanySearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.repository.RecentSearchHistoryRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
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
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 39 — Search Service & Global Faceted Search Integration Tests")
public class Module39SearchIntegrationTest {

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
    private RecentSearchHistoryRepository recentSearchHistoryRepository;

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
        jobRepository.deleteAll();
        companyRepository.deleteAll();
        candidateRepository.deleteAll();
        recentSearchHistoryRepository.deleteAll();

        // Seed 2 active jobs + 1 closed job
        jobRepository.save(JobSearchProjection.builder()
                .id(101L)
                .title("Staff Java Platform Architect")
                .companyName("CloudTech Innovations")
                .companyId(10L)
                .location("Bengaluru, India")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("LEAD")
                .department("Engineering")
                .skills("Java, Spring Boot, Microservices, Kafka")
                .salaryMin(150000)
                .salaryMax(220000)
                .currency("INR")
                .description("Lead architecture and high-throughput search microservices.")
                .status("ACTIVE")
                .postedAt(LocalDateTime.now().minusDays(1))
                .easyApply(true)
                .applicantCount(14)
                .build());

        jobRepository.save(JobSearchProjection.builder()
                .id(102L)
                .title("Full Stack React Engineer")
                .companyName("Frontend Dynamics")
                .companyId(20L)
                .location("Hyderabad, India")
                .workMode("HYBRID")
                .employmentType("FULL_TIME")
                .experienceLevel("MID_LEVEL")
                .department("Product")
                .skills("React, TypeScript, CSS, Node.js")
                .salaryMin(80000)
                .salaryMax(120000)
                .currency("INR")
                .description("Build responsive, accessible user interfaces.")
                .status("ACTIVE")
                .postedAt(LocalDateTime.now().minusDays(3))
                .easyApply(false)
                .applicantCount(5)
                .build());

        jobRepository.save(JobSearchProjection.builder()
                .id(103L)
                .title("Expired Legacy Job")
                .companyName("Old Corp")
                .companyId(30L)
                .status("CLOSED") // Should never appear in public search
                .build());

        // Seed companies
        companyRepository.save(CompanySearchProjection.builder()
                .id(10L)
                .name("CloudTech Innovations")
                .industry("Cloud Computing")
                .location("Bengaluru, India")
                .description("Enterprise distributed systems and cloud enablement provider.")
                .activeJobsCount(5)
                .verified(true)
                .status("ACTIVE")
                .build());

        companyRepository.save(CompanySearchProjection.builder()
                .id(20L)
                .name("Frontend Dynamics")
                .industry("Design & Software")
                .location("Hyderabad, India")
                .description("Next-generation UI frameworks and frontend consultancy.")
                .activeJobsCount(2)
                .verified(true)
                .status("ACTIVE")
                .build());

        // Seed candidates (1 public, 1 private)
        candidateRepository.save(CandidateSearchProjection.builder()
                .id(1L)
                .userId(1L)
                .fullName("Sarah Jenkins")
                .headline("Staff Backend Architect & Search Engineer")
                .location("Bengaluru")
                .skills("Java, Elasticsearch, Spring Boot, Microservices")
                .experienceYears(8)
                .currentCompany("CloudTech Innovations")
                .publicProfile(true)
                .searchable(true)
                .build());

        candidateRepository.save(CandidateSearchProjection.builder()
                .id(2L)
                .userId(2L)
                .fullName("John Secret")
                .headline("Stealth Founder")
                .location("Mumbai")
                .skills("Python, AI, LLMs")
                .experienceYears(12)
                .publicProfile(false)
                .searchable(false) // Private, must be filtered out
                .build());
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
    @DisplayName("AC-1: Global Search returns multi-category results with jobs and companies")
    void testGlobalSearchMultiCategory() throws Exception {
        mockMvc.perform(get("/api/v1/search")
                        .param("q", "CloudTech")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.query").value("CloudTech"))
                .andExpect(jsonPath("$.data.categories.jobs").exists())
                .andExpect(jsonPath("$.data.categories.jobs.total").value(1))
                .andExpect(jsonPath("$.data.categories.companies").exists())
                .andExpect(jsonPath("$.data.categories.companies.total").value(1))
                // Candidate search is excluded for unauthenticated/candidate callers
                .andExpect(jsonPath("$.data.categories.candidates").doesNotExist());
    }

    @Test
    @DisplayName("AC-2: Job Search with multi-facet filters & sorting")
    void testJobSearchWithFilters() throws Exception {
        mockMvc.perform(get("/api/v1/search/jobs")
                        .param("workMode", "REMOTE")
                        .param("employmentType", "FULL_TIME")
                        .param("salaryMin", "100000")
                        .param("sort", "SALARY_HIGH")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(101))
                .andExpect(jsonPath("$.data.items[0].title").value("Staff Java Platform Architect"))
                .andExpect(jsonPath("$.data.items[0].workMode").value("REMOTE"));
    }

    @Test
    @DisplayName("AC-3: Company Search returns active verified companies")
    void testCompanySearch() throws Exception {
        mockMvc.perform(get("/api/v1/search/companies")
                        .param("q", "Frontend")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].name").value("Frontend Dynamics"))
                .andExpect(jsonPath("$.data.items[0].industry").value("Design & Software"));
    }

    @Test
    @DisplayName("AC-4: Faceted Search returns facet aggregations over active jobs")
    void testGetFacets() throws Exception {
        mockMvc.perform(get("/api/v1/search/facets")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.workModes", hasSize(greaterThanOrEqualTo(2))))
                .andExpect(jsonPath("$.data.salaryRange.min").value(80000))
                .andExpect(jsonPath("$.data.salaryRange.max").value(220000));
    }

    @Test
    @DisplayName("AC-5: Autocomplete Suggestions across jobs and companies")
    void testGetSuggestions() throws Exception {
        mockMvc.perform(get("/api/v1/search/suggestions")
                        .param("q", "Java")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.suggestions.JOBS").exists())
                .andExpect(jsonPath("$.data.suggestions.JOBS[0].title", containsString("Java")));
    }

    @Test
    @DisplayName("AC-6: Candidate Search strictly requires Recruiter/Admin authorization")
    void testCandidateSearchSecurity() throws Exception {
        // 1. Unauthenticated -> 401/403
        mockMvc.perform(get("/api/v1/search/candidates")
                        .param("q", "Java")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());

        // 2. Candidate Role -> 403 Forbidden
        String candToken = generateToken(50L, "cand@hyrr.com", "CANDIDATE", null);
        mockMvc.perform(get("/api/v1/search/candidates")
                        .header("Authorization", "Bearer " + candToken)
                        .param("q", "Java")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());

        // 3. Recruiter Role -> 200 OK, returns only public candidate
        String recruiterToken = generateToken(60L, "recruiter@hyrr.com", "RECRUITER", 10L);
        mockMvc.perform(get("/api/v1/search/candidates")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .param("q", "Java")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].fullName").value("Sarah Jenkins"));
    }

    @Test
    @DisplayName("AC-7: Recent Search History operations for authenticated users")
    void testRecentSearchHistoryLifecycle() throws Exception {
        String token = generateToken(70L, "user70@hyrr.com", "USER", null);

        // 1. Save recent search
        RecentSearchRequest req = RecentSearchRequest.builder().query("Kubernetes Architect").category("JOBS").build();
        mockMvc.perform(post("/api/v1/search/recent")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.query").value("Kubernetes Architect"));

        // 2. Get recent searches
        mockMvc.perform(get("/api/v1/search/recent")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].query").value("Kubernetes Architect"));

        // 3. Clear recent searches
        mockMvc.perform(delete("/api/v1/search/recent")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        // 4. Verify cleared
        mockMvc.perform(get("/api/v1/search/recent")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    @DisplayName("AC-8: Internal Reindexing & Event Ingestion with Service Key Authentication")
    void testInternalReindexingAndEvents() throws Exception {
        String serviceKey = "internal-service-secret-key-min-32-chars-long";

        // 1. Trigger Reindex
        mockMvc.perform(post("/internal/v1/search/reindex")
                        .header("X-Internal-Service-Key", serviceKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"entityType\":\"ALL\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.totalIndexed").value(greaterThanOrEqualTo(4)));

        // 2. Ingest domain event into inbox
        Map<String, String> eventData = Map.of(
                "eventId", "evt-job-2001",
                "eventType", "JobPostingPublishedEvent",
                "aggregateId", "501",
                "payload", "{\"title\":\"DevOps Engineer\",\"companyName\":\"FinCorp\",\"skills\":\"Terraform, AWS\",\"workMode\":\"REMOTE\"}"
        );

        mockMvc.perform(post("/internal/v1/search/events")
                        .header("X-Internal-Service-Key", serviceKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(eventData)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(true));

        // 3. Verify newly indexed job is searchable
        mockMvc.perform(get("/api/v1/search/jobs")
                        .param("q", "DevOps")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].title").value("DevOps Engineer"));
    }
}
