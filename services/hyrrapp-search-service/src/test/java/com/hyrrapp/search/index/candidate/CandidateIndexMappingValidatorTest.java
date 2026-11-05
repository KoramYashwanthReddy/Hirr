package com.hyrrapp.search.index.candidate;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.document.SearchVisibility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 07: Candidate Index Mapping Validator Test")
class CandidateIndexMappingValidatorTest {

    private CandidateIndexMappingValidator validator;
    private CandidateIndexDefinition indexDefinition;

    @BeforeEach
    void setUp() {
        validator = new CandidateIndexMappingValidator(new ObjectMapper());
        indexDefinition = new CandidateIndexDefinition();
    }

    @Test
    @DisplayName("Valid Schema: Canonical mapping JSON passes validation without exception")
    void testValidateMappingJson_success() {
        String json = indexDefinition.getMappingJson();

        assertThatCode(() -> validator.validateMappingJson(json))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Invalid Schema: Non-strict dynamic mapping is rejected")
    void testValidateMappingJson_rejectsNonStrictDynamic() {
        String invalidJson = indexDefinition.getMappingJson().replace("\"dynamic\": \"strict\"", "\"dynamic\": \"true\"");

        assertThatThrownBy(() -> validator.validateMappingJson(invalidJson))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Root dynamic mapping must be 'strict'");
    }

    @Test
    @DisplayName("Invalid Schema: Missing required property is rejected")
    void testValidateMappingJson_rejectsMissingProperty() {
        String invalidJson = indexDefinition.getMappingJson().replace("\"title\":", "\"legacy_title\":");

        assertThatThrownBy(() -> validator.validateMappingJson(invalidJson))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("missing required property: title");
    }

    @Test
    @DisplayName("Security Invariant: Prohibited sensitive field in mapping is rejected")
    void testValidateMappingJson_rejectsProhibitedField() {
        String maliciousJson = indexDefinition.getMappingJson().replace("\"avatarUrl\":", "\"password\":");

        assertThatThrownBy(() -> validator.validateMappingJson(maliciousJson))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Prohibited sensitive field detected in candidate mapping: password");
    }

    @Test
    @DisplayName("Valid Envelope: Valid candidate envelope passes document validation")
    void testValidateDocument_success() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("candidate:1001")
                .entityType(SearchEntityType.CANDIDATE)
                .sourceId(1001L)
                .schemaVersion(CandidateIndexDefinition.SCHEMA_VERSION)
                .title("Alice Smith")
                .content("Alice Smith Lead Systems Architect Java Spring Boot")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        envelope.addAttribute("userId", 501L);
        envelope.addAttribute("headline", "Lead Systems Architect");
        envelope.addAttribute("location", "Hyderabad");
        envelope.addAttribute("skills", List.of("Java", "Spring Boot"));
        envelope.addAttribute("skillsText", "Java Spring Boot");
        envelope.addAttribute("experienceYears", 10);
        envelope.addAttribute("currentCompany", "Apex Tech");
        envelope.addAttribute("publicProfile", true);
        envelope.addAttribute("searchable", true);

        assertThatCode(() -> validator.validateDocument(envelope))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Document Validation: Rejects wrong entity type")
    void testValidateDocument_rejectsWrongEntityType() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("candidate:1001")
                .entityType(SearchEntityType.JOB)
                .sourceId(1001L)
                .schemaVersion(1)
                .title("Job Title")
                .content("Content")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        assertThatThrownBy(() -> validator.validateDocument(envelope))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid entityType for candidate document");
    }

    @Test
    @DisplayName("Document Validation: Rejects non-deterministic ID mismatch")
    void testValidateDocument_rejectsNonDeterministicId() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("user:1001")
                .entityType(SearchEntityType.CANDIDATE)
                .sourceId(1001L)
                .schemaVersion(1)
                .title("Alice Smith")
                .content("Content")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        assertThatThrownBy(() -> validator.validateDocument(envelope))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Deterministic ID mismatch. Expected [candidate:1001]");
    }

    @Test
    @DisplayName("Security Invariant: Rejects document containing prohibited sensitive attribute")
    void testValidateDocument_rejectsSensitiveAttribute() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("candidate:1001")
                .entityType(SearchEntityType.CANDIDATE)
                .sourceId(1001L)
                .schemaVersion(1)
                .title("Alice Smith")
                .content("Content")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        envelope.addAttribute("personalEmail", "alice@secret.com");

        assertThatThrownBy(() -> validator.validateDocument(envelope))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("Security violation: sensitive field 'personalEmail' found");
    }
}
