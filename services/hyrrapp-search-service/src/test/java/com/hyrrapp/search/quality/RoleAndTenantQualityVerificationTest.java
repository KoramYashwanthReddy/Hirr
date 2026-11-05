package com.hyrrapp.search.quality;

import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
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
import java.util.List;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Module 47 — Scope I: Role-Aware Relevance & Tenant-Isolation Quality Tests.
 *
 * <p>Verifies that relevance evaluation never bypasses security:
 * 1. Candidates see only public active jobs; candidate profiles are strictly forbidden.
 * 2. Cross-tenant isolation prevents recruiters from accessing other companies' scoped records.
 * 3. Inactive/draft requisitions are excluded from public search result sets.
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 47 — Role-Aware and Tenant-Isolation Quality Tests")
public class RoleAndTenantQualityVerificationTest {

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private SecretKey signingKey;
    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobSearchProjectionRepository jobRepository;

    @Autowired
    private CandidateSearchProjectionRepository candidateRepository;

    @Autowired
    private SearchCacheService cacheService;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        signingKey = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));

        cacheService.clearAll();
        jobRepository.deleteAll();
        candidateRepository.deleteAll();

        // Active job for Tenant 10
        JobSearchProjection jobActiveTenant10 = JobSearchProjection.builder()
                .id(801L)
                .title("Staff Security Architect")
                .description("Ensures application security and compliance")
                .department("Security")
                .companyName("Tenant10 Corp")
                .companyId(10L)
                .status("ACTIVE")
                .location("Remote")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("LEAD")
                .skills("Java, AppSec, OAuth, OIDC")
                .postedAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        // Draft/Inactive job for Tenant 10 (should be excluded from public search)
        JobSearchProjection jobDraftTenant10 = JobSearchProjection.builder()
                .id(802L)
                .title("Unpublished Secret Project Lead")
                .description("Confidential upcoming initiative")
                .department("R&D")
                .companyName("Tenant10 Corp")
                .companyId(10L)
                .status("DRAFT")
                .location("Remote")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("LEAD")
                .skills("Stealth, R&D")
                .postedAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        // Active job for Tenant 20
        JobSearchProjection jobActiveTenant20 = JobSearchProjection.builder()
                .id(803L)
                .title("Frontend Principal Engineer")
                .description("Frontend architecture lead")
                .department("Engineering")
                .companyName("Tenant20 Corp")
                .companyId(20L)
                .status("ACTIVE")
                .location("New York, NY")
                .workMode("ONSITE")
                .employmentType("FULL_TIME")
                .experienceLevel("LEAD")
                .skills("React, TypeScript")
                .postedAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        jobRepository.saveAll(List.of(jobActiveTenant10, jobDraftTenant10, jobActiveTenant20));

        candidateRepository.save(CandidateSearchProjection.builder()
                .id(901L)
                .userId(901L)
                .fullName("Dev Candidate")
                .headline("Full Stack Specialist")
                .location("Austin, TX")
                .skills("Java, React")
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
                .expiration(new Date(System.currentTimeMillis() + 3600_000))
                .signWith(signingKey)
                .compact();
    }

    @Test
    @DisplayName("Scope I1: Candidate user cannot access candidate search endpoint")
    void testCandidateRoleForbiddenFromCandidateSearch() throws Exception {
        String candidateToken = generateToken(501L, "candidate@user.com", "ROLE_CANDIDATE", null);

        mockMvc.perform(get("/api/v1/search/candidates")
                        .header("Authorization", "Bearer " + candidateToken)
                        .param("q", "Dev")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Scope I2: Anonymous/Public search excludes non-ACTIVE or DRAFT jobs")
    void testDraftJobsExcludedFromPublicSearch() throws Exception {
        mockMvc.perform(get("/api/v1/search/jobs")
                        .param("q", "Project Lead")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[*].id", not(hasItem(802))));
    }

    @Test
    @DisplayName("Scope I3: Recruiter from Company 10 is forbidden from accessing Company 20 facets")
    void testCrossTenantFacetAccessForbidden() throws Exception {
        // Recruiter from Company 10 attempting to query Company 20 facets
        String recruiter10Token = generateToken(601L, "recruiter@tenant10.com", "ROLE_RECRUITER", 10L);

        mockMvc.perform(get("/api/v1/search/facets")
                        .header("Authorization", "Bearer " + recruiter10Token)
                        .param("companyId", "20")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Scope I4: Recruiter from Company 10 can query own company facets successfully")
    void testOwnCompanyFacetAccessPermitted() throws Exception {
        String recruiter10Token = generateToken(601L, "recruiter@tenant10.com", "ROLE_RECRUITER", 10L);

        mockMvc.perform(get("/api/v1/search/facets")
                        .header("Authorization", "Bearer " + recruiter10Token)
                        .param("companyId", "10")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}

