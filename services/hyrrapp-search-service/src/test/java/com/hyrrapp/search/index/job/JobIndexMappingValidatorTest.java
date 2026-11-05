package com.hyrrapp.search.index.job;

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

@DisplayName("Module 08: Job Index Mapping Validator Test")
class JobIndexMappingValidatorTest {

    private JobIndexMappingValidator validator;
    private JobIndexDefinition indexDefinition;

    @BeforeEach
    void setUp() {
        validator = new JobIndexMappingValidator(new ObjectMapper());
        indexDefinition = new JobIndexDefinition();
    }

    @Test
    @DisplayName("Valid Schema: Canonical job mapping JSON passes validation without exception")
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
        String maliciousJson = indexDefinition.getMappingJson().replace(
                "\"applicantCount\": {",
                "\"approvalNotes\": { \"type\": \"text\" },\n          \"applicantCount\": {"
        );

        assertThatThrownBy(() -> validator.validateMappingJson(maliciousJson))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Prohibited sensitive field detected in job mapping: approvalnotes");
    }

    @Test
    @DisplayName("Valid Envelope: Valid job envelope passes document validation")
    void testValidateDocument_success() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:5001")
                .entityType(SearchEntityType.JOB)
                .sourceId(5001L)
                .companyId(42L)
                .schemaVersion(JobIndexDefinition.SCHEMA_VERSION)
                .title("Staff Infrastructure Engineer")
                .content("Staff Infrastructure Engineer TechCorp Bengaluru AWS Kubernetes")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        envelope.addAttribute("companyName", "TechCorp");
        envelope.addAttribute("workMode", "HYBRID");
        envelope.addAttribute("employmentType", "FULL_TIME");
        envelope.addAttribute("experienceLevel", "LEAD");
        envelope.addAttribute("department", "Infrastructure");
        envelope.addAttribute("location", "Bengaluru");
        envelope.addAttribute("skills", List.of("AWS", "Kubernetes"));
        envelope.addAttribute("skillsText", "AWS Kubernetes");
        envelope.addAttribute("salaryMin", 3500000);
        envelope.addAttribute("salaryMax", 4500000);
        envelope.addAttribute("currency", "INR");
        envelope.addAttribute("easyApply", true);
        envelope.addAttribute("status", "ACTIVE");
        envelope.addAttribute("applicantCount", 12);

        assertThatCode(() -> validator.validateDocument(envelope))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Document Validation: Rejects wrong entity type")
    void testValidateDocument_rejectsWrongEntityType() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:5001")
                .entityType(SearchEntityType.CANDIDATE)
                .sourceId(5001L)
                .schemaVersion(1)
                .title("Alice Candidate")
                .content("Content")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        assertThatThrownBy(() -> validator.validateDocument(envelope))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid entityType for job document");
    }

    @Test
    @DisplayName("Document Validation: Rejects non-deterministic ID mismatch")
    void testValidateDocument_rejectsNonDeterministicId() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("requisition:5001")
                .entityType(SearchEntityType.JOB)
                .sourceId(5001L)
                .schemaVersion(1)
                .title("Job Title")
                .content("Content")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        assertThatThrownBy(() -> validator.validateDocument(envelope))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Deterministic ID mismatch. Expected [job:5001]");
    }

    @Test
    @DisplayName("Security Invariant: Rejects document containing prohibited internal attribute")
    void testValidateDocument_rejectsSensitiveAttribute() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:5001")
                .entityType(SearchEntityType.JOB)
                .sourceId(5001L)
                .schemaVersion(1)
                .title("Job Title")
                .content("Content")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        envelope.addAttribute("approvalNotes", "Confidential budget not yet approved by VP");

        assertThatThrownBy(() -> validator.validateDocument(envelope))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("Security violation: sensitive field 'approvalNotes' found");
    }
}
