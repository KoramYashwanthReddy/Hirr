package com.hyrrapp.common.observability;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.observability.correlation.W3CTraceContext;
import com.hyrrapp.common.observability.dto.*;
import com.hyrrapp.common.observability.entity.ObservabilityInvestigationTraceEntity;
import com.hyrrapp.common.observability.entity.ObservabilityLoggingConfigEntity;
import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.common.observability.repository.ObservabilityInvestigationTraceRepository;
import com.hyrrapp.common.observability.repository.ObservabilityLoggingConfigRepository;
import com.hyrrapp.common.observability.service.impl.ObservabilityInvestigationServiceImpl;
import com.hyrrapp.common.observability.tracing.*;
import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.config.CorrelationFilter;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module106ObservabilityCorrelationAndTracingTest {

    @Mock
    private ObservabilityInvestigationTraceRepository traceRepository;

    @Mock
    private ObservabilityLoggingConfigRepository loggingConfigRepository;

    private DefaultTracer tracer;
    private InMemorySpanExporter spanExporter;
    private TracingProperties tracingProperties;
    private ObservabilityInvestigationServiceImpl investigationService;
    private CorrelationFilter correlationFilter;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;

    @BeforeEach
    void setUp() {
        CorrelationContext.clear();
        TraceContext.clear();
        MDC.clear();

        tracingProperties = new TracingProperties();
        tracingProperties.setEnabled(true);
        tracingProperties.setServiceName("hyrrapp-test");
        tracingProperties.setEnvironment("test");
        tracingProperties.setSampleRate(1.0);
        tracingProperties.setInMemoryCapacity(500);

        spanExporter = new InMemorySpanExporter(500);
        tracer = new DefaultTracer(tracingProperties, spanExporter);

        correlationFilter = new CorrelationFilter(null, tracer);

        investigationService = new ObservabilityInvestigationServiceImpl(
                tracer,
                traceRepository,
                loggingConfigRepository,
                objectMapper
        );

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        when(traceRepository.save(any(ObservabilityInvestigationTraceEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(loggingConfigRepository.save(any(ObservabilityLoggingConfigEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        CorrelationContext.clear();
        TraceContext.clear();
        MDC.clear();
    }

    @Test
    @DisplayName("INV-OBS-01: Generates safe UUID when incoming correlation ID is missing")
    void testCorrelationId_GeneratedWhenMissing() {
        String generated = CorrelationContext.sanitizeOrGenerate(null);
        assertNotNull(generated);
        assertEquals(36, generated.length(), "UUID must be exactly 36 characters");

        String blankGenerated = CorrelationContext.sanitizeOrGenerate("   ");
        assertNotNull(blankGenerated);
        assertEquals(36, blankGenerated.length());
    }

    @Test
    @DisplayName("INV-OBS-01: Preserves valid incoming bounded correlation identifier")
    void testCorrelationId_ValidIncomingPreserved() {
        String validId = "corr-user-flow-1234";
        String sanitized = CorrelationContext.sanitizeOrGenerate(validId);
        assertEquals("corr-user-flow-1234", sanitized);
    }

    @Test
    @DisplayName("INV-OBS-01: Rejects and neutralizes CRLF injection and control characters")
    void testCorrelationId_MalformedOrCrlfRejected() {
        String malicious = "corr-test\r\nSet-Cookie: session=hijacked<script>";
        String safe = CorrelationContext.sanitizeOrGenerate(malicious);
        assertFalse(safe.contains("\r"), "Must not contain carriage return");
        assertFalse(safe.contains("\n"), "Must not contain newline");
        assertEquals(36, safe.length(), "Must fall back to standard 36-char UUID");
    }

    @Test
    @DisplayName("INV-OBS-01 & INV-OBS-03: CorrelationFilter sets response headers and guarantees MDC cleanup")
    void testCorrelationFilter_ResponseHeadersAndMdcCleanup() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/jobs/search");
        request.addHeader(CorrelationContext.HEADER_REQUEST_ID, "req-search-9999");
        request.addHeader(CorrelationContext.HEADER_CORRELATION_ID, "corr-search-9999");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain filterChain = new MockFilterChain();

        correlationFilter.doFilter(request, response, filterChain);

        // Headers must be present on response
        assertEquals("req-search-9999", response.getHeader(CorrelationContext.HEADER_REQUEST_ID));
        assertEquals("corr-search-9999", response.getHeader(CorrelationContext.HEADER_CORRELATION_ID));
        assertNotNull(response.getHeader(W3CTraceContext.HEADER_TRACEPARENT));
        assertTrue(response.getHeader(W3CTraceContext.HEADER_TRACEPARENT).startsWith("00-"));

        // MDC must be completely cleaned up (INV-OBS-03)
        assertNull(MDC.get(CorrelationContext.MDC_KEY_REQUEST_ID), "MDC requestId must be cleared");
        assertNull(MDC.get(CorrelationContext.MDC_KEY_CORRELATION_ID), "MDC correlationId must be cleared");
        assertNull(MDC.get(CorrelationContext.MDC_KEY_TRACE_ID), "MDC traceId must be cleared");
    }

    @Test
    @DisplayName("INV-OBS-03: Concurrency isolation ensures parallel threads do not leak correlation context")
    void testConcurrency_MdcContextIsolatedAcrossThreads() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch latch = new CountDownLatch(2);
        AtomicReference<String> thread1Cid = new AtomicReference<>();
        AtomicReference<String> thread2Cid = new AtomicReference<>();

        executor.submit(() -> {
            try {
                CorrelationContext.setCorrelationId("corr-worker-alpha-001");
                Thread.sleep(30);
                thread1Cid.set(CorrelationContext.getCorrelationId());
            } catch (Exception ignored) {
            } finally {
                CorrelationContext.clear();
                latch.countDown();
            }
        });

        executor.submit(() -> {
            try {
                CorrelationContext.setCorrelationId("corr-worker-beta-002");
                Thread.sleep(30);
                thread2Cid.set(CorrelationContext.getCorrelationId());
            } catch (Exception ignored) {
            } finally {
                CorrelationContext.clear();
                latch.countDown();
            }
        });

        assertTrue(latch.await(3, TimeUnit.SECONDS));
        executor.shutdown();

        assertEquals("corr-worker-alpha-001", thread1Cid.get());
        assertEquals("corr-worker-beta-002", thread2Cid.get());
    }

    @Test
    @DisplayName("INV-OBS-02: W3C Trace Context establishes valid parent-child span hierarchy")
    void testTraceContext_W3CTraceparentFormatAndHierarchy() {
        TraceSpan serverSpan = tracer.startSpan("HTTP GET /api/v1/support/tickets", SpanKind.SERVER);
        assertNotNull(serverSpan.getTraceId());
        assertEquals(32, serverSpan.getTraceId().length(), "TraceId must be 32 hex chars");
        assertEquals(16, serverSpan.getSpanId().length(), "SpanId must be 16 hex chars");
        assertNull(serverSpan.getParentSpanId(), "Root span must have null parentSpanId");

        // Child span
        TraceSpan clientSpan = tracer.startSpan("HTTP POST notifications.internal", SpanKind.CLIENT,
                serverSpan.getTraceId(), serverSpan.getSpanId());
        assertEquals(serverSpan.getTraceId(), clientSpan.getTraceId(), "Child must inherit traceId");
        assertEquals(serverSpan.getSpanId(), clientSpan.getParentSpanId(), "Child parentSpanId must match parent spanId");

        tracer.endSpan(clientSpan);
        tracer.endSpan(serverSpan);

        List<TraceSpan> spans = spanExporter.getFinishedSpans();
        assertTrue(spans.size() >= 2);
    }

    @Test
    @DisplayName("INV-OBS-04: TraceContextDecorator propagates parent trace & correlation context to async worker")
    void testTraceContextDecorator_PropagatesToAsyncWorker() throws Exception {
        CorrelationContext.setCorrelationId("corr-async-parent-123");
        TraceSpan parentSpan = tracer.startSpan("Parent Web Request", SpanKind.SERVER);

        TraceContextDecorator decorator = new TraceContextDecorator();
        AtomicReference<String> asyncCid = new AtomicReference<>();
        AtomicReference<String> asyncTraceId = new AtomicReference<>();

        Runnable asyncTask = decorator.decorate(() -> {
            asyncCid.set(CorrelationContext.getCorrelationId());
            asyncTraceId.set(TraceContext.currentSpan().map(TraceSpan::getTraceId).orElse("none"));
        });

        Thread asyncThread = new Thread(asyncTask);
        asyncThread.start();
        asyncThread.join();

        assertEquals("corr-async-parent-123", asyncCid.get(), "Async worker must inherit correlation ID");
        assertEquals(parentSpan.getTraceId(), asyncTraceId.get(), "Async worker must inherit trace ID");

        tracer.endSpan(parentSpan);
    }

    @Test
    @DisplayName("INV-OBS-05: Independent background job context generates isolated root context and cleans up")
    void testBackgroundJobExecution_FreshOperationContext() {
        AtomicReference<String> capturedJobId = new AtomicReference<>();
        AtomicReference<String> capturedCid = new AtomicReference<>();

        investigationService.executeWithJobContext("OUTBOX_SWEEPER", "job-outbox-456", () -> {
            capturedJobId.set(MDC.get(CorrelationContext.MDC_KEY_JOB_ID));
            capturedCid.set(MDC.get(CorrelationContext.MDC_KEY_CORRELATION_ID));
        });

        assertEquals("job-outbox-456", capturedJobId.get());
        assertEquals("job-job-outbox-456", capturedCid.get());
        assertNull(MDC.get(CorrelationContext.MDC_KEY_JOB_ID), "Job context must be cleaned up in finally block");
    }

    @Test
    @DisplayName("INV-OBS-05: Retried operation preserves logical root correlation and tracks retry attempt")
    void testRetryExecution_PreservesRootCorrelationAndTracksAttempt() throws Exception {
        AtomicReference<String> capturedCid = new AtomicReference<>();
        AtomicReference<String> capturedAttempt = new AtomicReference<>();

        String result = investigationService.executeWithRetry("PaymentGatewayCall", "corr-payment-789", 2, () -> {
            capturedCid.set(MDC.get(CorrelationContext.MDC_KEY_CORRELATION_ID));
            capturedAttempt.set(MDC.get("retryAttempt"));
            return "SUCCESS";
        });

        assertEquals("SUCCESS", result);
        assertEquals("corr-payment-789", capturedCid.get());
        assertEquals("2", capturedAttempt.get());
        assertNull(MDC.get("retryAttempt"), "Retry attribute must be cleaned up");
    }

    @Test
    @DisplayName("INV-OBS-06: SensitiveDataRedactor scrubs passwords, JWTs, API keys, credit cards and CVV")
    void testSensitiveDataRedactor_MasksCredentialsTokensAndCards() {
        String input = "User password=\"SecretPass123!\" with token Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.e30.signature and card 4111111111111111 cvv=\"456\"";
        String redacted = SensitiveDataRedactor.redact(input);

        assertFalse(redacted.contains("SecretPass123!"), "Password must be redacted");
        assertFalse(redacted.contains("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9"), "JWT must be redacted");
        assertFalse(redacted.contains("4111111111111111"), "Credit card must be redacted");
        assertFalse(redacted.contains("456"), "CVV must be redacted");
        assertTrue(redacted.contains("[REDACTED]"));
    }

    @Test
    @DisplayName("INV-OBS-06: Log sanitization neutralizes CRLF injection attempts")
    void testLogSanitization_NeutralizesCrlfInjection() {
        String injection = "Normal log message\r\n[CRITICAL] Malicious forged log entry";
        String sanitized = SensitiveDataRedactor.sanitizeLogMessage(injection);

        assertFalse(sanitized.contains("\r"), "Must not contain carriage returns");
        assertFalse(sanitized.contains("\n"), "Must not contain newlines");
        assertTrue(sanitized.contains("Normal log message"));
        assertTrue(sanitized.contains("[CRITICAL] Malicious forged log entry"));
    }

    @Test
    @DisplayName("INV-OBS-07 & 08: Dynamic log level update modifies Logback runtime and persists override")
    void testDynamicLogLevelUpdate_UpdatesLogbackAndPersists() {
        UpdateLogLevelRequest req = UpdateLogLevelRequest.builder()
                .loggerName("com.hyrrapp.modules.support.test")
                .level("DEBUG")
                .reason("Investigating test scenario")
                .build();

        ObservabilityConfigDto config = investigationService.updateLogLevel(req, adminPrincipal);
        assertNotNull(config);
        verify(loggingConfigRepository).save(any(ObservabilityLoggingConfigEntity.class));
    }

    @Test
    @DisplayName("INV-OBS-08: Trace simulation creates correlated spans and persists investigation record")
    void testTraceSimulation_GeneratesRootAndChildSpans() {
        SimulateTraceRequest req = SimulateTraceRequest.builder()
                .scenario("INTERNAL_SERVICE_CALL")
                .customCorrelationId("corr-sim-test-999")
                .simulateChildSpans(true)
                .build();

        SimulateTraceResultDto res = investigationService.simulateCorrelatedTrace(req, adminPrincipal);
        assertNotNull(res);
        assertEquals("corr-sim-test-999", res.getCorrelationId());
        assertEquals("OK", res.getStatus());
        assertTrue(res.getSpansCreated() >= 3, "Must create root, client, and DB child spans");

        verify(traceRepository).save(any(ObservabilityInvestigationTraceEntity.class));
    }
}

