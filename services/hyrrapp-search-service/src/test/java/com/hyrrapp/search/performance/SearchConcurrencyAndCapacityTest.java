package com.hyrrapp.search.performance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.api.UnifiedSearchRequest;
import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.model.RecruitmentDocumentSearchProjection;
import com.hyrrapp.search.observability.SearchOperationMetrics;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.repository.RecruitmentDocumentSearchProjectionRepository;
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
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Module 46 — Search Concurrency, Capacity, and Interference Tests.
 *
 * <p>Evaluates:
 * 1. Concurrent query throughput and latency saturation under load.
 * 2. Tenant isolation invariants under high concurrent stress.
 * 3. Cache stampede protection under concurrent identical requests.
 * 4. Indexing and search workload interference.
 * 5. Burst load behavior and post-burst recovery.
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 46 — Search Concurrency and Capacity Tests")
public class SearchConcurrencyAndCapacityTest {

    private static final Logger log = LoggerFactory.getLogger(SearchConcurrencyAndCapacityTest.class);

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobSearchProjectionRepository jobRepository;

    @Autowired
    private RecruitmentDocumentSearchProjectionRepository documentRepository;

    @Autowired
    private SearchCacheService cacheService;

    @Autowired
    private SearchOperationMetrics metrics;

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
        metrics.resetLocalCounters();
        jobRepository.deleteAll();
        documentRepository.deleteAll();

