package com.hyrrapp.search.orchestration;

import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.CompanySearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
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

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end MockMvc integration tests for Module 23:
 * Universal Search Orchestration, Result Blending, and Partial-Result Reporting via POST /api/v1/search.
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 23 — Universal Search Orchestration and Result Blending API Integration Tests")
class UniversalSearchOrchestrationApiIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobSearchProjectionRepository jobRepository;

    @Autowired
    private CompanySearchProjectionRepository companyRepository;

    @Autowired
    private CandidateSearchProjectionRepository candidateRepository;

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private SecretKey signingKey;

    @BeforeEach
    void setUpData() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        signingKey = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));

        jobRepository.deleteAll();
        companyRepository.deleteAll();
        candidateRepository.deleteAll();

        jobRepository.save(JobSearchProjection.builder()
                .id(701L)
                .title("Cloud Platform Engineer")
                .description("Build resilient cloud infrastructure")
                .companyId(801L)
                .companyName("CloudScale Corp")
                .location("Remote")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .status("ACTIVE")
                .salaryMin(150000)
                .salaryMax(185000)
                .currency("USD")
                .skills("Cloud,Kubernetes,Java")
                .postedAt(LocalDateTime.now().minusDays(1))
                .easyApply(true)
                .applicantCount(4)
                .build());

        companyRepository.save(CompanySearchProjection.builder()
                .id(801L)
                .name("CloudScale Corp")
                .industry("Cloud Computing")
                .description("Enterprise cloud platform company")
                .location("San Francisco, CA")
                .sizeRange("201-500")
                .activeJobsCount(8)
                .verified(true)
                .status("ACTIVE")
                .build());

        candidateRepository.save(CandidateSearchProjection.builder()
                .id(901L)
                .userId(901L)
                .fullName("Vikram Cloud Architect")
                .headline("Principal Cloud & Kubernetes Architect")
                .location("Bengaluru")
                .skills("Cloud, Kubernetes, Java")
                .experienceYears(10)
                .currentCompany("CloudScale Corp")
                .publicProfile(true)
                .searchable(true)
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
    @DisplayName("POST /api/v1/search across [company, job] blends results deterministically with job rank 0 before company rank 0")
    void testUniversalMultiDomainSearchBlendsDeterministically() throws Exception {
        // Request ["company", "job"] in reverse priority order; blendedResults must still place job:701 before company:801
        String requestBody = """
                {
                  "query": "cloud",
                  "entityTypes": ["company", "job"],
                  "page": 0,
                  "size": 10,
                  "sort": "relevance"
                }
                """;

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.executionStatus", equalTo("SUCCESS")))
                .andExpect(jsonPath("$.data.partialResults", equalTo(false)))
                .andExpect(jsonPath("$.data.blendedResultCount", equalTo(2)))
                .andExpect(jsonPath("$.data.blendedResults", hasSize(2)))
                .andExpect(jsonPath("$.data.blendedResults[0].canonicalId", equalTo("job:701")))
                .andExpect(jsonPath("$.data.blendedResults[0].entityType", equalTo("job")))
                .andExpect(jsonPath("$.data.blendedResults[0].navigationPath", equalTo("/jobs/701")))
                .andExpect(jsonPath("$.data.blendedResults[1].canonicalId", equalTo("company:801")))
                .andExpect(jsonPath("$.data.blendedResults[1].entityType", equalTo("company")))
                .andExpect(jsonPath("$.data.blendedResults[1].navigationPath", equalTo("/companies/801")))
                .andExpect(jsonPath("$.data.domainOutcomes.job.state", equalTo("SUCCESS")))
                .andExpect(jsonPath("$.data.domainOutcomes.company.state", equalTo("SUCCESS")));
    }

    @Test
    @DisplayName("POST /api/v1/search across [job, document] in local-projection mode returns HTTP 200 PARTIAL_SUCCESS with domainOutcomes")
    void testMultiDomainSearchWithUnsupportedLocalDomainReturnsPartialSuccess() throws Exception {
        String recruiterToken = generateToken(42L, "recruiter@hirrapp.com", "RECRUITER", 801L);
        String requestBody = """
                {
                  "query": "cloud",
                  "entityTypes": ["job", "document"],
                  "page": 0,
                  "size": 10
                }
                """;

        mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.executionStatus", equalTo("PARTIAL_SUCCESS")))
                .andExpect(jsonPath("$.data.partialResults", equalTo(true)))
                .andExpect(jsonPath("$.data.countExact", equalTo(false)))
                .andExpect(jsonPath("$.data.blendedResults", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.blendedResults[0].canonicalId", equalTo("job:701")))
                .andExpect(jsonPath("$.data.domainOutcomes.job.state", equalTo("SUCCESS")))
                .andExpect(jsonPath("$.data.domainOutcomes.document.state", equalTo("SKIPPED_UNSUPPORTED")));
    }

    @Test
    @DisplayName("Three-domain universal search for authenticated recruiter across [candidate, company, job] interleaves rank 0 hits in priority order")
    void testThreeDomainUniversalSearchForRecruiterBlendsInCanonicalPriorityOrder() throws Exception {
        String recruiterToken = generateToken(42L, "recruiter@hirrapp.com", "RECRUITER", 801L);
        String requestBody = """
                {
                  "query": "cloud",
                  "entityTypes": ["candidate", "company", "job"],
                  "page": 0,
                  "size": 10
                }
                """;

        mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.executionStatus", equalTo("SUCCESS")))
                .andExpect(jsonPath("$.data.partialResults", equalTo(false)))
                .andExpect(jsonPath("$.data.blendedResultCount", equalTo(3)))
                .andExpect(jsonPath("$.data.blendedResults[0].canonicalId", equalTo("job:701")))
                .andExpect(jsonPath("$.data.blendedResults[1].canonicalId", equalTo("company:801")))
                .andExpect(jsonPath("$.data.blendedResults[2].canonicalId", equalTo("candidate:901")));
    }
}
