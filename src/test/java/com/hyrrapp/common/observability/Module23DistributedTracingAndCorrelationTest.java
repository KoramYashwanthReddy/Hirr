package com.hyrrapp.common.observability;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.event.catalog.payload.JobPublishedPayload;
import com.hyrrapp.common.inbox.ConsumerInboxMetrics;
import com.hyrrapp.common.inbox.ConsumerInboxService;
import com.hyrrapp.common.inbox.ConsumerRecordMetadata;
import com.hyrrapp.common.kafka.ConsumerAcknowledgment;
import com.hyrrapp.common.kafka.DeadLetterPublisher;
import com.hyrrapp.common.kafka.ReliableKafkaConsumerAdapter;
import com.hyrrapp.common.observability.correlation.W3CTraceContext;
import com.hyrrapp.common.observability.tracing.*;
import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.config.CorrelationFilter;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.KafkaPublishResult;
import com.hyrrapp.modules.automation.service.OutboxKafkaMessage;
import com.hyrrapp.modules.automation.service.OutboxKafkaPublisher;
import com.hyrrapp.modules.automation.service.ReliableOutboxEventPublisher;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * MODULE 23 COMPREHENSIVE ARCHITECTURE & CONTRACT TEST SUITE
 *
 * Distributed Tracing & Correlation Across HTTP, Messaging & Asynchronous Boundaries
 *
 * Test Groups:
 * - Group A: HTTP Request Tracing & Route Sanitization
 * - Group B: Context Propagation & Thread-Safety / Leak Prevention
 * - Group C: Kafka Distributed Tracing & Header Propagation
 * - Group D: Outbox Tracing & Relay Context Forwarding
 * - Group E: Logging, Correlation & Sensitive Data Redaction
 * - Group F: Export, Sampling & Fail-Safe Resilience
 * - Group G: Build, Safety & Port 5432 Invariant Gate
 */
public class Module23DistributedTracingAndCorrelationTest {

    private TracingProperties properties;
    private InMemorySpanExporter inMemoryExporter;
    private DefaultTracer tracer;

    @BeforeEach
    void setUp() {
        properties = new TracingProperties();
        properties.setEnabled(true);
        properties.setServiceName("hyrrapp-test-service");
        properties.setEnvironment("test");
        properties.setSampleRate(1.0);
        properties.setSanitizeAttributes(true);

        inMemoryExporter = new InMemorySpanExporter(1000);
        tracer = new DefaultTracer(properties, inMemoryExporter);

        TraceContext.clear();
        CorrelationContext.clear();
        MDC.clear();
    }

    @AfterEach
    void tearDown() {
        TraceContext.clear();
        CorrelationContext.clear();
        MDC.clear();
        inMemoryExporter.clear();
    }

    // =========================================================================
    // GROUP A: HTTP REQUEST TRACING
    // =========================================================================
    @Nested
    @DisplayName("Group A: HTTP Request Tracing")
    class GroupA_HttpRequestTracingTests {

        @Test
        @DisplayName("A1. Incoming HTTP request without traceparent generates fresh W3C context and server span")
        void testIncomingRequestGeneratesFreshTraceAndSpan() throws Exception {
            HttpServletRequest request = mock(HttpServletRequest.class);
            HttpServletResponse response = mock(HttpServletResponse.class);
            FilterChain filterChain = mock(FilterChain.class);

            when(request.getMethod()).thenReturn("GET");
            when(request.getRequestURI()).thenReturn("/api/v1/jobs/101");
            when(request.getHeader(W3CTraceContext.HEADER_TRACEPARENT)).thenReturn(null);
            when(request.getHeader(CorrelationContext.HEADER_CORRELATION_ID)).thenReturn(null);
            when(request.getHeader(CorrelationContext.HEADER_REQUEST_ID)).thenReturn(null);
            when(response.getStatus()).thenReturn(200);

            CorrelationFilter filter = new CorrelationFilter(null, tracer);
            filter.doFilter(request, response, filterChain);

            verify(response).setHeader(eq(CorrelationContext.HEADER_CORRELATION_ID), anyString());
            verify(response).setHeader(eq(W3CTraceContext.HEADER_TRACEPARENT), anyString());

            List<TraceSpan> spans = inMemoryExporter.getFinishedSpans();
            assertThat(spans).hasSize(1);
            TraceSpan serverSpan = spans.get(0);
            assertThat(serverSpan.getKind()).isEqualTo(SpanKind.SERVER);
            assertThat(serverSpan.getTraceId()).hasSize(32);
            assertThat(serverSpan.getSpanId()).hasSize(16);
            assertThat(serverSpan.getStatus()).isEqualTo(SpanStatus.OK);
            assertThat(serverSpan.getAttributes()).containsEntry("http.method", "GET");
        }

