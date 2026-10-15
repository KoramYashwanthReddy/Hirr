package com.hyrrapp.modules.company.validation;

import com.hyrrapp.common.exception.BadRequestException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Validates declared business address information (street address, city, state/region,
 * country, postal code, premises type, and occupancy basis).
 *
 * Implements country-specific postal code validation rules, Unicode locality support,
 * control character rejection, safe whitespace normalization, and sensitive address masking.
 */
@Component
public class BusinessAddressValidator {

    // Unicode locality / city / state: allows international characters, spaces, hyphens, periods, apostrophes
    private static final Pattern LOCALITY_PATTERN = Pattern.compile(
            "^[\\p{L}0-9\\s.'\\-/,#]{2,100}$"
    );

    // Country name or ISO code: Unicode letters, spaces, hyphens, periods
    private static final Pattern COUNTRY_PATTERN = Pattern.compile(
            "^[\\p{L}\\s.'\\-]{2,100}$"
    );

    // Postal code patterns by jurisdiction
    private static final Pattern INDIA_PIN_PATTERN = Pattern.compile("^[1-9][0-9]{2}\\s?[0-9]{3}$");
    private static final Pattern US_ZIP_PATTERN = Pattern.compile("^\\d{5}(-\\d{4})?$");
    private static final Pattern UK_POSTCODE_PATTERN = Pattern.compile("^[A-Z]{1,2}[0-9][A-Z0-9]?\\s?[0-9][A-Z]{2}$", Pattern.CASE_INSENSITIVE);
    private static final Pattern CANADA_POSTAL_PATTERN = Pattern.compile("^[A-Z]\\d[A-Z]\\s?\\d[A-Z]\\d$", Pattern.CASE_INSENSITIVE);
    private static final Pattern FIVE_DIGIT_POSTAL_PATTERN = Pattern.compile("^\\d{5}$"); // Germany, France, Spain, Italy
    private static final Pattern FOUR_DIGIT_POSTAL_PATTERN = Pattern.compile("^\\d{4}$"); // Australia, Austria, Switzerland, South Africa
    private static final Pattern SIX_DIGIT_POSTAL_PATTERN = Pattern.compile("^\\d{6}$"); // Singapore, Russia, China
    private static final Pattern JAPAN_POSTAL_PATTERN = Pattern.compile("^\\d{3}-?\\d{4}$");
    private static final Pattern GENERIC_POSTAL_PATTERN = Pattern.compile("^[A-Za-z0-9\\s\\-]{2,16}$");

    // Countries known to not mandate postal codes for postal delivery
    private static final Set<String> COUNTRIES_WITHOUT_MANDATORY_POSTAL = Set.of(
            "UAE", "UNITED ARAB EMIRATES", "DUBAI",
            "QATAR", "HONG KONG", "IRELAND",
            "PANAMA", "BAHAMAS", "FIJI", "ANTIGUA AND BARBUDA"
    );

    // Supported business premises / occupancy categories
    public static final Set<String> ALLOWED_PREMISES_TYPES = Set.of(
            "OWNED",
            "LEASED",
            "RENTED",
            "SHARED_WORKSPACE",
            "REGISTERED_OFFICE",
            "HEADQUARTERS",
            "BRANCH_OFFICE",
            "VIRTUAL_OFFICE",
            "COMMERCIAL_COMPLEX",
            "OTHER"
    );

    // Supported address classifications
    public static final Set<String> ALLOWED_ADDRESS_TYPES = Set.of(
            "REGISTERED_OFFICE",
            "OPERATING_ADDRESS",
            "HEADQUARTERS",
            "PRINCIPAL_PLACE_OF_BUSINESS",
            "BRANCH",
            "WAREHOUSE",
            "OTHER"
    );

    /**
     * Normalizes text by collapsing consecutive whitespace and trimming.
     */
    public String normalize(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim().replaceAll("\\s+", " ");
    }

