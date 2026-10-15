package com.hyrrapp.modules.company.validation;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.company.dto.StageSubmissionRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 13: Tax Identification & GSTIN Validation Tests")
public class TaxIdentificationValidationTest {

    private TaxIdentificationValidator validator;
    private CompanyVerificationValidator companyValidator;

    @BeforeEach
    public void setUp() {
        validator = new TaxIdentificationValidator();
        companyValidator = new CompanyVerificationValidator(validator);
    }

    // =========================================================================
    // A. INDIAN PAN VALIDATION
    // =========================================================================

    @Test
    @DisplayName("PAN Validation: Valid corporate and individual PAN formats are accepted")
    public void testValidPanFormats() {
        // Corporate PAN (C)
        assertDoesNotThrow(() -> validator.validatePan("AAACA1234A"));
        assertEquals("AAACA1234A", validator.validatePan("  aaaca1234a  "));

        // Individual (P), Firm (F), Trust (T), Government (G)
        assertDoesNotThrow(() -> validator.validatePan("ABCPE1234F"));
        assertDoesNotThrow(() -> validator.validatePan("XYZFP5678G"));
        assertDoesNotThrow(() -> validator.validatePan("DELTP9999M"));
        assertDoesNotThrow(() -> validator.validatePan("GOVGA0001Z"));

        assertTrue(validator.isValidPan("AAACA1234A"));
        assertTrue(validator.isValidPan("ABCPE1234F"));
    }

    @Test
    @DisplayName("PAN Validation: Rejects malformed and empty PANs")
    public void testInvalidPanFormats() {
        // Empty or null
        assertThrows(BadRequestException.class, () -> validator.validatePan(null));
        assertThrows(BadRequestException.class, () -> validator.validatePan("   "));

        // Invalid length
        assertThrows(BadRequestException.class, () -> validator.validatePan("AAACA1234"));
        assertThrows(BadRequestException.class, () -> validator.validatePan("AAACA12345A"));

        // Invalid entity type character (4th char is 'Z')
        assertThrows(BadRequestException.class, () -> validator.validatePan("AAAZA1234A"));

        // Digits in alphabetic section or letters in digits section
        assertThrows(BadRequestException.class, () -> validator.validatePan("123451234A"));
        assertThrows(BadRequestException.class, () -> validator.validatePan("AAACAAAAAA"));

        assertFalse(validator.isValidPan("INVALID"));
    }

    // =========================================================================
    // B. INDIAN GSTIN STRUCTURAL & CHECKSUM VALIDATION
    // =========================================================================

    @Test
    @DisplayName("GSTIN Validation: Valid GSTIN structure and Luhn Mod-36 checksums pass")
    public void testValidGstinAndChecksum() {
        // Known valid GSTINs with verified checksums
        String gstin1 = "09AAAUP8175A1ZG"; // UP (09)
        String gstin2 = "27AASCS2460H1Z0"; // Maharashtra (27)

        assertDoesNotThrow(() -> validator.validateGstin(gstin1, true));
        assertDoesNotThrow(() -> validator.validateGstin(gstin2, true));
        assertEquals("27AASCS2460H1Z0", validator.validateGstin("  27aascs2460h1z0  ", true));

        assertTrue(validator.isValidGstinFormat(gstin1));
        assertTrue(validator.isValidGstinChecksum(gstin1));
        assertTrue(validator.isValidGstinChecksum(gstin2));
    }

    @Test
    @DisplayName("GSTIN Validation: Computes correct 15th Mod-36 checksum character")
    public void testCalculateGstinChecksum() {
        // Checksum for 09AAAUP8175A1Z is G
        assertEquals('G', validator.calculateGstinChecksum("09AAAUP8175A1Z"));

        // Checksum for 27AASCS2460H1Z is 0
        assertEquals('0', validator.calculateGstinChecksum("27AASCS2460H1Z"));
    }

    @Test
    @DisplayName("GSTIN Validation: Rejects invalid checksum, state code, and length")
    public void testInvalidGstin() {
        // Empty / null
        assertThrows(BadRequestException.class, () -> validator.validateGstin(null, false));
        assertThrows(BadRequestException.class, () -> validator.validateGstin("", false));

        // Invalid length
        assertThrows(BadRequestException.class, () -> validator.validateGstin("27AASCS2460H1Z", false));

        // Invalid state code 00 or 98
        assertThrows(BadRequestException.class, () -> validator.validateGstin("00AAAUP8175A1ZG", false));
        assertThrows(BadRequestException.class, () -> validator.validateGstin("98AAAUP8175A1ZG", false));

        // Invalid checksum (expected 0, provided 9)
        assertThrows(BadRequestException.class, () -> validator.validateGstin("27AASCS2460H1Z9", true));

        assertFalse(validator.isValidGstinChecksum("27AASCS2460H1Z9"));
    }

    // =========================================================================
    // C. PAN & GSTIN RELATIONSHIP VALIDATION
    // =========================================================================

