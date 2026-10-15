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

@DisplayName("Module 14: Authorized Representative Validation Unit Tests")
public class AuthorizedRepresentativeValidationTest {

    private AuthorizedRepresentativeValidator validator;
    private CompanyVerificationValidator companyValidator;

    @BeforeEach
    public void setUp() {
        validator = new AuthorizedRepresentativeValidator();
        companyValidator = new CompanyVerificationValidator(new TaxIdentificationValidator(), validator);
    }

    // =========================================================================
    // 1. LEGAL NAME VALIDATION
    // =========================================================================

    @Test
    @DisplayName("Legal Name: Accepts valid representative names with spaces, hyphens, and periods")
    public void testValidLegalNames() {
        assertEquals("Jane Doe", validator.validateRepresentativeName("Jane Doe"));
        assertEquals("Dr. Robert O'Connor-Smith", validator.validateRepresentativeName("  Dr. Robert O'Connor-Smith  "));
        assertEquals("Jean-Luc Picard", validator.validateRepresentativeName("Jean-Luc Picard"));
        assertEquals("Ananya Sharma", validator.validateRepresentativeName("Ananya Sharma"));
    }

    @Test
    @DisplayName("Legal Name: Rejects null, blank, too short, or names containing numbers / script tags")
    public void testInvalidLegalNames() {
        assertThrows(BadRequestException.class, () -> validator.validateRepresentativeName(null));
        assertThrows(BadRequestException.class, () -> validator.validateRepresentativeName("   "));
        assertThrows(BadRequestException.class, () -> validator.validateRepresentativeName("J")); // too short
        assertThrows(BadRequestException.class, () -> validator.validateRepresentativeName("User123")); // digits
        assertThrows(BadRequestException.class, () -> validator.validateRepresentativeName("<script>alert(1)</script>"));
    }

    // =========================================================================
    // 2. OFFICIAL EMAIL VALIDATION
    // =========================================================================

    @Test
    @DisplayName("Official Email: Accepts RFC compliant corporate email addresses")
    public void testValidOfficialEmail() {
        assertEquals("jane.doe@acme.com", validator.validateOfficialEmail("jane.doe@acme.com"));
        assertEquals("director@sub.enterprise.co.uk", validator.validateOfficialEmail("  DIRECTOR@sub.enterprise.co.uk  "));
    }

    @Test
    @DisplayName("Official Email: Rejects malformed or empty email addresses")
    public void testInvalidOfficialEmail() {
        assertThrows(BadRequestException.class, () -> validator.validateOfficialEmail(null));
        assertThrows(BadRequestException.class, () -> validator.validateOfficialEmail(""));
        assertThrows(BadRequestException.class, () -> validator.validateOfficialEmail("not-an-email"));
        assertThrows(BadRequestException.class, () -> validator.validateOfficialEmail("missing-domain@"));
    }

    // =========================================================================
    // 3. DESIGNATION / TITLE VALIDATION
    // =========================================================================

    @Test
    @DisplayName("Designation: Accepts valid corporate executive and legal titles")
    public void testValidDesignations() {
        assertEquals("Director", validator.validateDesignation("Director"));
        assertEquals("Managing Director & CEO", validator.validateDesignation("  Managing Director & CEO  "));
        assertEquals("Designated Partner / Legal Signatory", validator.validateDesignation("Designated Partner / Legal Signatory"));
        assertEquals("Vice President, HR", validator.validateDesignation("Vice President, HR"));
    }

    @Test
    @DisplayName("Designation: Rejects empty or invalid designations")
    public void testInvalidDesignations() {
        assertThrows(BadRequestException.class, () -> validator.validateDesignation(null));
        assertThrows(BadRequestException.class, () -> validator.validateDesignation("   "));
        assertThrows(BadRequestException.class, () -> validator.validateDesignation("A")); // too short
    }

    // =========================================================================
    // 4. AUTHORIZATION CAPACITY VALIDATION
    // =========================================================================

    @Test
    @DisplayName("Authorization Type: Accepts recognized legal capacities and bases of authority")
    public void testValidAuthorizationTypes() {
        assertEquals("DIRECTOR", validator.validateAuthorizationType("DIRECTOR"));
        assertEquals("MANAGING_DIRECTOR", validator.validateAuthorizationType("managing director"));
        assertEquals("BOARD_RESOLUTION", validator.validateAuthorizationType("board_resolution"));
        assertEquals("AUTHORIZED_SIGNATORY", validator.validateAuthorizationType("Authorized Signatory"));
        assertEquals("POWER_OF_ATTORNEY", validator.validateAuthorizationType("power of attorney"));
        assertEquals("DESIGNATED_PARTNER", validator.validateAuthorizationType("designated partner"));
        assertEquals("SOLE_PROPRIETOR", validator.validateAuthorizationType("SOLE_PROPRIETOR"));
    }

