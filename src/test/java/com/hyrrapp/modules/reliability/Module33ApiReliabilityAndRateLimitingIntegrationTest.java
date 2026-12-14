package com.hyrrapp.modules.reliability;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.ErrorResponse;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.common.exception.IdempotencyConflictException;
import com.hyrrapp.common.exception.IdempotencyInProgressException;
import com.hyrrapp.config.NoOpRateLimitService;
import com.hyrrapp.config.RateLimitService;
import com.hyrrapp.config.RateLimiterProperties;
import com.hyrrapp.config.RateLimitingFilter;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.ApiIdempotencyRecord;
import com.hyrrapp.modules.company.entity.IdempotencyOperationStatus;
import com.hyrrapp.modules.company.repository.ApiIdempotencyRecordRepository;
import com.hyrrapp.modules.company.service.IdempotencyService;
import com.hyrrapp.modules.jobs.controller.JobManagementController;
import com.hyrrapp.modules.jobs.dto.JobCreateRequest;
import com.hyrrapp.modules.jobs.dto.JobResponse;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@SpringBootTest
@DisplayName("Module 33: API Reliability, Rate Limiting, Idempotency & Performance Integration Test")
class Module33ApiReliabilityAndRateLimitingIntegrationTest {

    @Autowired
    private RateLimiterProperties rateLimiterProperties;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IdempotencyService idempotencyService;

    @Autowired
    private ApiIdempotencyRecordRepository idempotencyRecordRepository;

    @Autowired
    private GlobalExceptionHandler globalExceptionHandler;

    @MockitoBean
    private JobManagementService jobManagementService;

    private RateLimitingFilter rateLimitingFilter;
    private NoOpRateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        rateLimitService = new NoOpRateLimitService();
        rateLimiterProperties.setEnabled(true);
        rateLimiterProperties.setRequestsPerMinute(1000);
        rateLimiterProperties.setJobMutationRequestsPerMinute(3); // Lower threshold for testing
        rateLimiterProperties.setTrustForwardedHeaders(false);
        rateLimiterProperties.setTrustedProxies(List.of("127.0.0.1", "0:0:0:0:0:0:0:1", "::1"));

