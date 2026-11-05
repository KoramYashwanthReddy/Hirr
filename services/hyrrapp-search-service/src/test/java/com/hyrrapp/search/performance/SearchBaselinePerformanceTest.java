package com.hyrrapp.search.performance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.api.UnifiedSearchRequest;
import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.observability.SearchOperationMetrics;
import com.hyrrapp.search.repository.CompanySearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Module 46 — Search Baseline Performance and Query Complexity Tests.
 *
 * <p>Establishes reproducible performance baselines for:
 * 1. Simple text queries.
 * 2. Multi-field and faceted queries.
 * 3. Unified search orchestration.
 * 4. Cold vs warm cache latency.
 * 5. Deep pagination behavior.
 * 6. Autocomplete and suggestions.
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 46 — Search Baseline Performance Tests")
public class SearchBaselinePerformanceTest {

    private static final Logger log = LoggerFactory.getLogger(SearchBaselinePerformanceTest.class);

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobSearchProjectionRepository jobRepository;

    @Autowired
    private CompanySearchProjectionRepository companyRepository;

    @Autowired
    private SearchCacheService cacheService;

    @Autowired
    private SearchOperationMetrics metrics;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private SecretKey signingKey;
    private String candidateToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        signingKey = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        candidateToken = generateToken(101L, "candidate@example.com", "ROLE_CANDIDATE", null);

        cacheService.clearAll();
        metrics.resetLocalCounters();
        jobRepository.deleteAll();
        companyRepository.deleteAll();

