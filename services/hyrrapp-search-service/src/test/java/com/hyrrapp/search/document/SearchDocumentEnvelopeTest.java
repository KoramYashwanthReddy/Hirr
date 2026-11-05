package com.hyrrapp.search.document;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 06: Search Document Envelope & Validation Test")
class SearchDocumentEnvelopeTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("Validation: Valid document passes validation and derives ID automatically if missing")
    void testValidDocumentValidation() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .entityType(SearchEntityType.JOB)
                .sourceId(101L)
                .title("Lead Cloud Architect")
                .content("Lead Cloud Architect with Kubernetes and GCP")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        envelope.validate();

        assertThat(envelope.getId()).isEqualTo("job:101");
        assertThat(envelope.getSchemaVersion()).isEqualTo(1);
        assertThat(envelope.getIndexedAt()).isNotNull();
    }

    @Test
    @DisplayName("Validation: Rejects blank title")
    void testRejectBlankTitle() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .entityType(SearchEntityType.JOB)
                .sourceId(101L)
                .title("   ")
                .build();

        assertThatThrownBy(envelope::validate)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("title must not be null or blank");
    }

    @Test
    @DisplayName("Validation: Rejects schema version less than 1")
    void testRejectInvalidSchemaVersion() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .entityType(SearchEntityType.COMPANY)
                .sourceId(42L)
                .title("Valid Company")
                .schemaVersion(0)
                .build();

        assertThatThrownBy(envelope::validate)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("schemaVersion must be >= 1");
    }

    @Test
    @DisplayName("Serialization: Envelope serializes to JSON and deserializes cleanly without loss")
    void testJsonSerializationRoundTrip() throws Exception {
        objectMapper.findAndRegisterModules();

        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:555")
                .entityType(SearchEntityType.JOB)
                .sourceId(555L)
                .companyId(12L)
                .schemaVersion(1)
                .title("Staff Data Engineer")
                .content("Staff Data Engineer Python Spark Kafka")
                .visibility(SearchVisibility.PUBLIC)
                .sourceUpdatedAt(LocalDateTime.of(2026, 11, 1, 12, 0))
                .build();
        envelope.addAttribute("salaryMin", 2500000);
        envelope.addAttribute("currency", "INR");

        String json = objectMapper.writeValueAsString(envelope);
        SearchDocumentEnvelope deserialized = objectMapper.readValue(json, SearchDocumentEnvelope.class);

        assertThat(deserialized.getId()).isEqualTo("job:555");
        assertThat(deserialized.getEntityType()).isEqualTo(SearchEntityType.JOB);
        assertThat(deserialized.getSourceId()).isEqualTo(555L);
        assertThat(deserialized.getCompanyId()).isEqualTo(12L);
        assertThat(deserialized.getTitle()).isEqualTo("Staff Data Engineer");
        assertThat(deserialized.getAttributes()).containsEntry("salaryMin", 2500000);
        assertThat(deserialized.getAttributes()).containsEntry("currency", "INR");
    }
}