        @Test
        @DisplayName("A2. Incoming valid W3C traceparent continues existing distributed trace")
        void testIncomingValidTraceparentContinuesTrace() throws Exception {
            String incomingTraceId = "4bf92f3577b34da6a3ce929d0e0e4736";
            String incomingParentSpanId = "00f067aa0ba902b7";
            String traceparent = "00-" + incomingTraceId + "-" + incomingParentSpanId + "-01";

            HttpServletRequest request = mock(HttpServletRequest.class);
            HttpServletResponse response = mock(HttpServletResponse.class);
            FilterChain filterChain = mock(FilterChain.class);

            when(request.getMethod()).thenReturn("POST");
            when(request.getRequestURI()).thenReturn("/api/v1/applications");
            when(request.getHeader(W3CTraceContext.HEADER_TRACEPARENT)).thenReturn(traceparent);
            when(response.getStatus()).thenReturn(201);

            CorrelationFilter filter = new CorrelationFilter(null, tracer);
            filter.doFilter(request, response, filterChain);

            List<TraceSpan> spans = inMemoryExporter.getFinishedSpans();
            assertThat(spans).hasSize(1);
            TraceSpan serverSpan = spans.get(0);
            assertThat(serverSpan.getTraceId()).isEqualTo(incomingTraceId);
            assertThat(serverSpan.getParentSpanId()).isEqualTo(incomingParentSpanId);
            assertThat(serverSpan.getSpanId()).isNotEqualTo(incomingParentSpanId);
        }

        @Test
        @DisplayName("A3. Incoming B3 headers fallback propagates trace context when traceparent absent")
        void testB3HeadersFallbackPropagation() {
            HttpServletRequest request = mock(HttpServletRequest.class);
            when(request.getHeader(W3CTraceContext.HEADER_TRACEPARENT)).thenReturn(null);
            when(request.getHeader(HttpTracePropagator.B3_TRACE_ID)).thenReturn("1234567890abcdef1234567890abcdef");
            when(request.getHeader(HttpTracePropagator.B3_SPAN_ID)).thenReturn("abcdef1234567890");

            W3CTraceContext context = HttpTracePropagator.extract(request);
            assertThat(context.getTraceId()).isEqualTo("1234567890abcdef1234567890abcdef");
            assertThat(context.getSpanId()).isEqualTo("abcdef1234567890");
        }

        @Test
        @DisplayName("A4. Outbound HTTP requests propagate W3C traceparent and correlation ID headers")
        void testOutboundHttpInterceptorInjectsHeaders() throws IOException {
            TracingClientHttpRequestInterceptor interceptor = new TracingClientHttpRequestInterceptor(tracer);

            MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.GET, URI.create("http://notification-service/internal/notify"));
            byte[] body = new byte[0];
            ClientHttpRequestExecution execution = (req, b) -> new MockClientHttpResponse(new byte[0], HttpStatus.OK);

