package com.hyrrapp.modules.company.validation;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.company.dto.*;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 4: Company Verification DTO & Domain Validation Tests")
public class CompanyVerificationValidationTest {

    private static Validator validator;
    private final CompanyVerificationValidator domainValidator = new CompanyVerificationValidator();

    @BeforeAll
    public static void setUpValidator() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    // =========================================================================
    // A. COMPANY INFORMATION DTO & DOMAIN VALIDATION
    // =========================================================================

    @Test
    @DisplayName("CompanyInformationUpdateRequest: valid request produces zero bean violations")
    public void testValidCompanyInformationRequest() {
        CompanyInformationUpdateRequest req = CompanyInformationUpdateRequest.builder()
                .legalName("Acme Global Technologies Inc")
                .displayName("Acme Global")
                .businessRegistrationNumber("U72200KA2020PTC123456")
                .taxId("29AAAAA0000A1Z5")
                .companyType("PRIVATE_LIMITED")
                .country("India")
                .contactEmail("contact@acmeglobal.com")
                .websiteUrl("https://acmeglobal.com")
                .build();

        Set<ConstraintViolation<CompanyInformationUpdateRequest>> violations = validator.validate(req);
        assertTrue(violations.isEmpty(), "Expected no violations for valid company info request");

        assertDoesNotThrow(() -> domainValidator.validateCompanyInformation(req));
    }