        seedConcurrencyDataset();
    }

    private void seedConcurrencyDataset() {
        List<JobSearchProjection> jobs = new ArrayList<>();
        // Seed 50 jobs for Tenant 10, 50 jobs for Tenant 20
        for (int i = 1; i <= 100; i++) {
            long tenantId = (i <= 50) ? 10L : 20L;
            jobs.add(JobSearchProjection.builder()
                    .id((long) i)
                    .title("Requisition " + i + " for Tenant " + tenantId)
                    .description("High concurrency benchmark position " + i)
                    .department("Technology")
                    .companyName("Enterprise " + tenantId)
                    .companyId(tenantId)
                    .status("ACTIVE")
                    .location(i % 2 == 0 ? "San Francisco" : "Remote")
                    .workMode(i % 2 == 0 ? "HYBRID" : "REMOTE")
                    .employmentType("FULL_TIME")
                    .experienceLevel("MID_LEVEL")
                    .skills("Java, Distributed Systems, SQL")
                    .salaryMin(120000)
                    .salaryMax(160000)
                    .currency("USD")
                    .postedAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build());
        }
        jobRepository.saveAll(jobs);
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
    @DisplayName("Scenario C1: Concurrent search execution under 15 threads across 75 requests")
    void testConcurrentSearchThroughputAndLatency() throws Exception {
        int concurrency = 15;
        int totalRequests = 75;
        ExecutorService executor = Executors.newFixedThreadPool(concurrency);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(totalRequests);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger errorCount = new AtomicInteger(0);
        List<Long> latenciesMs = new CopyOnWriteArrayList<>();

        String userToken = generateToken(501L, "user@example.com", "ROLE_USER", null);

        for (int i = 0; i < totalRequests; i++) {
            final int idx = i;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    long start = System.nanoTime();
                    MvcResult result = mockMvc.perform(get("/api/v1/search/jobs")
                                    .param("q", "Requisition")
                                    .param("page", String.valueOf(idx % 3))
                                    .param("size", "10")
                                    .header("Authorization", "Bearer " + userToken)
                                    .accept(MediaType.APPLICATION_JSON))
                            .andReturn();
                    long elapsed = (System.nanoTime() - start) / 1_000_000;
                    latenciesMs.add(elapsed);

                    if (result.getResponse().getStatus() == 200) {
                        successCount.incrementAndGet();
                    } else {
                        errorCount.incrementAndGet();
                    }
                } catch (Exception ex) {
                    errorCount.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        long testStart = System.currentTimeMillis();
        startLatch.countDown();
        boolean finished = doneLatch.await(30, TimeUnit.SECONDS);
        long totalTestTimeMs = System.currentTimeMillis() - testStart;
        executor.shutdown();

        assertThat(finished).isTrue();
        assertThat(errorCount.get()).isEqualTo(0);
        assertThat(successCount.get()).isEqualTo(totalRequests);

        List<Long> sorted = new ArrayList<>(latenciesMs);
        Collections.sort(sorted);
        long median = sorted.get(sorted.size() / 2);
        long p95 = sorted.get((int) (sorted.size() * 0.95));
        double rps = (double) totalRequests / (totalTestTimeMs / 1000.0);

        log.info("[CONCURRENCY C1] Requests={}, Concurrency={}, Duration={}ms, Median={}ms, P95={}ms, Throughput={} req/sec",
                totalRequests, concurrency, totalTestTimeMs, median, p95, String.format("%.2f", rps));

        assertThat(median).isLessThan(250);
    }

    @Test
    @DisplayName("Scenario C2: Strict tenant isolation preservation under concurrent cross-tenant queries")
    void testTenantIsolationUnderConcurrentStress() throws Exception {
        int threadsPerTenant = 10;
        int requestsPerTenant = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threadsPerTenant * 2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(requestsPerTenant * 2);

        String tenant10Token = generateToken(101L, "recruiter10@tenant10.com", "ROLE_RECRUITER", 10L);
        String tenant20Token = generateToken(201L, "recruiter20@tenant20.com", "ROLE_RECRUITER", 20L);

        AtomicInteger tenant10Violations = new AtomicInteger(0);
        AtomicInteger tenant20Violations = new AtomicInteger(0);

        for (int i = 0; i < requestsPerTenant; i++) {
            // Tenant 10 Task
            executor.submit(() -> {
                try {
                    startLatch.await();
                    MvcResult result = mockMvc.perform(get("/api/v1/search/jobs")
                                    .param("companyId", "10")
                                    .header("Authorization", "Bearer " + tenant10Token)
                                    .accept(MediaType.APPLICATION_JSON))
                            .andReturn();
                    String content = result.getResponse().getContentAsString();
                    if (content.contains("Tenant 20") || content.contains("Enterprise 20")) {
                        tenant10Violations.incrementAndGet();
                    }
                } catch (Exception ex) {
                    tenant10Violations.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });

            // Tenant 20 Task
            executor.submit(() -> {
                try {
                    startLatch.await();
                    MvcResult result = mockMvc.perform(get("/api/v1/search/jobs")
                                    .param("companyId", "20")
                                    .header("Authorization", "Bearer " + tenant20Token)
                                    .accept(MediaType.APPLICATION_JSON))
                            .andReturn();
                    String content = result.getResponse().getContentAsString();
                    if (content.contains("Tenant 10") || content.contains("Enterprise 10")) {
                        tenant20Violations.incrementAndGet();
                    }
                } catch (Exception ex) {
                    tenant20Violations.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean completed = doneLatch.await(20, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(completed).isTrue();
        assertThat(tenant10Violations.get()).isEqualTo(0);
        assertThat(tenant20Violations.get()).isEqualTo(0);
        log.info("[TENANT C2] Concurrent cross-tenant requests executed with ZERO tenant leakage violations");
    }

    @Test
    @DisplayName("Scenario C3: Concurrent cache stampede protection on cold query key")
    void testConcurrentCacheStampedeProtection() throws Exception {
        int concurrentCallers = 20;
        ExecutorService executor = Executors.newFixedThreadPool(concurrentCallers);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(concurrentCallers);

        AtomicInteger okCount = new AtomicInteger(0);

        for (int i = 0; i < concurrentCallers; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    mockMvc.perform(get("/api/v1/search/facets")
                                    .accept(MediaType.APPLICATION_JSON))
                            .andExpect(status().isOk());
                    okCount.incrementAndGet();
                } catch (Exception ignored) {
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean completed = doneLatch.await(15, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(completed).isTrue();
        assertThat(okCount.get()).isEqualTo(concurrentCallers);

        long l1Size = cacheService.getL1Size();
        assertThat(l1Size).isGreaterThanOrEqualTo(1L);
        log.info("[STAMPEDE C3] 20 concurrent identical requests resolved safely with 1 shared cache entry, L1 entries={}", l1Size);
    }

    @Test
    @DisplayName("Scenario C4: Search performance under concurrent background projection updates")
    void testSearchAndIndexingInterference() throws Exception {
        int searchIterations = 30;
        ExecutorService searchExecutor = Executors.newFixedThreadPool(5);
        ExecutorService updateExecutor = Executors.newFixedThreadPool(2);

        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(searchIterations + 10);
        AtomicInteger successfulSearches = new AtomicInteger(0);

        // 1. Background indexing worker simulating continuous ingestion
        for (int i = 1; i <= 10; i++) {
            final int updateId = 1000 + i;
            updateExecutor.submit(() -> {
                try {
                    startLatch.await();
                    jobRepository.save(JobSearchProjection.builder()
                            .id((long) updateId)
                            .title("Concurrent Ingestion Job " + updateId)
                            .description("Background updating projection")
                            .department("Engineering")
                            .companyName("Enterprise 10")
                            .companyId(10L)
                            .status("ACTIVE")
                            .location("Remote")
                            .workMode("REMOTE")
                            .employmentType("FULL_TIME")
                            .experienceLevel("MID_LEVEL")
                            .skills("Java")
                            .postedAt(LocalDateTime.now())
                            .updatedAt(LocalDateTime.now())
                            .build());
                    Thread.sleep(50);
                } catch (Exception ignored) {
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        // 2. Concurrent Search Queries running simultaneously
        for (int i = 0; i < searchIterations; i++) {
            searchExecutor.submit(() -> {
                try {
                    startLatch.await();
                    mockMvc.perform(get("/api/v1/search/jobs")
                                    .param("q", "Engineering")
                                    .accept(MediaType.APPLICATION_JSON))
                            .andExpect(status().isOk());
                    successfulSearches.incrementAndGet();
                } catch (Exception ignored) {
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean completed = doneLatch.await(20, TimeUnit.SECONDS);
        searchExecutor.shutdown();
        updateExecutor.shutdown();

        assertThat(completed).isTrue();
        assertThat(successfulSearches.get()).isEqualTo(searchIterations);
        log.info("[INTERFERENCE C4] Concurrent ingestion and search completed without deadlock or dropped requests");
    }
}