        rateLimitingFilter = new RateLimitingFilter(rateLimiterProperties, objectMapper, rateLimitService);
        idempotencyRecordRepository.deleteAll();
    }

    @Test
    @DisplayName("Rate Limiting: Requests below threshold succeed and return standard rate limit headers")
    void testRateLimitingBelowThreshold() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/jobs/manage");
        request.setRemoteAddr("192.168.1.50");
        MockHttpServletResponse response = new MockHttpServletResponse();

        AtomicInteger filterChainInvoked = new AtomicInteger(0);
        FilterChain filterChain = (req, res) -> filterChainInvoked.incrementAndGet();

        rateLimitingFilter.doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        assertThat(filterChainInvoked.get()).isEqualTo(1);
        assertThat(response.getHeader("X-RateLimit-Limit")).isEqualTo("3");
        assertThat(response.getHeader("X-RateLimit-Remaining")).isEqualTo("2");
        assertThat(response.getHeader("X-RateLimit-Reset")).isNotNull();
    }

    @Test
    @DisplayName("Rate Limiting: Exceeding threshold returns 429 Too Many Requests with Retry-After and ErrorResponse")
    void testRateLimitingExceededReturns429() throws ServletException, IOException {
        String clientIp = "192.168.1.99";

        // Consume 3 allowed requests
        for (int i = 0; i < 3; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/jobs/manage");
            req.setRemoteAddr(clientIp);
            MockHttpServletResponse res = new MockHttpServletResponse();
            rateLimitingFilter.doFilter(req, res, (r, s) -> {});
            assertThat(res.getStatus()).isEqualTo(HttpStatus.OK.value());
        }

        // 4th request must be rejected with 429
        MockHttpServletRequest rejectedReq = new MockHttpServletRequest("POST", "/api/v1/jobs/manage");
        rejectedReq.setRemoteAddr(clientIp);
        MockHttpServletResponse rejectedRes = new MockHttpServletResponse();

        AtomicInteger filterChainInvoked = new AtomicInteger(0);
        rateLimitingFilter.doFilter(rejectedReq, rejectedRes, (r, s) -> filterChainInvoked.incrementAndGet());

        assertThat(rejectedRes.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
        assertThat(filterChainInvoked.get()).isEqualTo(0);
        assertThat(rejectedRes.getHeader("Retry-After")).isNotNull();
        assertThat(rejectedRes.getHeader("X-RateLimit-Remaining")).isEqualTo("0");

        ErrorResponse errorResponse = objectMapper.readValue(rejectedRes.getContentAsString(), ErrorResponse.class);
        assertThat(errorResponse.isSuccess()).isFalse();
        assertThat(errorResponse.getStatus()).isEqualTo(429);
        assertThat(errorResponse.getCode()).isEqualTo(ErrorCode.RATE_LIMIT_EXCEEDED.name());
        assertThat(errorResponse.getMessage()).contains("Rate limit exceeded for job_mutation");
    }

    @Test
    @DisplayName("Rate Limiting: Anti-Spoofing rejects spoofed X-Forwarded-For when remote address is untrusted")
    void testAntiSpoofingRejectsUntrustedForwardedHeader() throws ServletException, IOException {
        String untrustedRemoteIp = "203.0.113.195";

        // Client attempts to spoof IP by sending random X-Forwarded-For headers
        for (int i = 0; i < 3; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/jobs/manage");
            req.setRemoteAddr(untrustedRemoteIp); // Untrusted external client
            req.addHeader("X-Forwarded-For", "10.0.0." + i); // Fake spoofed IPs
            MockHttpServletResponse res = new MockHttpServletResponse();
            rateLimitingFilter.doFilter(req, res, (r, s) -> {});
            assertThat(res.getStatus()).isEqualTo(HttpStatus.OK.value());
        }

        // The 4th request from same untrustedRemoteIp with yet another fake IP must still be rejected!
        MockHttpServletRequest spoofedReq = new MockHttpServletRequest("POST", "/api/v1/jobs/manage");
        spoofedReq.setRemoteAddr(untrustedRemoteIp);
        spoofedReq.addHeader("X-Forwarded-For", "10.0.0.99");
        MockHttpServletResponse spoofedRes = new MockHttpServletResponse();

        rateLimitingFilter.doFilter(spoofedReq, spoofedRes, (r, s) -> {});
        assertThat(spoofedRes.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
    }

    @Test
    @DisplayName("Rate Limiting: Trusted proxy remote address safely extracts legitimate X-Forwarded-For client IP")
    void testTrustedProxyExtractsForwardedIp() throws ServletException, IOException {
        rateLimiterProperties.setTrustForwardedHeaders(true);
        String trustedProxyIp = "127.0.0.1";
        String clientIpA = "198.51.100.1";
        String clientIpB = "198.51.100.2";

        // Consume all 3 quota for clientIpA via trusted proxy
        for (int i = 0; i < 3; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/jobs/manage");
            req.setRemoteAddr(trustedProxyIp);
            req.addHeader("X-Forwarded-For", clientIpA);
            MockHttpServletResponse res = new MockHttpServletResponse();
            rateLimitingFilter.doFilter(req, res, (r, s) -> {});
            assertThat(res.getStatus()).isEqualTo(HttpStatus.OK.value());
        }

        // Client A is now throttled
        MockHttpServletRequest reqA = new MockHttpServletRequest("POST", "/api/v1/jobs/manage");
        reqA.setRemoteAddr(trustedProxyIp);
        reqA.addHeader("X-Forwarded-For", clientIpA);
        MockHttpServletResponse resA = new MockHttpServletResponse();
        rateLimitingFilter.doFilter(reqA, resA, (r, s) -> {});
        assertThat(resA.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());

        // Client B arriving through the same trusted proxy is NOT throttled (distinct client identity)
        MockHttpServletRequest reqB = new MockHttpServletRequest("POST", "/api/v1/jobs/manage");
        reqB.setRemoteAddr(trustedProxyIp);
        reqB.addHeader("X-Forwarded-For", clientIpB);
        MockHttpServletResponse resB = new MockHttpServletResponse();
        rateLimitingFilter.doFilter(reqB, resB, (r, s) -> {});
        assertThat(resB.getStatus()).isEqualTo(HttpStatus.OK.value());
    }

    @Test
    @DisplayName("Idempotency: Replaying same key and same payload returns cached response without side effect")
    void testIdempotencyReplaySameKeySamePayload() {
        String key = "idem-test-key-001";
        String opType = "JOB_CREATION";
        String actor = "recruiter@hyrrapp.com";
        Map<String, Object> payload = Map.of("title", "Senior Software Engineer", "salary", 150000);

        // First attempt - not cached yet
        Optional<IdempotencyService.IdempotencyExecutionResult> result1 =
                idempotencyService.startOrCheckOperation(key, opType, actor, payload);
        assertThat(result1).isEmpty();

        // Simulate successful job creation and complete operation
        JobResponse responseData = JobResponse.builder()
                .id(101L)
                .title("Senior Software Engineer")
                .status("ACTIVE")
                .build();
        idempotencyService.completeOperation(key, opType, actor, responseData, HttpStatus.CREATED.value(), "101");

        // Second attempt with exact same key and payload - must return cached result
        Optional<IdempotencyService.IdempotencyExecutionResult> result2 =
                idempotencyService.startOrCheckOperation(key, opType, actor, payload);

        assertThat(result2).isPresent();
        assertThat(result2.get().isCached()).isTrue();
        assertThat(result2.get().getStatusCode()).isEqualTo(HttpStatus.CREATED.value());
        assertThat(result2.get().getResponsePayload()).contains("Senior Software Engineer");
        assertThat(result2.get().getResourceId()).isEqualTo("101");
    }

    @Test
    @DisplayName("Idempotency: Replaying same key with different payload throws 409 IdempotencyConflictException")
    void testIdempotencyConflictDifferentPayload() {
        String key = "idem-test-conflict-002";
        String opType = "JOB_CREATION";
        String actor = "recruiter@hyrrapp.com";
        Map<String, Object> payloadOriginal = Map.of("title", "Original Job Title");
        Map<String, Object> payloadTampered = Map.of("title", "Different Job Title");

        idempotencyService.startOrCheckOperation(key, opType, actor, payloadOriginal);

        assertThatThrownBy(() -> idempotencyService.startOrCheckOperation(key, opType, actor, payloadTampered))
                .isInstanceOf(IdempotencyConflictException.class)
                .hasMessageContaining("has already been used with a different request payload");
    }

    @Test
    @DisplayName("Idempotency: Concurrent execution using same key throws 409 IdempotencyInProgressException")
    void testIdempotencyInProgressConcurrency() {
        String key = "idem-test-progress-003";
        String opType = "JOB_CREATION";
        String actor = "recruiter@hyrrapp.com";
        Map<String, Object> payload = Map.of("title", "Concurrent Job");

        // First thread acquires lock (record status is PENDING)
        idempotencyService.startOrCheckOperation(key, opType, actor, payload);

        // Concurrent thread with same key and payload while still PENDING
        assertThatThrownBy(() -> idempotencyService.startOrCheckOperation(key, opType, actor, payload))
                .isInstanceOf(IdempotencyInProgressException.class)
                .hasMessageContaining("is currently being processed");
    }

    @Test
    @DisplayName("Idempotency: Actor isolation ensures different actors do not interfere or collide on keys")
    void testIdempotencyActorIsolation() {
        String key = "shared-uuid-key";
        String opType = "JOB_CREATION";
        String actor1 = "user1@company.com";
        String actor2 = "user2@company.com";
        Map<String, Object> payload = Map.of("title", "Isolated Job");

        Optional<IdempotencyService.IdempotencyExecutionResult> r1 =
                idempotencyService.startOrCheckOperation(key, opType, actor1, payload);
        assertThat(r1).isEmpty();

        // Actor 2 can also register the same key name because it's isolated per actor
        Optional<IdempotencyService.IdempotencyExecutionResult> r2 =
                idempotencyService.startOrCheckOperation(key, opType, actor2, payload);
        assertThat(r2).isEmpty();
    }

    @Test
    @DisplayName("Exception Handling: IdempotencyConflictException returns 409 Conflict with IDEMPOTENCY_CONFLICT")
    void testExceptionHandlerIdempotencyConflict() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/jobs/manage");
        IdempotencyConflictException ex = new IdempotencyConflictException("Conflict with payload");

        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleIdempotencyConflictException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(ErrorCode.IDEMPOTENCY_CONFLICT.name());
        assertThat(response.getBody().getStatus()).isEqualTo(409);
    }

    @Test
    @DisplayName("Exception Handling: IdempotencyInProgressException returns 409 Conflict with Retry-After header")
    void testExceptionHandlerIdempotencyInProgress() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/jobs/manage");
        IdempotencyInProgressException ex = new IdempotencyInProgressException("Operation in progress");

        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleIdempotencyInProgressException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getHeaders().getFirst("Retry-After")).isEqualTo("5");
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(ErrorCode.IDEMPOTENCY_IN_PROGRESS.name());
    }

    @Test
    @DisplayName("Exception Handling: ObjectOptimisticLockingFailureException returns 409 Conflict with CONCURRENCY_CONFLICT")
    void testExceptionHandlerOptimisticLocking() {
        MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/api/v1/jobs/manage/101");
        ObjectOptimisticLockingFailureException ex =
                new ObjectOptimisticLockingFailureException("JobEntity", 101L);

        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleOptimisticLockException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(ErrorCode.CONCURRENCY_CONFLICT.name());
        assertThat(response.getBody().getMessage()).contains("modified concurrently by another transaction");
    }

    @Test
    @DisplayName("Controller Idempotency: JobManagementController.createJob prevents duplicate creation on duplicate submission")
    void testJobManagementControllerCreateJobIdempotency() {
        JobManagementController controller = new JobManagementController(jobManagementService);
        controller.setIdempotencyService(idempotencyService);
        controller.setObjectMapper(objectMapper);

        UserPrincipal userPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("recruiter@hyrrapp.com")
                .role(com.hyrrapp.modules.auth.entity.Role.RECRUITER)
                .authorities(Collections.singletonList(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .enabled(true)
                .build();

        JobCreateRequest request = JobCreateRequest.builder()
                .title("Staff Reliability Architect")
                .description("Build rock-solid backend infrastructure.")
                .employmentType("FULL_TIME")
                .location("San Francisco, CA")
                .build();

        JobResponse expectedResponse = JobResponse.builder()
                .id(555L)
                .title("Staff Reliability Architect")
                .status("ACTIVE")
                .build();

        when(jobManagementService.createJob(any(JobCreateRequest.class), eq("recruiter@hyrrapp.com"), eq(1L)))
                .thenReturn(expectedResponse);

        String idempotencyKey = "req-idem-staff-555";

        // First call - invokes jobManagementService and returns CREATED (201)
        ResponseEntity<ApiResponse<JobResponse>> res1 = controller.createJob(idempotencyKey, request, userPrincipal);
        assertThat(res1.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(res1.getBody()).isNotNull();
        assertThat(res1.getBody().getData().getId()).isEqualTo(555L);
        verify(jobManagementService, times(1)).createJob(any(), any(), any());

        // Duplicate second call - returns cached response without invoking jobManagementService again!
        ResponseEntity<ApiResponse<JobResponse>> res2 = controller.createJob(idempotencyKey, request, userPrincipal);
        assertThat(res2.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(res2.getBody()).isNotNull();
        assertThat(res2.getBody().getData().getId()).isEqualTo(555L);
        verify(jobManagementService, times(1)).createJob(any(), any(), any()); // Still 1 invocation!
    }

    @Test
    @DisplayName("Pagination Bounds: JobManagementController clamps negative page and oversized size parameters")
    void testJobManagementControllerPaginationClamping() {
        JobManagementController controller = new JobManagementController(jobManagementService);
        UserPrincipal userPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("recruiter@hyrrapp.com")
                .role(com.hyrrapp.modules.auth.entity.Role.RECRUITER)
                .authorities(Collections.singletonList(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .enabled(true)
                .build();

        when(jobManagementService.getDrafts(any(), any(), any(Pageable.class)))
                .thenAnswer(invocation -> {
                    Pageable p = invocation.getArgument(2);
                    assertThat(p.getPageNumber()).isEqualTo(0); // Clamped from -5 to 0
                    assertThat(p.getPageSize()).isEqualTo(100);  // Clamped from 5000 to 100
                    return com.hyrrapp.common.api.PageResponse.<JobResponse>builder()
                            .content(List.of())
                            .page(0)
                            .size(100)
                            .totalElements(0)
                            .totalPages(0)
                            .first(true)
                            .last(true)
                            .build();
                });

        // Request with negative page (-5) and massive page size (5000)
        ResponseEntity<?> response = controller.getDrafts(null, -5, 5000, userPrincipal);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