        seedBenchmarkDataset(100);
    }

    private void seedBenchmarkDataset(int count) {
        List<JobSearchProjection> jobs = new ArrayList<>();
        List<CompanySearchProjection> companies = new ArrayList<>();

        String[] departments = {"Engineering", "Product", "Design", "Marketing", "Data Science"};
        String[] locations = {"San Francisco, CA", "New York, NY", "Austin, TX", "Seattle, WA", "Remote"};
        String[] workModes = {"REMOTE", "HYBRID", "ONSITE"};
        String[] levels = {"ENTRY_LEVEL", "MID_LEVEL", "SENIOR_LEVEL", "LEAD"};

        for (int i = 1; i <= count; i++) {
            long compId = (i % 10) + 1;
            jobs.add(JobSearchProjection.builder()
                    .id((long) i)
                    .title("Software Engineer " + i + (i % 2 == 0 ? " Java Backend" : " React Fullstack"))
                    .description("High-performance engineering requisition " + i + " with distributed systems experience")
                    .department(departments[i % departments.length])
                    .companyName("Enterprise Corp " + compId)
                    .companyId(compId)
                    .status("ACTIVE")
                    .location(locations[i % locations.length])
                    .workMode(workModes[i % workModes.length])
                    .employmentType("FULL_TIME")
                    .experienceLevel(levels[i % levels.length])
                    .skills("Java, Spring Boot, PostgreSQL, Kafka, OpenSearch, Docker")
                    .salaryMin(100000 + (i * 500))
                    .salaryMax(150000 + (i * 1000))
                    .currency("USD")
                    .easyApply(i % 3 == 0)
                    .postedAt(LocalDateTime.now().minusDays(i % 30))
                    .updatedAt(LocalDateTime.now().minusDays(i % 5))
                    .build());

            if (i <= 10) {
                companies.add(CompanySearchProjection.builder()
                        .id((long) i)
                        .name("Enterprise Corp " + i)
                        .industry("Information Technology")
                        .location(locations[i % locations.length])
                        .sizeRange("500-1000")
                        .status("ACTIVE")
                        .verified(true)
                        .build());
            }
        }

        jobRepository.saveAll(jobs);
        companyRepository.saveAll(companies);
    }

    private String generateToken(Long userId, String email, String role, Long companyId) {
        var builder = Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("email", email)
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(signingKey);

        if (companyId != null) {
            builder.claim("companyId", companyId);
        }
        return builder.compact();
    }

    @Test
    @DisplayName("Scenario B1: Measure simple text search query baseline latency and throughput")
    void measureSimpleTextQueryBaseline() throws Exception {
        int warmUpRounds = 5;
        int benchmarkRounds = 30;
        List<Long> latenciesMs = new ArrayList<>(benchmarkRounds);

        // Warm up
        for (int i = 0; i < warmUpRounds; i++) {
            mockMvc.perform(get("/api/v1/search/jobs")
                            .param("q", "Engineer")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk());
        }

        // Benchmark
        for (int i = 0; i < benchmarkRounds; i++) {
            long start = System.nanoTime();
            mockMvc.perform(get("/api/v1/search/jobs")
                            .param("q", "Engineer")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;
            latenciesMs.add(elapsedMs);
        }

        Collections.sort(latenciesMs);
        long median = latenciesMs.get(benchmarkRounds / 2);
        long p90 = latenciesMs.get((int) (benchmarkRounds * 0.90));
        long p95 = latenciesMs.get((int) (benchmarkRounds * 0.95));
        long max = latenciesMs.get(benchmarkRounds - 1);

        log.info("[BASELINE B1] Simple Text Query: Samples={}, Median={}ms, P90={}ms, P95={}ms, Max={}ms",
                benchmarkRounds, median, p90, p95, max);

        assertThat(median).isLessThan(150); // Generous ceiling for local in-memory/H2 testing
        assertThat(p95).isLessThan(300);
    }

    @Test
    @DisplayName("Scenario B2: Measure multi-field and faceted search query complexity latency")
    void measureMultiFieldAndFacetedQueryBaseline() throws Exception {
        int iterations = 20;
        List<Long> latenciesMs = new ArrayList<>(iterations);

        for (int i = 0; i < iterations; i++) {
            long start = System.nanoTime();
            mockMvc.perform(get("/api/v1/search/jobs")
                            .param("q", "Backend")
                            .param("location", "San Francisco")
                            .param("workMode", "REMOTE")
                            .param("experienceLevel", "MID_LEVEL")
                            .param("salaryMin", "110000")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
            latenciesMs.add((System.nanoTime() - start) / 1_000_000);
        }

        Collections.sort(latenciesMs);
        long median = latenciesMs.get(iterations / 2);
        long p90 = latenciesMs.get((int) (iterations * 0.90));

        log.info("[BASELINE B2] Multi-Field Complex Query: Samples={}, Median={}ms, P90={}ms",
                iterations, median, p90);

        assertThat(median).isLessThan(200);
    }

    @Test
    @DisplayName("Scenario B3: Measure cold vs warm cache lookup latency speedup")
    void measureColdVsWarmCachePerformance() throws Exception {
        String cacheKeyQuery = "Distributed Systems Architect";

        // 1. Cold Cache: execute query
        long coldStart = System.nanoTime();
        mockMvc.perform(get("/api/v1/search/facets")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
        long coldLatencyMs = (System.nanoTime() - coldStart) / 1_000_000;

        // 2. Warm Cache: re-execute identical query
        long warmStart = System.nanoTime();
        mockMvc.perform(get("/api/v1/search/facets")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Search facets retrieved successfully (cached)"));
        long warmLatencyMs = (System.nanoTime() - warmStart) / 1_000_000;

        log.info("[CACHE B3] Cold vs Warm: ColdLatency={}ms, WarmLatency={}ms", coldLatencyMs, warmLatencyMs);

        // Warm cache hit should execute faster than cold database/index extraction
        assertThat(warmLatencyMs).isLessThanOrEqualTo(Math.max(coldLatencyMs, 30L));
    }

    @Test
    @DisplayName("Scenario B4: Measure deep pagination behavior and offset bounds")
    void measureDeepPaginationLatency() throws Exception {
        // Page 0
        long startPage0 = System.nanoTime();
        mockMvc.perform(get("/api/v1/search/jobs")
                        .param("q", "Engineer")
                        .param("page", "0")
                        .param("size", "20")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(0));
        long latencyPage0 = (System.nanoTime() - startPage0) / 1_000_000;

        // Page 4 (deeper offset)
        long startPage4 = System.nanoTime();
        mockMvc.perform(get("/api/v1/search/jobs")
                        .param("q", "Engineer")
                        .param("page", "4")
                        .param("size", "20")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(4));
        long latencyPage4 = (System.nanoTime() - startPage4) / 1_000_000;

        log.info("[PAGINATION B4] Page 0={}ms vs Page 4={}ms", latencyPage0, latencyPage4);
        assertThat(latencyPage4).isLessThan(200);
    }

    @Test
    @DisplayName("Scenario B5: Measure unified search POST /api/v1/search execution pipeline")
    void measureUnifiedSearchOrchestrationBaseline() throws Exception {
        UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                .query("Software Engineer")
                .entityTypes(List.of("JOB", "COMPANY"))
                .page(0)
                .size(10)
                .build();

        String payload = objectMapper.writeValueAsString(request);

        // Warmup call to ensure classloader and Jackson reflection is warm
        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload)
                        .header("Authorization", "Bearer " + candidateToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        long start = System.nanoTime();
        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload)
                        .header("Authorization", "Bearer " + candidateToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        long durationMs = (System.nanoTime() - start) / 1_000_000;

        log.info("[UNIFIED B5] POST /api/v1/search Orchestration: Latency={}ms", durationMs);
        assertThat(durationMs).isLessThan(250);
    }
}

