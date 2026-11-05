package com.hyrrapp.search.validation;

import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityRegistry;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.document.SearchVisibility;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CanonicalSchemaValidatorTest {

    private CanonicalSchemaValidator validator;
    private final String writeAlias = IndexFamily.JOB.getWriteAlias();

    @BeforeEach
    void setUp() {
        SearchEntityRegistry registry = new SearchEntityRegistry();
        validator = new CanonicalSchemaValidator(registry);
    }

    @Test
    @DisplayName("Valid Job SearchDocumentEnvelope produces zero schema findings")
    void testValidateDocument_ValidJob() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:101")
                .entityType(SearchEntityType.JOB)
                .sourceId(101L)
                .companyId(501L)
                .title("Senior Java Architect")
                .visibility(SearchVisibility.PUBLIC)
                .schemaVersion(1)
                .build();
        envelope.addAttribute("companyName", "Acme Corp");
        envelope.addAttribute("status", "ACTIVE");

        List<ValidationFinding> findings = validator.validateDocument("run-1", envelope, writeAlias);

        assertThat(findings).isEmpty();
    }

    @Test
    @DisplayName("Missing title produces RULE_SCHEMA_MISSING_TITLE finding")
    void testValidateDocument_MissingTitle() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:102")
                .entityType(SearchEntityType.JOB)
                .sourceId(102L)
                .companyId(501L)
                .title("   ") // Blank title
                .visibility(SearchVisibility.PUBLIC)
                .schemaVersion(1)
                .build();
        envelope.addAttribute("companyName", "Acme Corp");
        envelope.addAttribute("status", "ACTIVE");

        List<ValidationFinding> findings = validator.validateDocument("run-1", envelope, writeAlias);

        assertThat(findings).hasSize(1);
        ValidationFinding finding = findings.get(0);
        assertThat(finding.getRuleId()).isEqualTo("RULE_SCHEMA_MISSING_TITLE");
        assertThat(finding.getSeverity()).isEqualTo(ValidationSeverity.HIGH);
        assertThat(finding.getCategory()).isEqualTo(ValidationCategory.SCHEMA);
    }

    @Test
    @DisplayName("Non-deterministic document ID produces RULE_IDENTITY_DETERMINISTIC_ID_MISMATCH")
    void testValidateDocument_IdMismatch() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("custom-arbitrary-id")
                .entityType(SearchEntityType.JOB)
                .sourceId(103L)
                .companyId(501L)
                .title("Backend Engineer")
                .visibility(SearchVisibility.PUBLIC)
                .schemaVersion(1)
                .build();
        envelope.addAttribute("companyName", "Acme Corp");
        envelope.addAttribute("status", "ACTIVE");

        List<ValidationFinding> findings = validator.validateDocument("run-1", envelope, writeAlias);

        assertThat(findings).anyMatch(f -> "RULE_IDENTITY_DETERMINISTIC_ID_MISMATCH".equals(f.getRuleId()));
    }

    @Test
    @DisplayName("Missing domain-specific required field produces RULE_SCHEMA_REQUIRED_FIELD_MISSING")
    void testValidateDocument_MissingRequiredField() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:104")
                .entityType(SearchEntityType.JOB)
                .sourceId(104L)
                .companyId(501L)
                .title("Data Engineer")
                .visibility(SearchVisibility.PUBLIC)
                .schemaVersion(1)
                .build();
        // companyName attribute omitted intentionally

        List<ValidationFinding> findings = validator.validateDocument("run-1", envelope, writeAlias);

        assertThat(findings).anyMatch(f -> "RULE_SCHEMA_REQUIRED_FIELD_MISSING".equals(f.getRuleId()) && "companyName".equals(f.getFieldName()));
    }
}
