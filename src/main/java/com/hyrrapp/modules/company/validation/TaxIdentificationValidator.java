package com.hyrrapp.modules.company.validation;

import com.hyrrapp.common.exception.BadRequestException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Validates tax identification numbers (PAN, GSTIN, US EIN, and international tax IDs)
 * according to jurisdiction-specific standards, structural format constraints,
 * embedded relationships, and Luhn Mod-36 checksum verification.
 *
 * NOTE: Structural and checksum validation confirms that an identifier conforms to statutory syntax.
 * It does NOT prove that the registration is officially active, genuine, or currently registered
 * with tax authorities without an external authoritative verification provider.
 */
@Component
public class TaxIdentificationValidator {

    private static final String BASE36_CHARS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";

    // Indian PAN: 5 uppercase letters (4th is entity type), 4 digits, 1 uppercase letter
    private static final Pattern PAN_PATTERN = Pattern.compile("^[A-Z]{3}[CPHFATBLJG][A-Z][0-9]{4}[A-Z]$");
    private static final Pattern GENERAL_PAN_PATTERN = Pattern.compile("^[A-Z]{5}[0-9]{4}[A-Z]$");

    // Indian GSTIN: 2 digits state code, 10 chars PAN, 1 entity code, 'Z', 1 check digit
    private static final Pattern GSTIN_PATTERN = Pattern.compile("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$");

    // US EIN: 2 digits, hyphen, 7 digits
    private static final Pattern US_EIN_PATTERN = Pattern.compile("^\\d{2}-\\d{7}$");

    // Valid 2-digit Indian State and Union Territory codes under GST
    private static final Set<String> VALID_INDIAN_STATE_CODES = Set.of(
            "01", "02", "03", "04", "05", "06", "07", "08", "09", "10",
            "11", "12", "13", "14", "15", "16", "17", "18", "19", "20",
            "21", "22", "23", "24", "25", "26", "27", "28", "29", "30",
            "31", "32", "33", "34", "35", "36", "37", "38", "97", "99"
    );

    /**
     * Normalizes a tax identifier by trimming permitted whitespace and converting to uppercase.
     */
    public String normalize(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }

    /**
     * Validates an Indian Permanent Account Number (PAN).
     * Format: 5 letters, 4 numbers, 1 letter. 4th letter is the entity status:
     * C - Company, P - Person/Individual, H - HUF, F - Firm/LLP, A - AOP,
     * T - Trust, B - BOI, L - Local Authority, J - Artificial Juridical Person, G - Government.
     */
    public String validatePan(String rawPan) {
        String pan = normalize(rawPan);
        if (!StringUtils.hasText(pan)) {
            throw new BadRequestException("Permanent Account Number (PAN) cannot be empty.");
        }
        if (pan.length() != 10) {
            throw new BadRequestException("Indian PAN must be exactly 10 characters long.");
        }
        if (!GENERAL_PAN_PATTERN.matcher(pan).matches()) {
            throw new BadRequestException("Invalid PAN format. Expected format: 5 letters, 4 numbers, 1 letter (e.g., ABCDE1234F).");
        }
        char entityType = pan.charAt(3);
        if ("CPHFATBLJG".indexOf(entityType) < 0) {
            throw new BadRequestException("Invalid PAN entity type character '" + entityType + "'. Must represent a valid corporate, firm, or legal entity type.");
        }
        return pan;
    }

    public boolean isValidPan(String rawPan) {
        String pan = normalize(rawPan);
        return pan != null && PAN_PATTERN.matcher(pan).matches();
    }

    /**
     * Validates an Indian Goods and Services Tax Identification Number (GSTIN).
     * Enforces:
     * 1. 15-character length
     * 2. Structural regular expression: 2-digit state code + 10-char PAN + 1 entity num + 'Z' + 1 check character
     * 3. Valid Indian state/UT jurisdiction code (01-38, 97, 99)
     * 4. Structural validity of the embedded PAN
     * 5. Optional Luhn Mod-36 checksum verification
     */
    public String validateGstin(String rawGstin, boolean enforceChecksum) {
        String gstin = normalize(rawGstin);
        if (!StringUtils.hasText(gstin)) {
            throw new BadRequestException("GSTIN cannot be empty.");
        }
        if (gstin.length() != 15) {
            throw new BadRequestException("Indian GSTIN must be exactly 15 characters long.");
        }
        if (!GSTIN_PATTERN.matcher(gstin).matches()) {
            throw new BadRequestException("Invalid GSTIN structure. Expected format: 2-digit state code + 10-char PAN + entity code + 'Z' + check digit (e.g., 27AASCS2460H1Z0).");
        }

        String stateCode = gstin.substring(0, 2);
        if (!VALID_INDIAN_STATE_CODES.contains(stateCode)) {
            throw new BadRequestException("Invalid GSTIN state code: '" + stateCode + "'. Must be a recognized Indian State or Union Territory code.");
        }

        String embeddedPan = gstin.substring(2, 12);
        if (!GENERAL_PAN_PATTERN.matcher(embeddedPan).matches()) {
            throw new BadRequestException("Invalid embedded PAN format in GSTIN: '" + embeddedPan + "'.");
        }

        if (enforceChecksum) {
            char expectedChecksum = calculateGstinChecksum(gstin.substring(0, 14));
            char actualChecksum = gstin.charAt(14);
            if (expectedChecksum != actualChecksum) {
                throw new BadRequestException("GSTIN failed Mod-36 checksum verification. Expected check character: " + expectedChecksum);
            }
        }

        return gstin;
    }

