package com.hyrrapp.search.autocomplete;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.model.RecruitmentDocumentSearchProjection;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.CompanySearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.repository.RecruitmentDocumentSearchProjectionRepository;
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

@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 32 — Search Autocomplete API (GET /api/v1/search/autocomplete) Integration Tests")
class SearchAutocompleteApiIntegrationTest {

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
    private RecruitmentDocumentSearchProjectionRepository documentRepository;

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
        documentRepository.deleteAll();

        jobRepository.save(JobSearchProjection.builder()
                .id(101L)
                .title("Software Engineer")
                .companyName("Apex Cloud Systems")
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
                .name("Apex Cloud Systems")
                .industry("Enterprise Software")
                .status("ACTIVE")
                .build());

        candidateRepository.save(CandidateSearchProjection.builder()
                .id(201L)
                .userId(201L)
                .fullName("Ananya Sharma")
                .headline("Senior Search Architect")
                .location("Bengaluru")
                .skills("Java, OpenSearch")
                .publicProfile(true)
                .searchable(true)
                .build());

        documentRepository.save(RecruitmentDocumentSearchProjection.builder()
                .id(301L)
                .title("Apex Engineering Handbook")
                .documentCategory("POLICY")
                .companyId(10L)
                .isActive(true)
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
    @DisplayName("GET /api/v1/search/autocomplete returns matching public suggestions for anonymous caller")
    void testAutocompletePublicAnonymousSuccess() throws Exception {
        mockMvc.perform(get("/api/v1/search/autocomplete")
                        .param("q", "apex")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.query").value("apex"))
                .andExpect(jsonPath("$.data.normalizedQuery").value("apex"))
                .andExpect(jsonPath("$.data.totalSuggestions", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.suggestions[*].domain", hasItem("company")));
    }

    @Test
    @DisplayName("GET /api/v1/search/autocomplete returns candidate suggestions for authorized recruiter")
    void testAutocompleteRecruiterWithCandidateAccess() throws Exception {
        String recruiterToken = generateToken(101L, "recruiter@apex.com", "RECRUITER", 10L);

        mockMvc.perform(get("/api/v1/search/autocomplete")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .param("q", "ananya")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.suggestions[0].label").value("Ananya Sharma"))
                .andExpect(jsonPath("$.data.suggestions[0].domain").value("candidate"))
                .andExpect(jsonPath("$.data.suggestions[0].secondaryLabel").value("Senior Search Architect"));
    }

    @Test
    @DisplayName("GET /api/v1/search/autocomplete with explicit candidate domain rejects anonymous user with HTTP 403")
    void testAutocompleteCandidateDomainForbiddenForAnonymous() throws Exception {
        mockMvc.perform(get("/api/v1/search/autocomplete")
                        .param("q", "ananya")
                        .param("domain", "candidate")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("GET /api/v1/search/autocomplete with explicit candidate domain rejects candidate role with HTTP 403")
    void testAutocompleteCandidateDomainForbiddenForCandidateRole() throws Exception {
        String candidateToken = generateToken(201L, "candidate@hyrr.com", "CANDIDATE", null);

        mockMvc.perform(get("/api/v1/search/autocomplete")
                        .header("Authorization", "Bearer " + candidateToken)
                        .param("q", "ananya")
                        .param("domain", "candidate")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("GET /api/v1/search/autocomplete returns empty suggestions for short query (< minQueryLength)")
    void testAutocompleteShortQueryReturnsEmpty() throws Exception {
        mockMvc.perform(get("/api/v1/search/autocomplete")
                        .param("q", "a")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalSuggestions").value(0))
                .andExpect(jsonPath("$.data.suggestions").isEmpty());
    }

    @Test
    @DisplayName("GET /api/v1/search/autocomplete rejects oversized query (> 100 chars) with HTTP 400 VALIDATION_ERROR")
    void testAutocompleteQueryTooLongReturns400() throws Exception {
        String longQuery = "software".repeat(20);

        mockMvc.perform(get("/api/v1/search/autocomplete")
                        .param("q", longQuery)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("GET /api/v1/search/autocomplete rejects invalid domain parameter with HTTP 400 VALIDATION_ERROR")
    void testAutocompleteInvalidDomainReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/search/autocomplete")
                        .param("q", "software")
                        .param("domain", "non_existent_domain")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("GET /api/v1/search/autocomplete rejects out-of-bounds limit with HTTP 400 VALIDATION_ERROR")
    void testAutocompleteInvalidLimitReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/search/autocomplete")
                        .param("q", "software")
                        .param("limit", "99")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }
}

