package com.hyrrapp.search.quality;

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
import java.util.Date;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Module 47 — Scope H: Autocomplete and Query Suggestion Quality Tests.
 *
 * <p>Verifies prefix retrieval correctness, case normalization, ranking of suggestions,
 * bounds limits, and strict role-based data exclusion (non-leakage of candidate PII).
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 47 — Autocomplete and Suggestion Quality Tests")
public class AutocompleteAndSuggestionQualityTest {

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private SecretKey signingKey;
    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobSearchProjectionRepository jobRepository;

    @Autowired
    private CompanySearchProjectionRepository companyRepository;

    @Autowired
    private CandidateSearchProjectionRepository candidateRepository;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        signingKey = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));

        jobRepository.deleteAll();
        companyRepository.deleteAll();
        candidateRepository.deleteAll();

        jobRepository.save(JobSearchProjection.builder()
                .id(501L)
                .title("Software Engineer")
                .companyName("Apex Cloud Technologies")
                .companyId(10L)
                .location("Bengaluru, India")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("MID")
                .department("Engineering")
                .skills("Java, Spring Boot")
                .status("ACTIVE")
                .build());

        companyRepository.save(CompanySearchProjection.builder()
                .id(10L)
                .name("Apex Cloud Technologies")
                .industry("Enterprise Software")
                .status("ACTIVE")
                .build());

        candidateRepository.save(CandidateSearchProjection.builder()
                .id(601L)
                .userId(601L)
                .fullName("Priya Sharma")
                .headline("Senior Search Quality Architect")
                .location("Bengaluru")
                .skills("Java, Search Quality")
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
    @DisplayName("Scope H1: Prefix matching returns matching public suggestions")
    void testPrefixMatchingSuccess() throws Exception {
        mockMvc.perform(get("/api/v1/search/autocomplete")
                        .param("q", "apex")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.suggestions[*].label", hasItem("Apex Cloud Technologies")));
    }

    @Test
    @DisplayName("Scope H2: Case normalization handles uppercase input accurately")
    void testCaseNormalization() throws Exception {
        mockMvc.perform(get("/api/v1/search/autocomplete")
                        .param("q", "SOFT")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.suggestions[*].label", hasItem("Software Engineer")));
    }

    @Test
    @DisplayName("Scope H3: Autocomplete respects bounded suggestion limit")
    void testBoundedSuggestionLimit() throws Exception {
        mockMvc.perform(get("/api/v1/search/autocomplete")
                        .param("q", "e")
                        .param("limit", "1")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.suggestions", hasSize(lessThanOrEqualTo(1))));
    }

    @Test
    @DisplayName("Scope H4: Candidate domain suggestions are strictly forbidden for anonymous or candidate callers")
    void testCandidateDomainExclusionForUnprivilegedCallers() throws Exception {
        // Anonymous caller requesting candidate suggestions -> HTTP 403 ACCESS_DENIED
        mockMvc.perform(get("/api/v1/search/autocomplete")
                        .param("q", "priya")
                        .param("domain", "candidate")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // Candidate role caller requesting candidate suggestions -> HTTP 403 ACCESS_DENIED
        String candidateToken = generateToken(701L, "candidate@example.com", "ROLE_CANDIDATE", null);
        mockMvc.perform(get("/api/v1/search/autocomplete")
                        .header("Authorization", "Bearer " + candidateToken)
                        .param("q", "priya")
                        .param("domain", "candidate")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("Scope H5: Recruiter receives candidate suggestions when authorized")
    void testCandidateSuggestionsForAuthorizedRecruiter() throws Exception {
        String recruiterToken = generateToken(101L, "recruiter@apex.com", "ROLE_RECRUITER", 10L);

        mockMvc.perform(get("/api/v1/search/autocomplete")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .param("q", "priya")
                        .param("domain", "candidate")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.suggestions[0].label").value("Priya Sharma"))
                .andExpect(jsonPath("$.data.suggestions[0].domain").value("candidate"));
    }
}

