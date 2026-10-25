package com.hyrrapp.common.contract.event;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.contract.event.payload.*;
import com.hyrrapp.common.event.EventEnvelope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 06: Canonical Event Envelope and Domain Payloads Tests")
class CanonicalEventEnvelopeAndPayloadsTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("Event-1: EventEnvelope<JobPublishedEventPayload> round-trip serialization complies with schema")
    void testJobPublishedEnvelopeSerialization() throws Exception {
        JobPublishedEventPayload payload = JobPublishedEventPayload.builder()
                .jobId(1002L)
                .companyId(105L)
                .title("Staff Distributed Systems Engineer")
                .department("Core Infrastructure")
                .employmentType("FULL_TIME")
                .location("San Francisco, CA")
                .salaryRange("$220k - $280k")
                .skills(List.of("Java", "Kafka", "PostgreSQL", "Kubernetes"))
                .formVersionId(3L)
                .publishedAt(Instant.parse("2026-10-24T12:00:00Z"))
                .build();

        EventEnvelope<JobPublishedEventPayload> envelope = EventEnvelope.<JobPublishedEventPayload>builder()
                .eventId("3fa85f64-5717-4562-b3fc-2c963f66afa6")
                .eventType("job.published")
                .eventVersion(1)
                .occurredAt(Instant.parse("2026-10-24T12:00:00Z"))
                .producer("hyrrapp-job-service")
                .tenantId(105L)
                .correlationId("corr-8f92-1234")
                .causationId("cmd-pub-job-901")
                .traceId("00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01")
                .aggregateType("JobPosting")
                .aggregateId("1002")
                .metadata(Map.of("environment", "production", "datacenter", "us-east-1"))
                .payload(payload)
                .build();

        String json = objectMapper.writeValueAsString(envelope);
        assertThat(json).contains("\"eventType\":\"job.published\"");
        assertThat(json).contains("\"producer\":\"hyrrapp-job-service\"");
        assertThat(json).contains("\"Staff Distributed Systems Engineer\"");

        EventEnvelope<JobPublishedEventPayload> deserialized = objectMapper.readValue(
                json, new TypeReference<EventEnvelope<JobPublishedEventPayload>>() {});

        assertThat(deserialized.getEventId()).isEqualTo("3fa85f64-5717-4562-b3fc-2c963f66afa6");
        assertThat(deserialized.getPayload().getJobId()).isEqualTo(1002L);
        assertThat(deserialized.getPayload().getSkills()).contains("Kafka");
    }

    @Test
    @DisplayName("Event-2: EventEnvelope<ApplicationSubmittedEventPayload> serializes with candidate answers snapshot ref")
    void testApplicationSubmittedEnvelopeSerialization() throws Exception {
        ApplicationSubmittedEventPayload payload = ApplicationSubmittedEventPayload.builder()
                .applicationId(8801L)
                .jobId(1002L)
                .companyId(105L)
                .candidateUserId(9901L)
                .formVersionId(3L)
                .candidateEmail("engineer@example.com")
                .candidateName("Jane Doe")
                .resumeUrl("https://storage.hyrrapp.com/resumes/9901/resume.pdf")
                .submittedAt(Instant.parse("2026-10-24T12:15:30Z"))
                .build();

        EventEnvelope<ApplicationSubmittedEventPayload> envelope = EventEnvelope.<ApplicationSubmittedEventPayload>builder()
                .eventId(UUID.randomUUID().toString())
                .eventType("application.submitted")
                .eventVersion(1)
                .occurredAt(Instant.now())
                .producer("hyrrapp-application-service")
                .tenantId(105L)
                .correlationId("corr-app-8801")
                .aggregateType("JobApplication")
                .aggregateId("8801")
                .payload(payload)
                .build();

        String json = objectMapper.writeValueAsString(envelope);
        EventEnvelope<ApplicationSubmittedEventPayload> deserialized = objectMapper.readValue(
                json, new TypeReference<EventEnvelope<ApplicationSubmittedEventPayload>>() {});

        assertThat(deserialized.getPayload().getApplicationId()).isEqualTo(8801L);
        assertThat(deserialized.getPayload().getFormVersionId()).isEqualTo(3L);
        assertThat(deserialized.getPayload().getCandidateEmail()).isEqualTo("engineer@example.com");
    }

    @Test
    @DisplayName("Event-3: EventEnvelope<JobFormVersionPublishedEventPayload> captures schema freeze event")
    void testJobFormVersionPublishedEnvelope() throws Exception {
        JobFormVersionPublishedEventPayload payload = JobFormVersionPublishedEventPayload.builder()
                .formId(501L)
                .formVersionId(3L)
                .versionNumber(3)
                .jobId(1002L)
                .companyId(105L)
                .publishedByUserId(42L)
                .fieldCount(8)
                .publishedAt(Instant.parse("2026-10-24T11:55:00Z"))
                .build();

        EventEnvelope<JobFormVersionPublishedEventPayload> envelope = EventEnvelope.<JobFormVersionPublishedEventPayload>builder()
                .eventType("job.form.version.published")
                .producer("hyrrapp-job-service")
                .aggregateType("JobFormVersion")
                .aggregateId("3")
                .payload(payload)
                .build();

        String json = objectMapper.writeValueAsString(envelope);
        EventEnvelope<JobFormVersionPublishedEventPayload> deserialized = objectMapper.readValue(
                json, new TypeReference<EventEnvelope<JobFormVersionPublishedEventPayload>>() {});

        assertThat(deserialized.getPayload().getFieldCount()).isEqualTo(8);
        assertThat(deserialized.getPayload().getVersionNumber()).isEqualTo(3);
    }

    @Test
    @DisplayName("Event-4: EventEnvelope supports backward-compatible consumption with unknown metadata fields")
    void testEventEnvelopeUnknownFieldsTolerance() throws Exception {
        String jsonWithExtraFields = """
                {
                  "eventId": "e93f92a1-0000-4000-a000-000000000001",
                  "eventType": "interview.scheduled",
                  "eventVersion": 1,
                  "occurredAt": "2026-10-24T12:00:00Z",
                  "producer": "hyrrapp-interview-service",
                  "tenantId": 105,
                  "aggregateType": "Interview",
                  "aggregateId": "301",
                  "futureRoutingMeshHeader": "eu-central-1",
                  "futureEncryptionKeyId": "kms-key-999",
                  "payload": {
                    "interviewId": 301,
                    "applicationId": 8801,
                    "candidateUserId": 9901,
                    "scheduledStartTime": "2026-10-26T14:00:00Z",
                    "scheduledEndTime": "2026-10-26T15:00:00Z",
                    "meetingLink": "https://meet.hyrrapp.com/int-301",
                    "futureAiRecorderEnabled": true
                  }
                }
                """;

        EventEnvelope<InterviewScheduledEventPayload> envelope = objectMapper.readValue(
                jsonWithExtraFields, new TypeReference<EventEnvelope<InterviewScheduledEventPayload>>() {});

        assertThat(envelope.getEventId()).isEqualTo("e93f92a1-0000-4000-a000-000000000001");
        assertThat(envelope.getPayload().getInterviewId()).isEqualTo(301L);
        assertThat(envelope.getPayload().getMeetingLink()).isEqualTo("https://meet.hyrrapp.com/int-301");
    }

    @Test
    @DisplayName("Event-5: Schema resources in JAR can be read cleanly as valid JSON")
    void testSchemaResourcesAreValidJson() throws Exception {
        String[] schemaPaths = {
                "/contracts/schemas/events/job-published-v1.json",
                "/contracts/schemas/events/application-submitted-v1.json",
                "/contracts/schemas/events/job-form-version-published-v1.json",
                "/contracts/schemas/events/interview-scheduled-v1.json",
                "/contracts/schemas/events/user-registered-v1.json"
        };

        for (String path : schemaPaths) {
            try (InputStream in = getClass().getResourceAsStream(path)) {
                assertThat(in).withFailMessage("Resource missing: %s", path).isNotNull();
                Map<String, Object> schema = objectMapper.readValue(in, new TypeReference<Map<String, Object>>() {});
                assertThat(schema).containsKey("$schema");
                assertThat(schema).containsKey("properties");
            }
        }
    }
}