    @Test
    @DisplayName("PAN & GSTIN Relationship: Matches embedded PAN with declared PAN")
    public void testPanAndGstinMatch() {
        String pan = "AASCS2460H";
        String gstin = "27AASCS2460H1Z0";

        assertDoesNotThrow(() -> validator.validatePanAndGstinMatch(pan, gstin));
        assertDoesNotThrow(() -> validator.validatePanAndGstinMatch("aascs2460h", "27aascs2460h1z0"));

        // Mismatched PAN
        String differentPan = "AAACA1234A";
        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                validator.validatePanAndGstinMatch(differentPan, gstin));
        assertTrue(ex.getMessage().contains("does not match"));
    }

    // =========================================================================
    // D. US EIN & INTERNATIONAL TAX ID VALIDATION
    // =========================================================================

    @Test
    @DisplayName("US EIN Validation: Valid and invalid formats")
    public void testUsEinValidation() {
        assertEquals("12-3456789", validator.validateUsEin("12-3456789"));
        assertThrows(BadRequestException.class, () -> validator.validateUsEin("123456789"));
        assertThrows(BadRequestException.class, () -> validator.validateUsEin("AB-CDEFG"));
    }

    @Test
    @DisplayName("Jurisdiction Validation: Automatically routes validation by country")
    public void testJurisdictionRouting() {
        assertDoesNotThrow(() -> validator.validateTaxIdByJurisdiction("India", "AAACA1234A"));
        assertDoesNotThrow(() -> validator.validateTaxIdByJurisdiction("India", "27AASCS2460H1Z0"));
        assertDoesNotThrow(() -> validator.validateTaxIdByJurisdiction("US", "12-3456789"));
        assertDoesNotThrow(() -> validator.validateTaxIdByJurisdiction("UK", "GB-12345678"));

        assertThrows(BadRequestException.class, () ->
                validator.validateTaxIdByJurisdiction("India", "INVALID_TAX_ID"));
    }

    // =========================================================================
    // E. SENSITIVE IDENTIFIER MASKING
    // =========================================================================

    @Test
    @DisplayName("Masking: Masks PAN and GSTIN to prevent privacy leakage")
    public void testSensitiveMasking() {
        assertEquals("AAACA****A", validator.maskPan("AAACA1234A"));
        assertEquals("27AASCS****H*Z*", validator.maskGstin("27AASCS2460H1Z0"));
        assertEquals("12****89", validator.maskTaxIdentifier("12-3456789"));
        assertEquals("AAACA****A", validator.maskTaxIdentifier("AAACA1234A"));
    }

    // =========================================================================
    // F. STAGE SUBMISSION VALIDATION IN COMPANY VERIFICATION VALIDATOR
    // =========================================================================

    @Test
    @DisplayName("Stage Submission: TAX_IDENTIFICATION allows optional GSTIN when exempt")
    public void testTaxIdentificationStageSubmission() {
        Map<String, Object> data = new HashMap<>();
        data.put("taxId", "AAACA1234A");
        data.put("gstin", ""); // exempt / not registered
        data.put("country", "India");

        StageSubmissionRequest request = StageSubmissionRequest.builder()
                .stageKey("TAX_IDENTIFICATION")
                .declarationAccepted(true)
                .stageData(data)
                .build();

        // Should succeed with 1 valid uploaded evidence document
        assertDoesNotThrow(() -> companyValidator.validateStageSubmission(
                "TAX_IDENTIFICATION",
                request,
                List.of("taxId", "gstin"),
                List.of("TAX_REGISTRATION"),
                1
        ));
    }

    @Test
    @DisplayName("Stage Submission: Rejects TAX_IDENTIFICATION submission when empty or mismatched")
    public void testTaxIdentificationStageRejections() {
        // Missing declaration
        StageSubmissionRequest noDecl = StageSubmissionRequest.builder()
                .stageKey("TAX_IDENTIFICATION")
                .declarationAccepted(false)
                .stageData(Map.of("taxId", "AAACA1234A"))
                .build();
        assertThrows(BadRequestException.class, () -> companyValidator.validateStageSubmission(
                "TAX_IDENTIFICATION", noDecl, List.of("taxId"), List.of("TAX_REGISTRATION"), 1));

        // Missing evidence
        StageSubmissionRequest validDataNoDoc = StageSubmissionRequest.builder()
                .stageKey("TAX_IDENTIFICATION")
                .declarationAccepted(true)
                .stageData(Map.of("taxId", "AAACA1234A"))
                .build();
        assertThrows(BadRequestException.class, () -> companyValidator.validateStageSubmission(
                "TAX_IDENTIFICATION", validDataNoDoc, List.of("taxId"), List.of("TAX_REGISTRATION"), 0));

        // Mismatched PAN and GSTIN
        StageSubmissionRequest mismatched = StageSubmissionRequest.builder()
                .stageKey("TAX_IDENTIFICATION")
                .declarationAccepted(true)
                .stageData(Map.of("taxId", "AAACA1234A", "gstin", "27AASCS2460H1Z0"))
                .build();
        assertThrows(BadRequestException.class, () -> companyValidator.validateStageSubmission(
                "TAX_IDENTIFICATION", mismatched, List.of("taxId"), List.of("TAX_REGISTRATION"), 1));
    }
}
