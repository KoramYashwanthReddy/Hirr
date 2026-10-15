package com.hyrrapp.modules.company.validation;

import com.hyrrapp.common.exception.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 15: Business Address Validation Unit Tests")
public class BusinessAddressValidationTest {

    private BusinessAddressValidator validator;
    private CompanyVerificationValidator companyValidator;

    @BeforeEach
    public void setUp() {
        validator = new BusinessAddressValidator();
        companyValidator = new CompanyVerificationValidator(
                new TaxIdentificationValidator(),
                new AuthorizedRepresentativeValidator(),
                validator
        );
    }

    // =========================================================================
    // 1. ADDRESS LINE 1 VALIDATION
    // =========================================================================

    @Test
    @DisplayName("Address Line 1: Accepts valid street addresses and collapses extra whitespace")
    public void testValidAddressLine1() {
        assertEquals("100 Innovation Way, Suite 400", validator.validateAddressLine1("100 Innovation Way, Suite 400"));
        assertEquals("Plot No. 42, Tech Park Central", validator.validateAddressLine1("   Plot No. 42,   Tech Park Central   "));
        assertEquals("12/A Baker Street", validator.validateAddressLine1("12/A Baker Street"));
    }

    @Test
    @DisplayName("Address Line 1: Rejects null, blank, too short, too long, or control characters")
    public void testInvalidAddressLine1() {
        assertThrows(BadRequestException.class, () -> validator.validateAddressLine1(null));
        assertThrows(BadRequestException.class, () -> validator.validateAddressLine1("   "));
        assertThrows(BadRequestException.class, () -> validator.validateAddressLine1("AB")); // less than 3 chars
        assertThrows(BadRequestException.class, () -> validator.validateAddressLine1("A".repeat(201))); // exceeds 200
        assertThrows(BadRequestException.class, () -> validator.validateAddressLine1("100 Main St\u0000Suite 4")); // null byte
        assertThrows(BadRequestException.class, () -> validator.validateAddressLine1("100 Main St\u001FSuite 4")); // control char
    }

    // =========================================================================
    // 2. ADDRESS LINE 2 VALIDATION
    // =========================================================================

    @Test
    @DisplayName("Address Line 2: Optional; validates length and control characters when provided")
    public void testAddressLine2() {
        assertNull(validator.validateAddressLine2(null));
        assertNull(validator.validateAddressLine2("   "));
        assertEquals("Tower B, 4th Floor", validator.validateAddressLine2("  Tower B,   4th Floor  "));
        assertThrows(BadRequestException.class, () -> validator.validateAddressLine2("B".repeat(201)));
        assertThrows(BadRequestException.class, () -> validator.validateAddressLine2("Floor 2\u0007"));
    }

    // =========================================================================
    // 3. CITY & STATE / LOCALITY VALIDATION (UNICODE SUPPORT)
    // =========================================================================

    @Test
    @DisplayName("City / State: Accepts valid international Unicode names")
    public void testValidCityAndState() {
        assertEquals("Bengaluru", validator.validateCity("Bengaluru"));
        assertEquals("São Paulo", validator.validateCity("São Paulo"));
        assertEquals("Zürich", validator.validateCity("Zürich"));
        assertEquals("München", validator.validateCity("München"));
        assertEquals("St. John's", validator.validateCity("St. John's"));

        assertEquals("Karnataka", validator.validateState("Karnataka"));
        assertEquals("California", validator.validateState("California"));
        assertEquals("Île-de-France", validator.validateState("Île-de-France"));
        assertEquals("Bavaria", validator.validateState("Bavaria"));
    }

    @Test
    @DisplayName("City / State: Rejects empty, too short, or malformed localities")
    public void testInvalidCityAndState() {
        assertThrows(BadRequestException.class, () -> validator.validateCity(null));
        assertThrows(BadRequestException.class, () -> validator.validateCity(""));
        assertThrows(BadRequestException.class, () -> validator.validateCity("A")); // < 2 chars
        assertThrows(BadRequestException.class, () -> validator.validateCity("<script>City</script>"));

        assertThrows(BadRequestException.class, () -> validator.validateState(null));
        assertThrows(BadRequestException.class, () -> validator.validateState("   "));
        assertThrows(BadRequestException.class, () -> validator.validateState("S"));
    }

    // =========================================================================
    // 4. COUNTRY-SPECIFIC POSTAL CODE VALIDATION
    // =========================================================================

    @Test
    @DisplayName("Postal Code: India 6-digit PIN code rules")
    public void testIndiaPinCode() {
        assertEquals("560103", validator.validatePostalCode("India", "560103"));
        assertEquals("110 001", validator.validatePostalCode("IN", "110 001"));
        assertThrows(BadRequestException.class, () -> validator.validatePostalCode("India", "012345")); // starts with 0
        assertThrows(BadRequestException.class, () -> validator.validatePostalCode("India", "56010")); // 5 digits
        assertThrows(BadRequestException.class, () -> validator.validatePostalCode("India", "5601034")); // 7 digits
        assertThrows(BadRequestException.class, () -> validator.validatePostalCode("India", "ABCDEF"));
    }

    @Test
    @DisplayName("Postal Code: US 5-digit ZIP or ZIP+4 rules")
    public void testUsZipCode() {
        assertEquals("94105", validator.validatePostalCode("United States", "94105"));
        assertEquals("94105-1234", validator.validatePostalCode("USA", "94105-1234"));
        assertThrows(BadRequestException.class, () -> validator.validatePostalCode("US", "9410")); // 4 digits
        assertThrows(BadRequestException.class, () -> validator.validatePostalCode("US", "941051")); // 6 digits
        assertThrows(BadRequestException.class, () -> validator.validatePostalCode("US", "94105-123")); // invalid +4
    }