    /**
     * Detects illegal control characters (ASCII 0-31 or 127).
     */
    public boolean containsControlCharacters(String text) {
        if (text == null) return false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c < 32 && c != '\t' && c != '\n' && c != '\r') || c == 127) {
                return true;
            }
        }
        return false;
    }

    /**
     * Validates full stage payload for BUSINESS_ADDRESS verification stage.
     */
    public void validateBusinessAddress(Map<String, Object> data) {
        if (data == null || data.isEmpty()) {
            throw new BadRequestException("Business address details are required before submitting stage: BUSINESS_ADDRESS");
        }

        String line1 = data.get("addressLine1") != null ? String.valueOf(data.get("addressLine1")) : null;
        String line2 = data.get("addressLine2") != null ? String.valueOf(data.get("addressLine2")) : null;
        String city = data.get("city") != null ? String.valueOf(data.get("city")) : null;
        String state = data.get("state") != null ? String.valueOf(data.get("state")) : null;
        String country = data.get("country") != null ? String.valueOf(data.get("country")) : null;
        String postalCode = data.get("postalCode") != null ? String.valueOf(data.get("postalCode")) : null;
        String premisesType = data.get("premisesType") != null ? String.valueOf(data.get("premisesType")) : null;
        String addressType = data.get("addressType") != null ? String.valueOf(data.get("addressType")) : null;

        validateAddressLine1(line1);
        if (StringUtils.hasText(line2)) {
            validateAddressLine2(line2);
        }
        validateCity(city);
        validateState(state);
        validateCountry(country);
        validatePostalCode(country, postalCode);

        if (StringUtils.hasText(premisesType)) {
            validatePremisesType(premisesType);
        }
        if (StringUtils.hasText(addressType)) {
            validateAddressType(addressType);
        }
    }

    public String validateAddressLine1(String addressLine1) {
        if (!StringUtils.hasText(addressLine1)) {
            throw new BadRequestException("Address Line 1 is required");
        }
        if (containsControlCharacters(addressLine1)) {
            throw new BadRequestException("Address Line 1 contains invalid control characters");
        }
        String normalized = normalize(addressLine1);
        if (normalized.length() < 3 || normalized.length() > 200) {
            throw new BadRequestException("Address Line 1 must be between 3 and 200 characters");
        }
        return normalized;
    }

    public String validateAddressLine2(String addressLine2) {
        if (!StringUtils.hasText(addressLine2)) {
            return null;
        }
        if (containsControlCharacters(addressLine2)) {
            throw new BadRequestException("Address Line 2 contains invalid control characters");
        }
        String normalized = normalize(addressLine2);
        if (normalized.length() > 200) {
            throw new BadRequestException("Address Line 2 must not exceed 200 characters");
        }
        return normalized;
    }

    public String validateCity(String city) {
        if (!StringUtils.hasText(city)) {
            throw new BadRequestException("City or locality is required");
        }
        if (containsControlCharacters(city)) {
            throw new BadRequestException("City contains invalid control characters");
        }
        String normalized = normalize(city);
        if (normalized.length() < 2 || normalized.length() > 100) {
            throw new BadRequestException("City must be between 2 and 100 characters");
        }
        if (!LOCALITY_PATTERN.matcher(normalized).matches()) {
            throw new BadRequestException("City contains invalid characters: " + normalized);
        }
        return normalized;
    }

    public String validateState(String state) {
        if (!StringUtils.hasText(state)) {
            throw new BadRequestException("State, province, or region is required");
        }
        if (containsControlCharacters(state)) {
            throw new BadRequestException("State contains invalid control characters");
        }
        String normalized = normalize(state);
        if (normalized.length() < 2 || normalized.length() > 100) {
            throw new BadRequestException("State must be between 2 and 100 characters");
        }
        if (!LOCALITY_PATTERN.matcher(normalized).matches()) {
            throw new BadRequestException("State contains invalid characters: " + normalized);
        }
        return normalized;
    }

    public String validateCountry(String country) {
        if (!StringUtils.hasText(country)) {
            throw new BadRequestException("Country is required");
        }
        if (containsControlCharacters(country)) {
            throw new BadRequestException("Country contains invalid control characters");
        }
        String normalized = normalize(country);
        if (normalized.length() < 2 || normalized.length() > 100) {
            throw new BadRequestException("Country must be between 2 and 100 characters");
        }
        if (!COUNTRY_PATTERN.matcher(normalized).matches()) {
            throw new BadRequestException("Country contains invalid characters: " + normalized);
        }
        return normalized;
    }

    public String validatePostalCode(String country, String postalCode) {
        String cleanCountry = country != null ? country.trim().toUpperCase(Locale.ROOT) : "";
        boolean isPostalOptionalCountry = COUNTRIES_WITHOUT_MANDATORY_POSTAL.contains(cleanCountry);

        if (!StringUtils.hasText(postalCode)) {
            if (isPostalOptionalCountry) {
                return null;
            }
            throw new BadRequestException("Postal or ZIP code is required for " + (StringUtils.hasText(country) ? country : "the declared country"));
        }

        if (containsControlCharacters(postalCode)) {
            throw new BadRequestException("Postal code contains invalid control characters");
        }

        String normalized = normalize(postalCode).toUpperCase(Locale.ROOT);

        // Country-specific validation rules
        if (cleanCountry.equals("INDIA") || cleanCountry.equals("IN")) {
            if (!INDIA_PIN_PATTERN.matcher(normalized).matches()) {
                throw new BadRequestException("Invalid Indian PIN code format: " + postalCode + ". Must be a 6-digit postal code (e.g., 560103).");
            }
        } else if (cleanCountry.equals("UNITED STATES") || cleanCountry.equals("USA") || cleanCountry.equals("US")) {
            if (!US_ZIP_PATTERN.matcher(normalized).matches()) {
                throw new BadRequestException("Invalid US ZIP code format: " + postalCode + ". Must be 5 digits or ZIP+4 (e.g., 94105 or 94105-1234).");
            }
        } else if (cleanCountry.equals("UNITED KINGDOM") || cleanCountry.equals("UK") || cleanCountry.equals("GB") || cleanCountry.equals("GREAT BRITAIN")) {
            if (!UK_POSTCODE_PATTERN.matcher(normalized).matches()) {
                throw new BadRequestException("Invalid UK postal code format: " + postalCode + " (e.g., EC2A 4NE).");
            }
        } else if (cleanCountry.equals("CANADA") || cleanCountry.equals("CA")) {
            if (!CANADA_POSTAL_PATTERN.matcher(normalized).matches()) {
                throw new BadRequestException("Invalid Canadian postal code format: " + postalCode + " (e.g., M5V 2T6).");
            }
        } else if (cleanCountry.equals("GERMANY") || cleanCountry.equals("DE")
                || cleanCountry.equals("FRANCE") || cleanCountry.equals("FR")
                || cleanCountry.equals("ITALY") || cleanCountry.equals("IT")
                || cleanCountry.equals("SPAIN") || cleanCountry.equals("ES")) {
            if (!FIVE_DIGIT_POSTAL_PATTERN.matcher(normalized).matches()) {
                throw new BadRequestException("Postal code for " + country + " must be a 5-digit code (e.g., 10115).");
            }
        } else if (cleanCountry.equals("AUSTRALIA") || cleanCountry.equals("AU")) {
            if (!FOUR_DIGIT_POSTAL_PATTERN.matcher(normalized).matches()) {
                throw new BadRequestException("Postal code for Australia must be a 4-digit code (e.g., 2000).");
            }
        } else if (cleanCountry.equals("SINGAPORE") || cleanCountry.equals("SG")) {
            if (!SIX_DIGIT_POSTAL_PATTERN.matcher(normalized).matches()) {
                throw new BadRequestException("Postal code for Singapore must be a 6-digit code (e.g., 018981).");
            }
        } else if (cleanCountry.equals("JAPAN") || cleanCountry.equals("JP")) {
            if (!JAPAN_POSTAL_PATTERN.matcher(normalized).matches()) {
                throw new BadRequestException("Postal code for Japan must be a 7-digit code (e.g., 100-0001).");
            }
        } else {
            // General postal code check for remaining jurisdictions
            if (!GENERIC_POSTAL_PATTERN.matcher(normalized).matches()) {
                throw new BadRequestException("Postal code format is invalid: " + postalCode + ". Must be between 2 and 16 alphanumeric characters.");
            }
        }

        return normalized;
    }

    public String validatePremisesType(String premisesType) {
        if (!StringUtils.hasText(premisesType)) {
            return null;
        }
        String clean = premisesType.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_PREMISES_TYPES.contains(clean)) {
            throw new BadRequestException("Unsupported premises type: " + premisesType +
                    ". Allowed types: " + String.join(", ", ALLOWED_PREMISES_TYPES));
        }
        return clean;
    }

    public String validateAddressType(String addressType) {
        if (!StringUtils.hasText(addressType)) {
            return null;
        }
        String clean = addressType.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_ADDRESS_TYPES.contains(clean)) {
            throw new BadRequestException("Unsupported address type: " + addressType +
                    ". Allowed types: " + String.join(", ", ALLOWED_ADDRESS_TYPES));
        }
        return clean;
    }

    /**
     * Masks address line for sensitive audit or public logging purposes.
     * Keeps first 3 and last 4 characters visible, masks middle.
     */
    public String maskAddressLine(String line) {
        if (line == null || line.isBlank()) return "***";
        String trimmed = line.trim();
        if (trimmed.length() <= 8) return "***";
        return trimmed.substring(0, 3) + "***" + trimmed.substring(trimmed.length() - 4);
    }

    /**
     * Masks postal code for sensitive audit or public logging purposes.
     */
    public String maskPostalCode(String postal) {
        if (postal == null || postal.isBlank()) return "***";
        String trimmed = postal.trim();
        if (trimmed.length() <= 3) return "***";
        return trimmed.substring(0, 2) + "***" + trimmed.substring(trimmed.length() - 1);
    }
}
