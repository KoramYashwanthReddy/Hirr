package com.hyrrapp.search.ranking.candidate;

import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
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

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end MockMvc integration tests for Module 26 — People and Candidate Relevance Ranking
 * via {@code POST /api/v1/search}.
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 26 — People and Candidate Relevance Ranking API Integration Tests")
class CandidateRelevanceRankingApiIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private CandidateSearchProjectionRepository candidateRepository;

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        signingKey = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));

        candidateRepository.deleteAll();

        // Candidate 6001 & 6002 both have exact headline "Kubernetes Architect" and skills "Kubernetes, Go"
        // (strong match -> tie-break by id ASC: 6001 before 6002).
        candidateRepository.save(CandidateSearchProjection.builder()
                .id(6002L)
                .userId(6002L)
                .fullName("Rohan Verma")
                .headline("Kubernetes Architect")
                .location("Bengaluru")
                .skills("Kubernetes, Go")
                .experienceYears(6)
                .currentCompany("CloudSys")
                .publicProfile(true)
                .searchable(true)
                .build());

        candidateRepository.save(CandidateSearchProjection.builder()
                .id(6001L)
                .userId(6001L)
                .fullName("Ananya Rao")
                .headline("Kubernetes Architect")
                .location("Bengaluru")
                .skills("Kubernetes, Go")
                .experienceYears(8)
                .currentCompany("CloudSys")
                .publicProfile(true)
                .searchable(true)
                .build());

        // Candidate 6003 only matches "Kubernetes" in currentCompany (weak match, but has highest experienceYears = 14)
        candidateRepository.save(CandidateSearchProjection.builder()
                .id(6003L)
                .userId(6003L)
                .fullName("Deepak Menon")
                .headline("Staff Systems Engineer")
                .location("Mumbai")
                .skills("Linux, C++")
                .experienceYears(14)
                .currentCompany("Kubernetes Infra Labs")
                .publicProfile(true)
                .searchable(true)
                .build());

        // Candidate 6004 is non-public (publicProfile = false) and must NEVER be retrieved or ranked
        candidateRepository.save(CandidateSearchProjection.builder()
                .id(6004L)
                .userId(6004L)
                .fullName("Private Candidate")
                .headline("Kubernetes Architect")
                .location("Bengaluru")
                .skills("Kubernetes, Go, Java")
                .experienceYears(12)
                .currentCompany("Stealth")
                .publicProfile(false)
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
    @DisplayName("POST /api/v1/search for candidate domain ranks stronger skill/headline matches first, tie-breaks by id ASC, and excludes private profiles")
    void ranksStrongCandidateMatchesFirstTieBreaksDeterministicallyAndExcludesPrivateProfiles() throws Exception {
        String recruiterToken = generateToken(50L, "recruiter@hirrapp.com", "RECRUITER", 801L);

        String requestBody = """
                {
                  "query": "Kubernetes Architect",
                  "entityTypes": ["candidate"],
                  "sort": "relevance",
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
                .andExpect(jsonPath("$.data.categories.candidates.items", hasSize(3)))
                .andExpect(jsonPath("$.data.categories.candidates.items[0].id", equalTo(6001)))
                .andExpect(jsonPath("$.data.categories.candidates.items[1].id", equalTo(6002)))
                .andExpect(jsonPath("$.data.categories.candidates.items[2].id", equalTo(6003)))
                .andExpect(jsonPath("$.data.categories.candidates.items[0].score", greaterThan(10.0)));
    }

    @Test
    @DisplayName("POST /api/v1/search for candidate domain with explicit sort 'experience_desc' preserves descending experienceYears order without relevance override")
    void preservesExplicitCandidateExperienceSortWithoutRelevanceOverride() throws Exception {
        String recruiterToken = generateToken(50L, "recruiter@hirrapp.com", "RECRUITER", 801L);

        String requestBody = """
                {
                  "query": "Kubernetes",
                  "entityTypes": ["candidate"],
                  "sort": "experience_desc",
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
                .andExpect(jsonPath("$.data.sort", equalTo("experience_desc")))
                .andExpect(jsonPath("$.data.categories.candidates.items", hasSize(3)))
                // Candidate 6003 has 14 years experience -> first, followed by 6001 (8 yrs) and 6002 (6 yrs)
                .andExpect(jsonPath("$.data.categories.candidates.items[0].id", equalTo(6003)))
                .andExpect(jsonPath("$.data.categories.candidates.items[1].id", equalTo(6001)))
                .andExpect(jsonPath("$.data.categories.candidates.items[2].id", equalTo(6002)));
    }

    @Test
    @DisplayName("POST /api/v1/search rejects candidate domain search for non-recruiter role (HTTP 403 Forbidden)")
    void rejectsUnauthorizedRoleForCandidateDomainSearch() throws Exception {
        String candidateRoleToken = generateToken(99L, "user@hirrapp.com", "CANDIDATE", null);

        String requestBody = """
                {
                  "query": "Kubernetes",
                  "entityTypes": ["candidate"],
                  "page": 0,
                  "size": 10
                }
                """;

        mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", "Bearer " + candidateRoleToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isForbidden());
    }
}

