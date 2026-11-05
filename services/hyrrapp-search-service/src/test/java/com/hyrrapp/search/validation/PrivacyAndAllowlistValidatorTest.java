package com.hyrrapp.search.validation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.document.SearchVisibility;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PrivacyAndAllowlistValidatorTest {

    private PrivacyAndAllowlistValidator validator;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String jobWriteAlias = IndexFamily.JOB.getWriteAlias();
    private final String candidateWriteAlias = IndexFamily.CANDIDATE.getWriteAlias();

    @BeforeEach
    void setUp() {
        validator = new PrivacyAndAllowlistValidator();
    }

    @Test
    @DisplayName("Clean document attributes produce zero privacy findings")
    void testValidatePrivacy_CleanAttributes() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:201")
                .entityType(SearchEntityType.JOB)
                .sourceId(201L)
                .title("Product Manager")
                .visibility(SearchVisibility.PUBLIC)
                .build();
        envelope.addAttribute("skills", "Agile, Roadmapping");
        envelope.addAttribute("location", "Bangalore");

        List<ValidationFinding> findings = validator.validatePrivacy("run-1", envelope, null, jobWriteAlias);

        assertThat(findings).isEmpty();
    }

    @Test
    @DisplayName("Prohibited sensitive attribute produces CRITICAL finding without leaking value")
    void testValidatePrivacy_ProhibitedFieldDetected() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("candidate:301")
                .entityType(SearchEntityType.CANDIDATE)
                .sourceId(301L)
                .title("Jane Doe")
                .visibility(SearchVisibility.PUBLIC)
                .build();
        envelope.addAttribute("password", "SuperSecret123!");
        envelope.addAttribute("api_key", "sk_live_xyz987");

        List<ValidationFinding> findings = validator.validatePrivacy("run-1", envelope, null, candidateWriteAlias);

        assertThat(findings).hasSize(2);
        for (ValidationFinding f : findings) {
            assertThat(f.getSeverity()).isEqualTo(ValidationSeverity.CRITICAL);
            assertThat(f.getCategory()).isEqualTo(ValidationCategory.PRIVACY);
            assertThat(f.getRuleId()).isEqualTo("RULE_PRIVACY_PROHIBITED_FIELD");
            // Assert that the raw secret value is NEVER included in details or actualStatus!
            assertThat(f.getDetails()).doesNotContain("SuperSecret123!");
            assertThat(f.getDetails()).doesNotContain("sk_live_xyz987");
            assertThat(f.getActualStatus()).isEqualTo("[PROHIBITED_FIELD_EXPOSED]");
        }
    }

    @Test
    @DisplayName("Prohibited field inside indexed OpenSearch JSON node produces CRITICAL finding")
    void testValidatePrivacy_IndexedJsonContainsSecret() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:202")
                .entityType(SearchEntityType.JOB)
                .sourceId(202L)
                .title("SecOps Engineer")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        ObjectNode json = objectMapper.createObjectNode();
        json.put("title", "SecOps Engineer");
        ObjectNode attrs = json.putObject("attributes");
        attrs.put("auth_token", "jwt.token.abc");

        List<ValidationFinding> findings = validator.validatePrivacy("run-1", envelope, json, jobWriteAlias);

        assertThat(findings).anyMatch(f -> "auth_token".equals(f.getFieldName()) && f.getSeverity() == ValidationSeverity.CRITICAL);
    }

    @Test
    @DisplayName("Candidate with private profile marked PUBLIC visibility produces HIGH finding")
    void testValidatePrivacy_VisibilityOverexposure() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("candidate:302")
                .entityType(SearchEntityType.CANDIDATE)
                .sourceId(302L)
                .title("John Confidential")
                .visibility(SearchVisibility.PUBLIC) // Overexposed!
                .build();
        envelope.addAttribute("publicProfile", false);

        List<ValidationFinding> findings = validator.validatePrivacy("run-1", envelope, null, candidateWriteAlias);

        assertThat(findings).anyMatch(f -> "RULE_PRIVACY_VISIBILITY_OVEREXPOSURE".equals(f.getRuleId()));
    }
}