    public boolean isValidGstinFormat(String rawGstin) {
        String gstin = normalize(rawGstin);
        if (gstin == null || gstin.length() != 15) return false;
        if (!GSTIN_PATTERN.matcher(gstin).matches()) return false;
        String stateCode = gstin.substring(0, 2);
        return VALID_INDIAN_STATE_CODES.contains(stateCode);
    }

    public boolean isValidGstinChecksum(String rawGstin) {
        if (!isValidGstinFormat(rawGstin)) return false;
        String gstin = normalize(rawGstin);
        try {
            char expected = calculateGstinChecksum(gstin.substring(0, 14));
            return expected == gstin.charAt(14);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Calculates the 15th Mod-36 checksum character for the first 14 characters of a GSTIN.
     * Uses the statutory ISO/IEC 7064 Mod 36, 36 (Luhn Mod-36) algorithm.
     */
    public char calculateGstinChecksum(String gstin14) {
        if (gstin14 == null || gstin14.length() != 14) {
            throw new IllegalArgumentException("GSTIN base string for checksum calculation must be exactly 14 characters long.");
        }

        int mod = 36;
        int factor = 1;
        int total = 0;

        for (int i = 0; i < 14; i++) {
            char ch = gstin14.charAt(i);
            int digit = BASE36_CHARS.indexOf(ch);
            if (digit < 0) {
                throw new IllegalArgumentException("Invalid character in GSTIN: '" + ch + "'");
            }

            int product = factor * digit;
            int hash = (product / mod) + (product % mod);
            total += hash;

            factor = (factor == 1) ? 2 : 1;
        }

        int remainder = total % mod;
        int checkCodePoint = (mod - remainder) % mod;
        return BASE36_CHARS.charAt(checkCodePoint);
    }

    /**
     * Verifies that the embedded PAN in a GSTIN matches the declared corporate PAN.
     */
    public void validatePanAndGstinMatch(String rawPan, String rawGstin) {
        String pan = normalize(rawPan);
        String gstin = normalize(rawGstin);

        if (StringUtils.hasText(pan) && StringUtils.hasText(gstin) && gstin.length() >= 12) {
            String embeddedPan = gstin.substring(2, 12);
            if (!embeddedPan.equalsIgnoreCase(pan)) {
                throw new BadRequestException("The embedded PAN in GSTIN (" + maskPan(embeddedPan)
                        + ") does not match the provided corporate PAN (" + maskPan(pan) + ").");
            }
        }
    }

    /**
     * Validates a US Federal Employer Identification Number (EIN).
     */
    public String validateUsEin(String rawEin) {
        String ein = normalize(rawEin);
        if (!StringUtils.hasText(ein)) {
            throw new BadRequestException("US Employer Identification Number (EIN) cannot be empty.");
        }
        if (!US_EIN_PATTERN.matcher(ein).matches()) {
            throw new BadRequestException("Invalid US EIN format. Expected format: XX-XXXXXXX (9 digits with hyphen).");
        }
        return ein;
    }

    /**
     * General tax ID validation by jurisdiction country.
     */
    public String validateTaxIdByJurisdiction(String country, String rawTaxId) {
        String taxId = normalize(rawTaxId);
        if (!StringUtils.hasText(taxId)) {
            throw new BadRequestException("Tax identifier cannot be empty.");
        }

        String normCountry = normalize(country);
        if ("INDIA".equals(normCountry) || "IN".equals(normCountry)) {
            // Can be either PAN (10 chars) or GSTIN (15 chars)
            if (taxId.length() == 10) {
                return validatePan(taxId);
            } else if (taxId.length() == 15) {
                return validateGstin(taxId, false);
            } else {
                throw new BadRequestException("Indian tax identifier must be a valid 10-character PAN or 15-character GSTIN.");
            }
        } else if ("USA".equals(normCountry) || "UNITED STATES".equals(normCountry) || "US".equals(normCountry)) {
            return validateUsEin(taxId);
        } else {
            // General international tax identification syntax
            if (taxId.length() < 3 || taxId.length() > 35) {
                throw new BadRequestException("Tax identifier must be between 3 and 35 characters.");
            }
            if (!taxId.matches("^[A-Z0-9/-]{3,35}$")) {
                throw new BadRequestException("Tax identifier contains invalid characters.");
            }
            return taxId;
        }
    }

    /**
     * Masks sensitive tax identifiers to prevent accidental leakage in audit logs or public APIs.
     */
    public String maskTaxIdentifier(String taxId) {
        String norm = normalize(taxId);
        if (norm == null) return null;
        // US EIN: XX-XXXXXXX — detect by hyphen pattern before length-based routing
        if (US_EIN_PATTERN.matcher(norm).matches()) {
            // Return first 2 digits + **** + last 2 digits (stripping hyphen from display)
            String digitsOnly = norm.replace("-", "");
            return digitsOnly.substring(0, 2) + "****" + digitsOnly.substring(digitsOnly.length() - 2);
        }
        if (norm.length() == 10) {
            return maskPan(norm);
        }
        if (norm.length() == 15) {
            return maskGstin(norm);
        }
        if (norm.length() <= 4) {
            return "****";
        }
        return norm.substring(0, 2) + "****" + norm.substring(norm.length() - 2);
    }

    public String maskPan(String pan) {
        String norm = normalize(pan);
        if (norm == null || norm.length() != 10) return "****";
        return norm.substring(0, 5) + "****" + norm.substring(9);
    }

    public String maskGstin(String gstin) {
        String norm = normalize(gstin);
        if (norm == null || norm.length() != 15) return "****";
        return norm.substring(0, 2) + norm.substring(2, 7) + "****" + norm.charAt(11) + "*Z*";
    }
}
