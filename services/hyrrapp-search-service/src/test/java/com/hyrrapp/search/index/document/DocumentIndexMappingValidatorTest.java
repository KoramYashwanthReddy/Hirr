package com.hyrrapp.search.index.document;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.document.SearchVisibility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 10: Document Index Mapping Validator Test")
class DocumentIndexMappingValidatorTest {

    private DocumentIndexMappingValidator validator;
    private DocumentIndexDefinition indexDefinition;

    @BeforeEach
    void setUp() {
        validator = new DocumentIndexMappingValidator(new ObjectMapper());
        indexDefinition = new DocumentIndexDefinition();
    }

    @Test
    @DisplayName("Valid Schema: Canonical document mapping JSON passes validation without exception")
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
                "\"fileSize\": {",
                "\"storageReference\": { \"type\": \"keyword\" },\n          \"fileSize\": {"
        );

        assertThatThrownBy(() -> validator.validateMappingJson(maliciousJson))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Prohibited sensitive field detected in document mapping: storagereference");
    }

    @Test
    @DisplayName("Valid Envelope: Valid document envelope passes document validation")
    void testValidateDocument_success() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("document:7001")
                .entityType(SearchEntityType.DOCUMENT)
                .sourceId(7001L)
                .companyId(88L)
                .schemaVersion(DocumentIndexDefinition.SCHEMA_VERSION)
                .title("Software Architect Role Expectations")
                .content("Software Architect Role Expectations Guide PDF")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        envelope.addAttribute("documentCategory", "APPLICATION_ATTACHMENT");
        envelope.addAttribute("originalFilename", "Role_Expectations.pdf");
        envelope.addAttribute("mimeType", "application/pdf");
        envelope.addAttribute("fileSize", 524288L);
        envelope.addAttribute("fileChecksum", "abc123sha256");
        envelope.addAttribute("verificationStatus", "VERIFIED");
        envelope.addAttribute("candidateId", 2048L);
        envelope.addAttribute("applicationId", 120L);
        envelope.addAttribute("ownerId", 1001L);
        envelope.addAttribute("isActive", true);
        envelope.addAttribute("isPublic", true);

        assertThatCode(() -> validator.validateDocument(envelope))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Document Invariant: Mismatched entity type is rejected")
    void testValidateDocument_rejectsEntityTypeMismatch() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("document:7001")
                .entityType(SearchEntityType.JOB) // Invalid entity type for document index
                .sourceId(7001L)
                .companyId(88L)
                .schemaVersion(DocumentIndexDefinition.SCHEMA_VERSION)
                .title("Software Architect Document")
                .content("Content")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        assertThatThrownBy(() -> validator.validateDocument(envelope))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid entityType for document search");
    }

    @Test
    @DisplayName("Document Invariant: Non-canonical document ID format is rejected")
    void testValidateDocument_rejectsInvalidId() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("doc_7001") // Non-canonical ID format
                .entityType(SearchEntityType.DOCUMENT)
                .sourceId(7001L)
                .companyId(88L)
                .schemaVersion(DocumentIndexDefinition.SCHEMA_VERSION)
                .title("Software Architect Document")
                .content("Content")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        assertThatThrownBy(() -> validator.validateDocument(envelope))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Deterministic ID mismatch. Expected [document:7001]");
    }

    @Test
    @DisplayName("Document Invariant: Blank document title is rejected")
    void testValidateDocument_rejectsBlankTitle() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("document:7001")
                .entityType(SearchEntityType.DOCUMENT)
                .sourceId(7001L)
                .companyId(88L)
                .schemaVersion(DocumentIndexDefinition.SCHEMA_VERSION)
                .title("   ")
                .content("Content")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        assertThatThrownBy(() -> validator.validateDocument(envelope))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Document title must not be blank");
    }

    @Test
    @DisplayName("Data Minimization Invariant: Prohibited storage reference attribute in envelope is rejected")
    void testValidateDocument_rejectsSensitiveStorageReference() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("document:7001")
                .entityType(SearchEntityType.DOCUMENT)
                .sourceId(7001L)
                .companyId(88L)
                .schemaVersion(DocumentIndexDefinition.SCHEMA_VERSION)
                .title("Candidate Resume")
                .content("Candidate Resume")
                .visibility(SearchVisibility.COMPANY_INTERNAL)
                .build();

        envelope.addAttribute("storageReference", "s3://hyrrapp-secure-vault/resumes/cand_2048_resume.pdf");

        assertThatThrownBy(() -> validator.validateDocument(envelope))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("Security violation: sensitive field 'storageReference' found");
    }

    @Test
    @DisplayName("Data Minimization Invariant: Prohibited internal verification notes attribute in envelope is rejected")
    void testValidateDocument_rejectsSensitiveVerificationNotes() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("document:7001")
                .entityType(SearchEntityType.DOCUMENT)
                .sourceId(7001L)
                .companyId(88L)
                .schemaVersion(DocumentIndexDefinition.SCHEMA_VERSION)
                .title("Degree Certificate")
                .content("Degree Certificate")
                .visibility(SearchVisibility.COMPANY_INTERNAL)
                .build();

        envelope.addAttribute("verificationNotes", "Candidate failed background verification check on previous degree");

        assertThatThrownBy(() -> validator.validateDocument(envelope))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("Security violation: sensitive field 'verificationNotes' found");
    }
}

