package com.hyrrapp.search.index.company;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.document.SearchVisibility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 09: Company Index Mapping Validator Test")
class CompanyIndexMappingValidatorTest {

    private CompanyIndexMappingValidator validator;
    private CompanyIndexDefinition indexDefinition;

    @BeforeEach
    void setUp() {
        validator = new CompanyIndexMappingValidator(new ObjectMapper());
        indexDefinition = new CompanyIndexDefinition();
    }

    @Test
    @DisplayName("Valid Schema: Canonical company mapping JSON passes validation without exception")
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
                "\"activeJobsCount\": {",
                "\"gstin\": { \"type\": \"keyword\" },\n          \"activeJobsCount\": {"
        );

        assertThatThrownBy(() -> validator.validateMappingJson(maliciousJson))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Prohibited sensitive field detected in company mapping: gstin");
    }

    @Test
    @DisplayName("Valid Envelope: Valid company envelope passes document validation")
    void testValidateDocument_success() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("company:3001")
                .entityType(SearchEntityType.COMPANY)
                .sourceId(3001L)
                .companyId(3001L)
                .schemaVersion(CompanyIndexDefinition.SCHEMA_VERSION)
                .title("TechCorp Global Solutions")
                .content("TechCorp Global Solutions Software Engineering Bangalore Cloud Platforms")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        envelope.addAttribute("industry", "Information Technology");
        envelope.addAttribute("location", "Bangalore, India");
        envelope.addAttribute("website", "https://techcorp.example.com");
        envelope.addAttribute("sizeRange", "1000-5000");
        envelope.addAttribute("logoUrl", "https://cdn.example.com/logo.png");
        envelope.addAttribute("activeJobsCount", 14);
        envelope.addAttribute("verified", true);
        envelope.addAttribute("status", "ACTIVE");

        assertThatCode(() -> validator.validateDocument(envelope))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Document Invariant: Mismatched entity type is rejected")
    void testValidateDocument_rejectsEntityTypeMismatch() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("company:3001")
                .entityType(SearchEntityType.CANDIDATE) // invalid entity type
                .sourceId(3001L)
                .companyId(3001L)
                .schemaVersion(CompanyIndexDefinition.SCHEMA_VERSION)
                .title("TechCorp Global Solutions")
                .content("TechCorp Global Solutions")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        assertThatThrownBy(() -> validator.validateDocument(envelope))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid entityType for company document");
    }

    @Test
    @DisplayName("Document Invariant: Non-canonical document ID format is rejected")
    void testValidateDocument_rejectsInvalidId() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("comp_3001") // invalid ID format
                .entityType(SearchEntityType.COMPANY)
                .sourceId(3001L)
                .companyId(3001L)
                .schemaVersion(CompanyIndexDefinition.SCHEMA_VERSION)
                .title("TechCorp Global Solutions")
                .content("TechCorp Global Solutions")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        assertThatThrownBy(() -> validator.validateDocument(envelope))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Deterministic ID mismatch. Expected [company:3001]");
    }

    @Test
    @DisplayName("Document Invariant: Blank company title is rejected")
    void testValidateDocument_rejectsBlankTitle() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("company:3001")
                .entityType(SearchEntityType.COMPANY)
                .sourceId(3001L)
                .companyId(3001L)
                .schemaVersion(CompanyIndexDefinition.SCHEMA_VERSION)
                .title("   ")
                .content("TechCorp Global Solutions")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        assertThatThrownBy(() -> validator.validateDocument(envelope))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Company title (name) must not be blank");
    }

    @Test
    @DisplayName("Data Minimization Invariant: Prohibited sensitive attribute in envelope is rejected")
    void testValidateDocument_rejectsSensitiveAttribute() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("company:3001")
                .entityType(SearchEntityType.COMPANY)
                .sourceId(3001L)
                .companyId(3001L)
                .schemaVersion(CompanyIndexDefinition.SCHEMA_VERSION)
                .title("TechCorp Global Solutions")
                .content("TechCorp Global Solutions")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        envelope.addAttribute("industry", "Information Technology");
        envelope.addAttribute("gstin", "29ABCDE1234F1Z5"); // Prohibited sensitive field!

        assertThatThrownBy(() -> validator.validateDocument(envelope))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("Security violation: sensitive field 'gstin' found in company search document attributes");
    }
}
