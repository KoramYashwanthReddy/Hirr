package com.hyrrapp.search.history;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.api.DefaultUnifiedSearchExecutionAdapter;
import com.hyrrapp.search.api.UnifiedSearchRequest;
import com.hyrrapp.search.dto.RecentSearchRequest;
import com.hyrrapp.search.model.PopularSearchQuery;
import com.hyrrapp.search.model.RecentSearchHistory;
import com.hyrrapp.search.repository.PopularSearchQueryRepository;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 33 — Search History, Popular Searches & Suggestions Integration Tests")
class SearchHistoryApiIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private RecentSearchHistoryRepository recentSearchHistoryRepository;

    @Autowired
    private PopularSearchQueryRepository popularSearchQueryRepository;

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

        recentSearchHistoryRepository.deleteAll();
        popularSearchQueryRepository.deleteAll();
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
    @DisplayName("GET /api/v1/search/recent returns 403 Forbidden when unauthenticated")
    void testGetRecentSearchesUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/v1/search/recent"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Authenticated user lifecycle: save, retrieve, and delete single history item")
    void testRecentSearchLifecycleAndSingleItemDelete() throws Exception {
        String tokenA = generateToken(101L, "user101@hyrr.com", "USER", null);

        // 1. Save recent search
        RecentSearchRequest req = RecentSearchRequest.builder()
                .query("Cloud Security Architect")
                .category("JOBS")
                .build();

        mockMvc.perform(post("/api/v1/search/recent")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.query").value("Cloud Security Architect"));

        // 2. Retrieve recent searches
        String responseContent = mockMvc.perform(get("/api/v1/search/recent")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].query").value("Cloud Security Architect"))
                .andReturn().getResponse().getContentAsString();

        Long historyId = objectMapper.readTree(responseContent).path("data").get(0).path("id").asLong();

        // 3. User B (102L) attempts to delete User A's history item -> 404 RESOURCE_NOT_FOUND
        String tokenB = generateToken(102L, "user102@hyrr.com", "USER", null);
        mockMvc.perform(delete("/api/v1/search/recent/" + historyId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        // 4. User A deletes their own history item -> 200 OK
        mockMvc.perform(delete("/api/v1/search/recent/" + historyId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Search history item deleted successfully"));

        // 5. Verify list is now empty
        mockMvc.perform(get("/api/v1/search/recent")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    @DisplayName("DELETE /api/v1/search/recent clears entire history for authenticated user")
    void testClearAllRecentSearches() throws Exception {
        String token = generateToken(103L, "user103@hyrr.com", "USER", null);

        recentSearchHistoryRepository.save(RecentSearchHistory.builder()
                .userId(103L).query("Java").category("JOBS").createdAt(LocalDateTime.now()).build());
        recentSearchHistoryRepository.save(RecentSearchHistory.builder()
                .userId(103L).query("Kafka").category("JOBS").createdAt(LocalDateTime.now().minusMinutes(1)).build());

        mockMvc.perform(delete("/api/v1/search/recent")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Recent search history cleared"));

        mockMvc.perform(get("/api/v1/search/recent")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    @DisplayName("GET /api/v1/search/popular returns privacy-screened popular queries without user PII")
    void testGetPopularSearches() throws Exception {
        // Query meeting threshold (uniqueUsersCount >= 2)
        popularSearchQueryRepository.save(PopularSearchQuery.builder()
                .query("Principal Distributed Systems Engineer")
                .normalizedQuery("principal distributed systems engineer")
                .category("JOBS")
                .searchCount(10L)
                .uniqueUsersCount(4L)
                .lastSearchedAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now().minusDays(1))
                .build());

        // Low unique users query (uniqueUsersCount = 1, fails privacy threshold)
        popularSearchQueryRepository.save(PopularSearchQuery.builder()
                .query("Confidential Internal Job")
                .normalizedQuery("confidential internal job")
                .category("JOBS")
                .searchCount(8L)
                .uniqueUsersCount(1L)
                .lastSearchedAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .build());

        mockMvc.perform(get("/api/v1/search/popular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].query").value("Principal Distributed Systems Engineer"))
                .andExpect(jsonPath("$.data[0].rank").value(1))
                // Ensure no user count or user id leakage
                .andExpect(jsonPath("$.data[0].userId").doesNotExist())
                .andExpect(jsonPath("$.data[0].uniqueUsersCount").doesNotExist());
    }

    @Test
    @DisplayName("GET /api/v1/search/query-suggestions returns blended suggestions from history and popular queries")
    void testGetQuerySuggestionsBlended() throws Exception {
        String token = generateToken(105L, "user105@hyrr.com", "USER", null);

        // 1. Personal history for user 105
        recentSearchHistoryRepository.save(RecentSearchHistory.builder()
                .userId(105L)
                .query("Platform Architect")
                .category("JOBS")
                .createdAt(LocalDateTime.now())
                .build());

        // 2. Popular query meeting threshold
        popularSearchQueryRepository.save(PopularSearchQuery.builder()
                .query("Platform Engineering Lead")
                .normalizedQuery("platform engineering lead")
                .category("JOBS")
                .searchCount(15L)
                .uniqueUsersCount(3L)
                .lastSearchedAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now().minusDays(2))
                .build());

        mockMvc.perform(get("/api/v1/search/query-suggestions")
                        .header("Authorization", "Bearer " + token)
                        .param("q", "plat")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalSuggestions").value(2))
                .andExpect(jsonPath("$.data.suggestions[0].query").value("Platform Architect"))
                .andExpect(jsonPath("$.data.suggestions[0].source").value("RECENT"))
                .andExpect(jsonPath("$.data.suggestions[1].query").value("Platform Engineering Lead"))
                .andExpect(jsonPath("$.data.suggestions[1].source").value("POPULAR"));
    }

    @Test
    @DisplayName("POST /api/v1/search (Module 18 Unified Search) auto-records search history for authenticated users")
    void testUnifiedSearchAutoRecordsHistory() throws Exception {
        String token = generateToken(106L, "user106@hyrr.com", "USER", 10L);

        UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                .query("DevOps Engineer")
                .entityTypes(List.of("job"))
                .build();

        mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        // Verify history was automatically created
        List<RecentSearchHistory> history = recentSearchHistoryRepository.findTop10ByUserIdOrderByCreatedAtDesc(106L);
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getQuery()).isEqualTo("DevOps Engineer");
    }
}