    @Test
    @DisplayName("CompanyInformationUpdateRequest: blank legal name and invalid email trigger bean violations")
    public void testInvalidCompanyInformationBeanViolations() {
        CompanyInformationUpdateRequest req = CompanyInformationUpdateRequest.builder()
                .legalName("") // blank
                .businessRegistrationNumber("REG-12345")
                .companyType("CORP")
                .country("US")
                .contactEmail("invalid-email-address") // invalid email
                .websiteUrl("ftp://acme.com") // invalid protocol
                .build();

        Set<ConstraintViolation<CompanyInformationUpdateRequest>> violations = validator.validate(req);
        assertFalse(violations.isEmpty(), "Expected violations for blank legal name and invalid email");

        boolean hasLegalNameError = violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("legalName"));
        boolean hasEmailError = violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("contactEmail"));
        boolean hasUrlError = violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("websiteUrl"));

        assertTrue(hasLegalNameError, "Should contain legalName validation error");
        assertTrue(hasEmailError, "Should contain contactEmail validation error");
        assertTrue(hasUrlError, "Should contain websiteUrl validation error");
    }

    @Test
    @DisplayName("Domain Validation: Indian CIN / LLPIN format vs invalid registration numbers")
    public void testIndianRegistrationNumberValidation() {
        // Valid Indian CIN
        assertDoesNotThrow(() -> domainValidator.validateRegistrationNumber("India", "U72200KA2020PTC123456"));
        // Valid Indian LLPIN
        assertDoesNotThrow(() -> domainValidator.validateRegistrationNumber("India", "AAA-1234"));
        // Valid alphanumeric state reg
        assertDoesNotThrow(() -> domainValidator.validateRegistrationNumber("India", "MH-REG-987654"));

        // Invalid registration number
        assertThrows(BadRequestException.class, () ->
                domainValidator.validateRegistrationNumber("India", "123"));
    }

    @Test
    @DisplayName("Domain Validation: US EIN format validation")
    public void testUsEinValidation() {
        assertDoesNotThrow(() -> domainValidator.validateTaxId("US", "12-3456789"));
        assertThrows(BadRequestException.class, () -> domainValidator.validateTaxId("US", "123456789"));
        assertThrows(BadRequestException.class, () -> domainValidator.validateTaxId("US", "AB-CDEFG"));
    }

    @Test
    @DisplayName("Domain Validation: Indian GSTIN format validation")
    public void testIndianGstinValidation() {
        assertDoesNotThrow(() -> domainValidator.validateTaxId("India", "29AAAAA0000A1Z5"));
        assertThrows(BadRequestException.class, () -> domainValidator.validateTaxId("India", "INVALID_GSTIN_123"));
    }

    @Test
    @DisplayName("Domain Validation: Website URL rejects localhost and malformed schemes")
    public void testWebsiteUrlSecurityValidation() {
        assertDoesNotThrow(() -> domainValidator.validateWebsiteUrl("https://mycompany.com"));
        assertDoesNotThrow(() -> domainValidator.validateWebsiteUrl("http://mycompany.org/about"));

        assertThrows(BadRequestException.class, () -> domainValidator.validateWebsiteUrl("http://localhost:8080"));
        assertThrows(BadRequestException.class, () -> domainValidator.validateWebsiteUrl("http://127.0.0.1/admin"));
        assertThrows(BadRequestException.class, () -> domainValidator.validateWebsiteUrl("ftp://mycompany.com"));
        assertThrows(BadRequestException.class, () -> domainValidator.validateWebsiteUrl("javascript:alert(1)"));
    }

    // =========================================================================
    // B. STAGE SUBMISSION DTO & PREREQUISITE VALIDATION
    // =========================================================================

    @Test
    @DisplayName("StageSubmissionRequest: rejects false declarationAccepted via Bean Validation")
    public void testStageSubmissionDeclarationValidation() {
        StageSubmissionRequest req = StageSubmissionRequest.builder()
                .stageKey("COMPANY_INFORMATION")
                .declarationAccepted(false) // rejected!
                .submissionNotes("Submitting notes")
                .build();

        Set<ConstraintViolation<StageSubmissionRequest>> violations = validator.validate(req);
        assertFalse(violations.isEmpty(), "Should fail bean validation when declarationAccepted is false");
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("declarationAccepted")));
    }

    @Test
    @DisplayName("StageSubmission: rejects submission when required fields are missing")
    public void testStageSubmissionMissingRequiredFields() {
        StageSubmissionRequest req = StageSubmissionRequest.builder()
                .stageKey("COMPANY_INFORMATION")
                .declarationAccepted(true)
                .stageData(Map.of("legalName", "Acme Inc")) // missing businessRegistrationNumber and country
                .build();

        List<String> requiredFields = List.of("legalName", "businessRegistrationNumber", "country");

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                domainValidator.validateStageSubmission("COMPANY_INFORMATION", req, requiredFields, Collections.emptyList(), 0));

        assertTrue(ex.getMessage().contains("businessRegistrationNumber"));
        assertTrue(ex.getMessage().contains("country"));
    }

    @Test
    @DisplayName("StageSubmission: rejects submission when required evidence documents are incomplete")
    public void testStageSubmissionMissingEvidence() {
        StageSubmissionRequest req = StageSubmissionRequest.builder()
                .stageKey("REGISTRATION_DOCUMENTS")
                .declarationAccepted(true)
                .stageData(Map.of("docNumber", "DOC-123"))
                .evidenceDocumentIds(Collections.emptyList())
                .build();

        List<String> requiredEvidence = List.of("CERTIFICATE_OF_INCORPORATION", "TAX_REGISTRATION");

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                domainValidator.validateStageSubmission("REGISTRATION_DOCUMENTS", req, List.of("docNumber"), requiredEvidence, 0));

        assertTrue(ex.getMessage().contains("Required evidence documents are incomplete"));
    }

    // =========================================================================
    // C. REVIEWER DECISION & CLARIFICATION VALIDATION
    // =========================================================================

    @Test
    @DisplayName("StageDecisionRequest: rejects invalid decision enum pattern")
    public void testStageDecisionPatternValidation() {
        StageDecisionRequest req = StageDecisionRequest.builder()
                .decision("INVALID_ACTION_NAME") // Not allowed
                .reviewerReason("Test reason")
                .build();

        Set<ConstraintViolation<StageDecisionRequest>> violations = validator.validate(req);
        assertFalse(violations.isEmpty(), "Should fail pattern validation for unrecognized decision");
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("decision")));
    }

    @Test
    @DisplayName("Domain Validation: Rejection decision strictly requires an explanation")
    public void testReviewerRejectionRequiresReason() {
        StageDecisionRequest req = StageDecisionRequest.builder()
                .decision("REJECT_STAGE")
                .reviewerReason(null) // missing reason!
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                domainValidator.validateReviewerDecision(req, "UNDER_REVIEW"));
        assertTrue(ex.getMessage().contains("explanation/reason is strictly required"));
    }

    @Test
    @DisplayName("ClarificationRequest: validates message length and mandatory category")
    public void testClarificationRequestValidation() {
        ClarificationRequest req = ClarificationRequest.builder()
                .stageKey("COMPANY_INFORMATION")
                .message("Too short") // < 10 chars
                .category("DOCUMENTATION")
                .build();

        Set<ConstraintViolation<ClarificationRequest>> violations = validator.validate(req);
        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("message")));

        assertThrows(BadRequestException.class, () -> domainValidator.validateClarificationRequest(req));
    }

    // =========================================================================
    // D. PAGINATION, SORTING & DOCUMENT METADATA VALIDATION
    // =========================================================================

    @Test
    @DisplayName("Pagination & Sorting: rejects negative page, oversized page size, and SQL injection sort fields")
    public void testPaginationAndSortingValidation() {
        Set<String> allowedSorts = Set.of("submittedAt", "createdAt", "status");

        // Negative page
        assertThrows(BadRequestException.class, () ->
                domainValidator.validatePaginationAndSorting(-1, 10, "submittedAt", "ASC", allowedSorts));

        // Oversized page (> 100)
        assertThrows(BadRequestException.class, () ->
                domainValidator.validatePaginationAndSorting(0, 150, "submittedAt", "ASC", allowedSorts));

        // Disallowed sort field (SQL injection attempt)
        assertThrows(BadRequestException.class, () ->
                domainValidator.validatePaginationAndSorting(0, 20, "1; DROP TABLE users;--", "ASC", allowedSorts));

        // Invalid sort direction
        assertThrows(BadRequestException.class, () ->
                domainValidator.validatePaginationAndSorting(0, 20, "submittedAt", "SIDEWAYS", allowedSorts));

        // Valid sorting
        assertDoesNotThrow(() ->
                domainValidator.validatePaginationAndSorting(0, 20, "submittedAt", "DESC", allowedSorts));
    }

    @Test
    @DisplayName("Document Metadata: detects path traversal, invalid extensions, and disallowed MIME types")
    public void testDocumentMetadataValidation() {
        long maxSizeBytes = 10 * 1024 * 1024; // 10MB

        // Path traversal attack in filename
        assertThrows(BadRequestException.class, () ->
                domainValidator.validateDocumentMetadata("../../etc/passwd.pdf", "application/pdf", 1024, maxSizeBytes));

        // Disallowed file extension (.exe)
        assertThrows(BadRequestException.class, () ->
                domainValidator.validateDocumentMetadata("malware.exe", "application/pdf", 1024, maxSizeBytes));

        // Disallowed MIME type
        assertThrows(BadRequestException.class, () ->
                domainValidator.validateDocumentMetadata("script.pdf", "application/x-sh", 1024, maxSizeBytes));

        // Empty file (0 bytes)
        assertThrows(BadRequestException.class, () ->
                domainValidator.validateDocumentMetadata("empty.pdf", "application/pdf", 0, maxSizeBytes));

        // Oversized file (> 10MB)
        assertThrows(BadRequestException.class, () ->
                domainValidator.validateDocumentMetadata("large.pdf", "application/pdf", 15 * 1024 * 1024, maxSizeBytes));

        // Valid document
        assertDoesNotThrow(() ->
                domainValidator.validateDocumentMetadata("certificate.pdf", "application/pdf", 512 * 1024, maxSizeBytes));
    }
}