    @Test
    @DisplayName("Authorization Type: Rejects arbitrary or unsupported capacity types")
    public void testInvalidAuthorizationTypes() {
        assertThrows(BadRequestException.class, () -> validator.validateAuthorizationType(null));
        assertThrows(BadRequestException.class, () -> validator.validateAuthorizationType(""));
        assertThrows(BadRequestException.class, () -> validator.validateAuthorizationType("INTERN"));
        assertThrows(BadRequestException.class, () -> validator.validateAuthorizationType("UNAUTHORIZED_THIRD_PARTY"));
    }

    // =========================================================================
    // 5. CONTACT PHONE VALIDATION
    // =========================================================================

    @Test
    @DisplayName("Contact Phone: Accepts valid business contact phone numbers")
    public void testValidContactPhones() {
        assertEquals("+1-555-0199", validator.validateContactPhone("+1-555-0199"));
        assertEquals("+91 9876543210", validator.validateContactPhone("+91 9876543210"));
        assertEquals("(555) 123-4567", validator.validateContactPhone("(555) 123-4567"));
        assertNull(validator.validateContactPhone(null));
        assertNull(validator.validateContactPhone(""));
    }

    @Test
    @DisplayName("Contact Phone: Rejects malformed phone formats")
    public void testInvalidContactPhones() {
        assertThrows(BadRequestException.class, () -> validator.validateContactPhone("123")); // too short
        assertThrows(BadRequestException.class, () -> validator.validateContactPhone("abc-def-ghij"));
    }

    // =========================================================================
    // 6. SENSITIVE PRIVACY MASKING
    // =========================================================================

    @Test
    @DisplayName("Privacy Masking: Correctly masks representative name, email, and phone")
    public void testPrivacyMasking() {
        assertEquals("j***e@acme.com", validator.maskEmail("jane@acme.com"));
        assertEquals("d***r@sub.domain.org", validator.maskEmail("director@sub.domain.org"));
        assertEquals("+91****3210", validator.maskPhone("+91 9876543210"));
        assertEquals("Jane D**", validator.maskName("Jane Doe"));
        assertEquals("Robert O** S**", validator.maskName("Robert O'Connor Smith"));
    }

    // =========================================================================
    // 7. STAGE SUBMISSION VALIDATION IN COMPANY VERIFICATION VALIDATOR
    // =========================================================================

    @Test
    @DisplayName("Stage Submission: Valid representative payload passes stage validation")
    public void testValidRepresentativeStageSubmission() {
        Map<String, Object> data = new HashMap<>();
        data.put("representativeName", "Jane Doe");
        data.put("designation", "Director & CEO");
        data.put("officialEmail", "jane.doe@acme.com");
        data.put("authorizationType", "BOARD_RESOLUTION");
        data.put("contactNumber", "+1-555-0199");

        StageSubmissionRequest request = StageSubmissionRequest.builder()
                .stageKey("AUTHORIZED_REPRESENTATIVE")
                .declarationAccepted(true)
                .submissionNotes("Corporate executive representative submitted.")
                .stageData(data)
                .build();

        // 1 uploaded authorization document satisfies alternative evidence stage
        assertDoesNotThrow(() -> companyValidator.validateStageSubmission(
                "AUTHORIZED_REPRESENTATIVE",
                request,
                List.of("representativeName", "designation", "officialEmail", "authorizationType"),
                List.of("AUTHORIZATION_LETTER"),
                1
        ));
    }

    @Test
    @DisplayName("Stage Submission: Rejects submission missing required representative fields")
    public void testMissingRequiredRepresentativeFields() {
        Map<String, Object> missingEmail = new HashMap<>();
        missingEmail.put("representativeName", "Jane Doe");
        missingEmail.put("designation", "Director");
        missingEmail.put("authorizationType", "BOARD_RESOLUTION");
        // missing officialEmail

        StageSubmissionRequest request = StageSubmissionRequest.builder()
                .stageKey("AUTHORIZED_REPRESENTATIVE")
                .declarationAccepted(true)
                .stageData(missingEmail)
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                companyValidator.validateStageSubmission(
                        "AUTHORIZED_REPRESENTATIVE",
                        request,
                        List.of("representativeName", "designation", "officialEmail", "authorizationType"),
                        List.of("AUTHORIZATION_LETTER"),
                        1
                ));
        assertTrue(ex.getMessage().contains("officialEmail"));
    }

    @Test
    @DisplayName("Stage Submission: Rejects submission when evidence document is missing")
    public void testMissingRepresentativeEvidence() {
        Map<String, Object> data = new HashMap<>();
        data.put("representativeName", "Jane Doe");
        data.put("designation", "Director");
        data.put("officialEmail", "jane.doe@acme.com");
        data.put("authorizationType", "BOARD_RESOLUTION");

        StageSubmissionRequest request = StageSubmissionRequest.builder()
                .stageKey("AUTHORIZED_REPRESENTATIVE")
                .declarationAccepted(true)
                .stageData(data)
                .build();

        // 0 documents provided
        assertThrows(BadRequestException.class, () ->
                companyValidator.validateStageSubmission(
                        "AUTHORIZED_REPRESENTATIVE",
                        request,
                        List.of("representativeName", "designation", "officialEmail", "authorizationType"),
                        List.of("AUTHORIZATION_LETTER"),
                        0
                ));
    }
}
