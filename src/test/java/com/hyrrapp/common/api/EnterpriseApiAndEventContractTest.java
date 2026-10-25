package com.hyrrapp.common.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 04: Enterprise API and Event Contract Standards Specification Test")
class EnterpriseApiAndEventContractTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        CorrelationContext.clear();
        MDC.clear();
    }

    @Test
    @DisplayName("Canonical ApiResponse envelope matches contract specification")
    void testApiResponseContractIntegrity() throws Exception {
        Map<String, Object> sampleData = Map.of("jobId", 101L, "title", "Senior Platform Engineer");
        ApiResponse<Map<String, Object>> response = ApiResponse.success("Resource retrieved successfully", sampleData);

        String json = objectMapper.writeValueAsString(response);
        JsonNode root = objectMapper.readTree(json);

        assertTrue(root.hasNonNull("success"), "Envelope must contain success boolean flag");
        assertTrue(root.get("success").asBoolean(), "Success flag must be true");
        assertTrue(root.hasNonNull("message"), "Envelope must contain message string");
        assertThat(root.get("message").asText()).isEqualTo("Resource retrieved successfully");
        assertTrue(root.hasNonNull("data"), "Envelope must contain data payload");
        assertThat(root.get("data").get("jobId").asLong()).isEqualTo(101L);
        assertTrue(root.hasNonNull("timestamp"), "Envelope must contain ISO-8601 timestamp");
    }

    @Test
    @DisplayName("Canonical ErrorResponse envelope matches contract specification")
    void testErrorResponseContractIntegrity() throws Exception {
        Map<String, String> fieldErrors = Map.of(
                "title", "Title cannot be blank",
                "salaryMin", "Minimum salary must be greater than zero"
        );

        ErrorResponse errorResponse = ErrorResponse.ofValidation(
                400,
                "Bad Request",
                ErrorCode.VALIDATION_ERROR,
                "Validation failed for one or more fields",
                "/api/v1/jobs",
                fieldErrors
        );

        String json = objectMapper.writeValueAsString(errorResponse);
        JsonNode root = objectMapper.readTree(json);

        assertFalse(root.get("success").asBoolean(), "Error envelope must have success=false");
        assertThat(root.get("status").asInt()).isEqualTo(400);
        assertThat(root.get("error").asText()).isEqualTo("Bad Request");
        assertThat(root.get("code").asText()).isEqualTo("VALIDATION_ERROR");
        assertThat(root.get("message").asText()).isEqualTo("Validation failed for one or more fields");
        assertThat(root.get("path").asText()).isEqualTo("/api/v1/jobs");
        assertTrue(root.hasNonNull("fieldErrors"), "Field errors must be populated");
        assertThat(root.get("fieldErrors").get("title").asText()).isEqualTo("Title cannot be blank");
        assertTrue(root.hasNonNull("timestamp"), "Timestamp must be present");
    }

    @Test
    @DisplayName("Canonical PageResponse metadata matches contract specification")
    void testPageResponseContractIntegrity() throws Exception {
        List<String> items = List.of("Job-1", "Job-2", "Job-3");
        PageResponse<String> pageResponse = PageResponse.<String>builder()
                .content(items)
                .page(0)
                .size(10)
                .totalElements(3L)
                .totalPages(1)
                .first(true)
                .last(true)
                .build();

        String json = objectMapper.writeValueAsString(pageResponse);
        JsonNode root = objectMapper.readTree(json);

        assertThat(root.get("content").size()).isEqualTo(3);
        assertThat(root.get("page").asInt()).isEqualTo(0);
        assertThat(root.get("size").asInt()).isEqualTo(10);
        assertThat(root.get("totalElements").asLong()).isEqualTo(3L);
        assertThat(root.get("totalPages").asInt()).isEqualTo(1);
        assertTrue(root.get("first").asBoolean());
        assertTrue(root.get("last").asBoolean());
    }

    @Test
    @DisplayName("Canonical DomainEvent envelope matches event contract specification")
    void testDomainEventEnvelopeIntegrity() throws Exception {
        String testEventId = UUID.randomUUID().toString();
        String correlationId = "req-test-corr-001";
        String causationId = "cmd-app-submit-001";
        LocalDateTime now = LocalDateTime.now();

        DomainEvent event = DomainEvent.builder()
                .eventId(testEventId)
                .eventType(EventType.APPLICATION_SUBMITTED)
                .aggregateType("JobApplication")
                .aggregateId(555L)
                .userId(12L)
                .tenantId("comp-99")
                .correlationId(correlationId)
                .causationId(causationId)
                .eventVersion(1)
                .aggregateVersion(2L)
                .occurredAt(now)
                .availableAt(now)
                .payload(Map.of("candidateId", 12L, "jobPostId", 88L, "status", "SUBMITTED"))
                .build();

        String json = objectMapper.writeValueAsString(event);
        JsonNode root = objectMapper.readTree(json);

        assertThat(root.get("eventId").asText()).isEqualTo(testEventId);
        assertThat(root.get("eventType").asText()).isEqualTo("APPLICATION_SUBMITTED");
        assertThat(root.get("aggregateType").asText()).isEqualTo("JobApplication");
        assertThat(root.get("aggregateId").asLong()).isEqualTo(555L);
        assertThat(root.get("userId").asLong()).isEqualTo(12L);
        assertThat(root.get("tenantId").asText()).isEqualTo("comp-99");
        assertThat(root.get("correlationId").asText()).isEqualTo(correlationId);
        assertThat(root.get("causationId").asText()).isEqualTo(causationId);
        assertThat(root.get("eventVersion").asInt()).isEqualTo(1);
        assertThat(root.get("aggregateVersion").asLong()).isEqualTo(2L);
        assertTrue(root.hasNonNull("payload"));
        assertThat(root.get("payload").get("jobPostId").asLong()).isEqualTo(88L);
    }

    @Test
    @DisplayName("CorrelationContext sanitizes headers and propagates correctly")
    void testCorrelationContextContractIntegrity() {
        String rawSafeId = "abc-12345678-xyz";
        String sanitized = CorrelationContext.sanitizeOrGenerate(rawSafeId);
        assertThat(sanitized).isEqualTo(rawSafeId);

        String invalidId = "bad id with spaces and <script>";
        String fallback = CorrelationContext.sanitizeOrGenerate(invalidId);
        assertThat(fallback).isNotEqualTo(invalidId);
        assertDoesNotThrow(() -> UUID.fromString(fallback));

        CorrelationContext.setCorrelationId(rawSafeId);
        assertThat(CorrelationContext.getCorrelationId()).isEqualTo(rawSafeId);
        assertThat(MDC.get(CorrelationContext.MDC_KEY_CORRELATION_ID)).isEqualTo(rawSafeId);
    }
}