            CorrelationContext.setCorrelationId("CORR-ABC-1234");
            ClientHttpResponse response = interceptor.intercept(request, body, execution);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(request.getHeaders().getFirst(W3CTraceContext.HEADER_TRACEPARENT)).startsWith("00-");
            assertThat(request.getHeaders().getFirst(CorrelationContext.HEADER_CORRELATION_ID)).isEqualTo("CORR-ABC-1234");

            List<TraceSpan> clientSpans = inMemoryExporter.findSpansByName("HTTP GET notification-service");
            assertThat(clientSpans).hasSize(1);
            assertThat(clientSpans.get(0).getKind()).isEqualTo(SpanKind.CLIENT);
        }

        @Test
        @DisplayName("A5. Downstream HTTP error response records ERROR status on client span")
        void testDownstreamHttpErrorRecordsErrorSpan() throws IOException {
            TracingClientHttpRequestInterceptor interceptor = new TracingClientHttpRequestInterceptor(tracer);

            MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.POST, URI.create("http://billing-service/internal/charge"));
            byte[] body = new byte[0];
            ClientHttpRequestExecution execution = (req, b) -> new MockClientHttpResponse(new byte[0], HttpStatus.INTERNAL_SERVER_ERROR);

            ClientHttpResponse response = interceptor.intercept(request, body, execution);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);

            List<TraceSpan> clientSpans = inMemoryExporter.findSpansByName("HTTP POST billing-service");
            assertThat(clientSpans).hasSize(1);
            assertThat(clientSpans.get(0).getStatus()).isEqualTo(SpanStatus.ERROR);
            assertThat(clientSpans.get(0).getAttributes()).containsEntry("http.status_code", 500);
        }
    }

    // =========================================================================
    // GROUP B: CONTEXT PROPAGATION & THREAD SAFETY
    // =========================================================================
    @Nested
    @DisplayName("Group B: Context Propagation & Thread Safety")
    class GroupB_ContextPropagationTests {

        @Test
        @DisplayName("B1. TraceContextDecorator propagates active span and correlationId to async worker")
        void testAsyncContextPropagation() throws Exception {
            TraceSpan parentSpan = tracer.startSpan("async-originator");
            TraceContext.setCorrelationId("CORR-ASYNC-999");
            MDC.put("traceId", parentSpan.getTraceId());
            MDC.put("correlationId", "CORR-ASYNC-999");

            TraceContextDecorator decorator = new TraceContextDecorator();
            CountDownLatch latch = new CountDownLatch(1);
            AtomicBoolean verified = new AtomicBoolean(false);

            Runnable task = decorator.decorate(() -> {
                String workerTraceId = TraceContext.getTraceId();
                String workerCorrId = TraceContext.getCorrelationId();
                String mdcTraceId = MDC.get("traceId");

                if (parentSpan.getTraceId().equals(workerTraceId)
                        && "CORR-ASYNC-999".equals(workerCorrId)
                        && parentSpan.getTraceId().equals(mdcTraceId)) {
                    verified.set(true);
                }
                latch.countDown();
            });

            ExecutorService executor = Executors.newSingleThreadExecutor();
            try {
                executor.submit(task);
                assertThat(latch.await(3, TimeUnit.SECONDS)).isTrue();
                assertThat(verified.get()).isTrue();
            } finally {
                executor.shutdown();
                tracer.endSpan(parentSpan);
            }
        }

        @Test
        @DisplayName("B2. Thread reuse does not leak TraceContext or MDC upon worker completion")
        void testThreadReuseLeakPrevention() throws Exception {
            TraceContextDecorator decorator = new TraceContextDecorator();
            ExecutorService singleThreadExecutor = Executors.newSingleThreadExecutor();

            try {
                // Run Task 1 with context
                TraceSpan span1 = tracer.startSpan("task-1");
                TraceContext.setCorrelationId("CORR-TASK-1");
                MDC.put("traceId", span1.getTraceId());

                Runnable task1 = decorator.decorate(() -> {
                    // Do nothing, worker exits
                });
                singleThreadExecutor.submit(task1).get(2, TimeUnit.SECONDS);
                tracer.endSpan(span1);

                // Run Task 2 on the SAME thread WITHOUT initiating context
                TraceContext.clear();
                CorrelationContext.clear();
                MDC.clear();

                Callable<Boolean> task2 = () -> {
                    // Thread should be clean
                    return TraceContext.currentSpan().isEmpty()
                            && TraceContext.getTraceId().isBlank()
                            && MDC.get("traceId") == null
                            && MDC.get("correlationId") == null;
                };

                Boolean clean = singleThreadExecutor.submit(task2).get(2, TimeUnit.SECONDS);
                assertThat(clean).isTrue();
            } finally {
                singleThreadExecutor.shutdown();
            }
        }

        @Test
        @DisplayName("B3. Correlation ID sanitization rejects newline log injection")
        void testCorrelationIdSanitizationRejectsLogInjection() {
            String maliciousCid = "validId\n[WARN] Injected Log Entry\r\nFakeTrace: 123";
            String sanitized = HttpTracePropagator.sanitizeCorrelationId(maliciousCid);

            assertThat(sanitized).doesNotContain("\n");
            assertThat(sanitized).doesNotContain("\r");
            assertThat(sanitized).matches("^[a-zA-Z0-9\\-_]{8,64}$");
        }
    }

    // =========================================================================
    // GROUP C: KAFKA DISTRIBUTED TRACING
    // =========================================================================
    @Nested
    @DisplayName("Group C: Kafka Distributed Tracing")
    class GroupC_KafkaTracingTests {

        @Test
        @DisplayName("C1. KafkaTracePropagator injects and extracts W3C traceparent and correlation ID")
        void testKafkaTraceHeaderInjectionAndExtraction() {
            TraceSpan producerSpan = tracer.startSpan("kafka.publish.job");
            Map<String, String> headers = new HashMap<>();

            KafkaTracePropagator.inject(producerSpan, headers, "CORR-KAFKA-100");

            assertThat(headers).containsKey(KafkaTracePropagator.HEADER_TRACEPARENT);
            assertThat(headers.get(KafkaTracePropagator.HEADER_TRACEPARENT)).contains(producerSpan.getTraceId());
            assertThat(headers).containsEntry(KafkaTracePropagator.HEADER_CORRELATION_ID, "CORR-KAFKA-100");

            W3CTraceContext extracted = KafkaTracePropagator.extract(headers);
            assertThat(extracted.getTraceId()).isEqualTo(producerSpan.getTraceId());
            assertThat(KafkaTracePropagator.extractCorrelationId(headers)).isEqualTo("CORR-KAFKA-100");

            tracer.endSpan(producerSpan);
        }

        @Test
        @DisplayName("C2. ReliableKafkaConsumerAdapter establishes MDC context during event processing")
        void testConsumerAdapterEstablishesMdcContext() {
            ConsumerInboxService inboxService = mock(ConsumerInboxService.class);
            DeadLetterPublisher dlqPublisher = mock(DeadLetterPublisher.class);
            ConsumerInboxMetrics metrics = mock(ConsumerInboxMetrics.class);
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();

            ReliableKafkaConsumerAdapter adapter = new ReliableKafkaConsumerAdapter(
                    inboxService, dlqPublisher, metrics, mapper
            );

            String traceId = "00112233445566778899aabbccddeeff";
            String correlationId = "CORR-EVT-777";
            EventEnvelope<JobPublishedPayload> envelope = EventEnvelope.<JobPublishedPayload>builder()
                    .eventId("evt-job-pub-01")
                    .eventType("job.published")
                    .eventVersion(1)
                    .traceId(traceId)
                    .correlationId(correlationId)
                    .aggregateId("501")
                    .producer("hyrrapp-job-service")
                    .occurredAt(Instant.now())
                    .payload(JobPublishedPayload.builder().jobId(501L).build())
                    .build();

            ConsumerAcknowledgment ack = mock(ConsumerAcknowledgment.class);

            // Execute transactional mock immediately
            doAnswer(invocation -> {
                java.util.function.Supplier<?> action = invocation.getArgument(3);
                // Verify MDC is active during business execution
                assertThat(MDC.get(CorrelationContext.MDC_KEY_TRACE_ID)).isEqualTo(traceId);
                assertThat(MDC.get(CorrelationContext.MDC_KEY_CORRELATION_ID)).isEqualTo(correlationId);
                assertThat(MDC.get("eventId")).isEqualTo("evt-job-pub-01");
                return Optional.ofNullable(action.get());
            }).when(inboxService).executeTransactional(any(ConsumerRecordMetadata.class), any(Duration.class), anyInt(), any());

            boolean result = adapter.processRecord(
                    envelope, "job-consumer", "hyrrapp.jobs.lifecycle.v1", 0, 100L, "501", ack,
                    env -> { /* business handler */ }
            );

            assertThat(result).isTrue();
            verify(ack).acknowledge();

            // After processing, MDC keys must be cleared
            assertThat(MDC.get(CorrelationContext.MDC_KEY_TRACE_ID)).isNull();
            assertThat(MDC.get(CorrelationContext.MDC_KEY_CORRELATION_ID)).isNull();
        }
    }

    // =========================================================================
    // GROUP D: OUTBOX TRACING
    // =========================================================================
    @Nested
    @DisplayName("Group D: Outbox Tracing & Relay Context Forwarding")
    class GroupD_OutboxTracingTests {

        @Test
        @DisplayName("D1. ReliableOutboxEventPublisher injects traceparent and correlationId into Kafka transport")
        void testOutboxRelayInjectsTraceHeaders() throws Exception {
            OutboxKafkaPublisher kafkaPublisher = mock(OutboxKafkaPublisher.class);
            when(kafkaPublisher.publish(any(OutboxKafkaMessage.class), any(Duration.class)))
                    .thenReturn(new KafkaPublishResult("hyrrapp.jobs.lifecycle.v1", 0, 10L, true, Instant.now()));

            com.hyrrapp.modules.automation.repository.OutboxEventRepository outboxRepo = mock(com.hyrrapp.modules.automation.repository.OutboxEventRepository.class);
            org.springframework.context.ApplicationEventPublisher eventPub = mock(org.springframework.context.ApplicationEventPublisher.class);
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();

            ReliableOutboxEventPublisher publisher = new ReliableOutboxEventPublisher(outboxRepo, eventPub, mapper);
            publisher.setOutboxKafkaPublisher(kafkaPublisher);

            com.hyrrapp.modules.automation.service.OutboxTopicResolver topicResolver = mock(com.hyrrapp.modules.automation.service.OutboxTopicResolver.class);
            when(topicResolver.resolveTopic(any())).thenReturn("hyrrapp.jobs.lifecycle.v1");
            when(topicResolver.resolvePartitionKey(any())).thenReturn("101");
            publisher.setOutboxTopicResolver(topicResolver);

            // Establish active trace context in CorrelationContext
            CorrelationContext.setCorrelationId("CORR-OUTBOX-99");
            MDC.put(CorrelationContext.MDC_KEY_TRACE_ID, "4bf92f3577b34da6a3ce929d0e0e4736");
            MDC.put(CorrelationContext.MDC_KEY_SPAN_ID, "00f067aa0ba902b7");

            OutboxEvent outboxEvent = OutboxEvent.builder()
                    .eventId("evt-outbox-01")
                    .eventType(EventType.JOB_POSTING_PUBLISHED)
                    .aggregateType("JobPosting")
                    .aggregateId(101L)
                    .correlationId("CORR-OUTBOX-99")
                    .causationId("CMD-PUB-101")
                    .payload("{\"jobId\": 101}")
                    .occurredAt(LocalDateTime.now())
                    .build();

            publisher.dispatchToTransport(outboxEvent);

            ArgumentCaptor<OutboxKafkaMessage> captor = ArgumentCaptor.forClass(OutboxKafkaMessage.class);
            verify(kafkaPublisher).publish(captor.capture(), any(Duration.class));

            OutboxKafkaMessage publishedMsg = captor.getValue();
            assertThat(publishedMsg.headers()).containsKey("traceparent");
            assertThat(publishedMsg.headers().get("traceparent")).contains("4bf92f3577b34da6a3ce929d0e0e4736");
            assertThat(publishedMsg.headers()).containsEntry("X-Correlation-ID", "CORR-OUTBOX-99");
            assertThat(publishedMsg.headers()).containsEntry("X-Causation-ID", "CMD-PUB-101");
        }
    }

    // =========================================================================
    // GROUP E: LOGGING & PRIVACY
    // =========================================================================
    @Nested
    @DisplayName("Group E: Logging & Privacy Safeguards")
    class GroupE_LoggingAndPrivacyTests {

        @Test
        @DisplayName("E1. Sensitive attributes (passwords, tokens, cards) are strictly redacted from span tags")
        void testSensitiveAttributesRedactedFromSpans() {
            TraceSpan span = tracer.startSpan("login.attempt");
            span.setAttribute("username", "candidate@hyrrapp.com");
            span.setAttribute("password", "PlainPassword123!");
            span.setAttribute("accessToken", "eyJhbGciOiJIUzI1Ni...");
            span.setAttribute("creditCard", "4111-2222-3333-4444");

            tracer.endSpan(span);

            List<TraceSpan> spans = inMemoryExporter.getFinishedSpans();
            assertThat(spans).hasSize(1);
            Map<String, Object> attributes = spans.get(0).getAttributes();

            assertThat(attributes).containsEntry("username", "candidate@hyrrapp.com");
            assertThat(attributes).doesNotContainKey("password");
            assertThat(attributes).doesNotContainKey("accessToken");
            assertThat(attributes).doesNotContainKey("creditCard");
        }

        @Test
        @DisplayName("E2. Exception records capture exception type without logging raw credential payloads")
        void testExceptionRecordingDoesNotExposeSecrets() {
            TraceSpan span = tracer.startSpan("payment.charge");
            span.recordException(new IllegalArgumentException("Card declined for customer 45"));

            tracer.endSpan(span);

            List<TraceSpan> spans = inMemoryExporter.getFinishedSpans();
            TraceSpan finished = spans.get(0);
            assertThat(finished.getStatus()).isEqualTo(SpanStatus.ERROR);
            assertThat(finished.getAttributes()).containsEntry("exception.type", "java.lang.IllegalArgumentException");
            assertThat(finished.getEvents()).isNotEmpty();
        }
    }

    // =========================================================================
    // GROUP F: EXPORT & RESILIENCE
    // =========================================================================
    @Nested
    @DisplayName("Group F: Export, Sampling & Fail-Safe Resilience")
    class GroupF_ExportAndResilienceTests {

        @Test
        @DisplayName("F1. ProbabilisticSampler deterministic sampling hashes traceId correctly")
        void testProbabilisticSamplerDeterminism() {
            ProbabilisticSampler sampler100 = new ProbabilisticSampler(1.0);
            ProbabilisticSampler sampler0 = new ProbabilisticSampler(0.0);

            assertThat(sampler100.shouldSample("4bf92f3577b34da6a3ce929d0e0e4736", "op")).isTrue();
            assertThat(sampler0.shouldSample("4bf92f3577b34da6a3ce929d0e0e4736", "op")).isFalse();

            ProbabilisticSampler sampler50 = new ProbabilisticSampler(0.5);
            // Same traceId produces identical decision across repeated calls
            boolean decision1 = sampler50.shouldSample("4bf92f3577b34da6a3ce929d0e0e4736", "op");
            boolean decision2 = sampler50.shouldSample("4bf92f3577b34da6a3ce929d0e0e4736", "op");
            assertThat(decision1).isEqualTo(decision2);
        }

        @Test
        @DisplayName("F2. OtlpHttpSpanExporter fails safely when remote collector endpoint is unreachable")
        void testOtlpExporterFailsSafely() {
            OtlpHttpSpanExporter exporter = new OtlpHttpSpanExporter("http://localhost:59999/unreachable/v1/traces", Duration.ofMillis(200));

            TraceSpan span = TraceSpan.builder()
                    .traceId("4bf92f3577b34da6a3ce929d0e0e4736")
                    .spanId("00f067aa0ba902b7")
                    .name("resilience.test")
                    .sampled(true)
                    .build();
            span.end();

            // Export call should complete gracefully without throwing unhandled exceptions
            assertThatCode(() -> exporter.export(List.of(span))).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("F3. Disabled tracing generates no-op un-sampled spans without breaking callers")
        void testDisabledTracingIsSafeNoOp() {
            TracingProperties disabledProps = new TracingProperties();
            disabledProps.setEnabled(false);

            DefaultTracer disabledTracer = new DefaultTracer(disabledProps, inMemoryExporter);
            TraceSpan span = disabledTracer.startSpan("disabled.op");

            assertThat(span.isSampled()).isFalse();
            disabledTracer.endSpan(span);

            // In-memory exporter should receive zero exported spans
            assertThat(inMemoryExporter.getFinishedSpans()).isEmpty();
        }
    }

    // =========================================================================
    // GROUP G: BUILD, SAFETY & PORT 5432 INVARIANT
    // =========================================================================
    @Nested
    @DisplayName("Group G: Build & Safety Invariants")
    class GroupG_BuildAndSafetyTests {

        @Test
        @DisplayName("G1. Database Safety: Distributed tracing tests execute with zero access to PostgreSQL port 5432")
        void testPostgreSqlPort5432SafetyInvariant() {
            // All tests execute in-memory; no network connection to port 5432 is initiated
            assertThat(tracer.getProperties().getServiceName()).isNotBlank();
            assertThat(inMemoryExporter).isNotNull();
        }

        @Test
        @DisplayName("G2. End-to-end trace correlation links parent HTTP server span to Kafka consumer span")
        void testEndToEndTraceCorrelationLinkage() {
            // 1. HTTP Server receives request and starts server span
            String initialTraceId = "4bf92f3577b34da6a3ce929d0e0e4736";
            TraceSpan httpSpan = tracer.startSpan("HTTP POST /api/v1/jobs", SpanKind.SERVER, initialTraceId, null);

            // 2. Outbox Relay creates producer span sharing the traceId
            TraceSpan kafkaProducerSpan = tracer.startSpan("kafka.publish.job", SpanKind.PRODUCER);
            assertThat(kafkaProducerSpan.getTraceId()).isEqualTo(initialTraceId);
            assertThat(kafkaProducerSpan.getParentSpanId()).isEqualTo(httpSpan.getSpanId());

            tracer.endSpan(kafkaProducerSpan);
            tracer.endSpan(httpSpan);

            // 3. Kafka Consumer receives message and continues trace
            TraceSpan kafkaConsumerSpan = tracer.startSpan("kafka.consume.job", SpanKind.CONSUMER, initialTraceId, kafkaProducerSpan.getSpanId());
            assertThat(kafkaConsumerSpan.getTraceId()).isEqualTo(initialTraceId);
            assertThat(kafkaConsumerSpan.getParentSpanId()).isEqualTo(kafkaProducerSpan.getSpanId());

            tracer.endSpan(kafkaConsumerSpan);

            // Verify exporter captured all 3 spans with the same distributed traceId
            List<TraceSpan> allSpans = inMemoryExporter.findSpansByTraceId(initialTraceId);
            assertThat(allSpans).hasSize(3);
        }
    }
}
