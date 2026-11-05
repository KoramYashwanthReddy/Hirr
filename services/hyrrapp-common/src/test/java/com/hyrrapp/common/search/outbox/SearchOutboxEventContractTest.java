package com.hyrrapp.common.search.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 13: Search Outbox Event Contract & Serialization Tests")
class SearchOutboxEventContractTest {

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Test
    @DisplayName("Valid contract satisfies invariants and serializes cleanly")
    void testValidEventContract() throws Exception {
        SearchOutboxPayload payload = SearchOutboxPayload.builder()
                .aggregateId("101")
                .aggregateType("JOB")
                .tenantId(42L)
                .title("Staff Cloud Engineer")
                .status("PUBLISHED")
                .isPublic(true)
                .visibility("PUBLIC")
                .build();
        payload.addAttribute("department", "Engineering");
        payload.addAttribute("location", "Bengaluru");

        String eventId = UUID.randomUUID().toString();
        SearchOutboxEventContract contract = SearchOutboxEventContract.builder()
                .eventId(eventId)
                .eventType("hirrapp.search.job.v1")
                .schemaVersion(1)
                .aggregateType("JOB")
                .aggregateId("101")
                .tenantId(42L)
                .action(SearchOutboxAction.CREATED)
                .aggregateVersion(1L)
                .occurredAt(Instant.now())
                .correlationId("corr-12345")
                .causationId("cmd-create-job-101")
                .payload(payload)
                .status(SearchOutboxStatus.PENDING)
                .build();

        contract.validate();

        String json = objectMapper.writeValueAsString(contract);
        assertThat(json).contains("hirrapp.search.job.v1")
                .contains("Staff Cloud Engineer")
                .contains("Engineering")
                .contains("PENDING");

        SearchOutboxEventContract deserialized = objectMapper.readValue(json, SearchOutboxEventContract.class);
        assertThat(deserialized.getEventId()).isEqualTo(eventId);
        assertThat(deserialized.getPayload().getTitle()).isEqualTo("Staff Cloud Engineer");
        assertThat(deserialized.getStatus()).isEqualTo(SearchOutboxStatus.PENDING);
    }

    @Test
    @DisplayName("Validation fails when required fields are missing")
    void testValidationFailureOnMissingFields() {
        SearchOutboxEventContract contract = SearchOutboxEventContract.builder()
                .eventId(null) // missing
                .eventType("hirrapp.search.job.v1")
                .aggregateType("JOB")
                .aggregateId("101")
                .action(SearchOutboxAction.CREATED)
                .build();

        assertThatThrownBy(contract::validate)
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("eventId");
    }

    @Test
    @DisplayName("Payload rejects sensitive prohibited keys like passwords, secrets, tokens")
    void testPayloadRejectsSensitiveKeys() {
        SearchOutboxPayload payload = SearchOutboxPayload.builder()
                .aggregateId("101")
                .build();

        assertThatThrownBy(() -> payload.addAttribute("jwtToken", "secret-123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Prohibited sensitive key");

        assertThatThrownBy(() -> payload.addAttribute("userPassword", "plaintext"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Prohibited sensitive key");

        assertThatThrownBy(() -> payload.addAttribute("clientSecret", "xyz"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Prohibited sensitive key");
    }
}