    @Test
    @DisplayName("Postal Code: UK, Canada, Europe, Australia, Singapore rules")
    public void testInternationalPostalCodes() {
        // UK
        assertEquals("EC2A 4NE", validator.validatePostalCode("United Kingdom", "EC2A 4NE"));
        assertEquals("W1A 1AA", validator.validatePostalCode("UK", "W1A 1AA"));
        assertThrows(BadRequestException.class, () -> validator.validatePostalCode("UK", "123456"));

        // Canada
        assertEquals("M5V 2T6", validator.validatePostalCode("Canada", "M5V 2T6"));
        assertEquals("K1A0B1", validator.validatePostalCode("CA", "K1A0B1"));
        assertThrows(BadRequestException.class, () -> validator.validatePostalCode("Canada", "123456"));

        // Germany / France / Spain / Italy (5 digits)
        assertEquals("10115", validator.validatePostalCode("Germany", "10115"));
        assertEquals("75008", validator.validatePostalCode("France", "75008"));
        assertThrows(BadRequestException.class, () -> validator.validatePostalCode("Germany", "1011"));

        // Australia (4 digits)
        assertEquals("2000", validator.validatePostalCode("Australia", "2000"));
        assertThrows(BadRequestException.class, () -> validator.validatePostalCode("Australia", "20001"));

        // Singapore (6 digits)
        assertEquals("018981", validator.validatePostalCode("Singapore", "018981"));

        // Japan (7 digits)
        assertEquals("100-0001", validator.validatePostalCode("Japan", "100-0001"));
    }

    @Test
    @DisplayName("Postal Code: Countries without mandatory postal codes permit null / optional")
    public void testNonMandatoryPostalCodeCountries() {
        assertNull(validator.validatePostalCode("United Arab Emirates", null));
        assertNull(validator.validatePostalCode("UAE", "   "));
        assertNull(validator.validatePostalCode("Dubai", null));
        assertNull(validator.validatePostalCode("Qatar", null));
        assertNull(validator.validatePostalCode("Hong Kong", null));
    }

    @Test
    @DisplayName("Postal Code: Generic fallback for other jurisdictions")
    public void testGenericPostalCodeFallback() {
        assertEquals("1000", validator.validatePostalCode("New Zealand", "1000"));
        assertEquals("AB-1234", validator.validatePostalCode("Norway", "AB-1234"));
        assertThrows(BadRequestException.class, () -> validator.validatePostalCode("Norway", "A")); // < 2 chars
        assertThrows(BadRequestException.class, () -> validator.validatePostalCode("Norway", "12345678901234567")); // > 16 chars
    }

    // =========================================================================
    // 5. PREMISES TYPE & ADDRESS TYPE
    // =========================================================================

    @Test
    @DisplayName("Premises Type: Validates recognized occupancy classifications")
    public void testPremisesType() {
        assertEquals("OWNED", validator.validatePremisesType("OWNED"));
        assertEquals("LEASED", validator.validatePremisesType("leased"));
        assertEquals("SHARED_WORKSPACE", validator.validatePremisesType("SHARED_WORKSPACE"));
        assertNull(validator.validatePremisesType(null));
        assertThrows(BadRequestException.class, () -> validator.validatePremisesType("INVALID_PREMISES"));
    }

    @Test
    @DisplayName("Address Type: Validates recognized address classifications")
    public void testAddressType() {
        assertEquals("REGISTERED_OFFICE", validator.validateAddressType("REGISTERED_OFFICE"));
        assertEquals("OPERATING_ADDRESS", validator.validateAddressType("operating_address"));
        assertEquals("HEADQUARTERS", validator.validateAddressType("headquarters"));
        assertNull(validator.validateAddressType(null));
        assertThrows(BadRequestException.class, () -> validator.validateAddressType("ILLEGAL_TYPE"));
    }

    // =========================================================================
    // 6. COMPLETE STAGE PAYLOAD & MASKING
    // =========================================================================

    @Test
    @DisplayName("Full Stage Validation: Accepts valid business address payload")
    public void testFullPayloadValidation() {
        Map<String, Object> data = new HashMap<>();
        data.put("addressLine1", "100 Innovation Way, Tech District");
        data.put("addressLine2", "Suite 500");
        data.put("city", "Bengaluru");
        data.put("state", "Karnataka");
        data.put("country", "India");
        data.put("postalCode", "560103");
        data.put("premisesType", "LEASED");
        data.put("addressType", "REGISTERED_OFFICE");

        assertDoesNotThrow(() -> validator.validateBusinessAddress(data));
        assertDoesNotThrow(() -> companyValidator.validateBusinessAddressStageData(data));
    }

    @Test
    @DisplayName("Full Stage Validation: Rejects missing mandatory fields")
    public void testFullPayloadMissingFields() {
        Map<String, Object> data = new HashMap<>();
        data.put("addressLine1", "100 Innovation Way");
        // city missing
        data.put("state", "Karnataka");
        data.put("country", "India");
        data.put("postalCode", "560103");

        assertThrows(BadRequestException.class, () -> validator.validateBusinessAddress(data));
    }

    @Test
    @DisplayName("Masking: Correctly masks sensitive address and postal code details")
    public void testMaskingUtilities() {
        assertEquals("100*** 400", validator.maskAddressLine("100 Innovation Way, Suite 400"));
        assertEquals("***", validator.maskAddressLine("Main St"));
        assertEquals("56***3", validator.maskPostalCode("560103"));
        assertEquals("94***5", validator.maskPostalCode("94105"));
        assertEquals("***", validator.maskPostalCode("94"));
    }
}
