package com.hyrrapp.modules.company.validation;

import com.hyrrapp.common.exception.BadRequestException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Validates authorized representative details (legal name, corporate designation,
 * official business email, legal authorization capacity, and contact phone).
 *
 * Enforces enterprise identity standards and ensures representative authority
 * is distinguished from ordinary HirrApp user membership.
 */
@Component
public class AuthorizedRepresentativeValidator {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    // Realistic legal name: letters (including accented/international), spaces, hyphens, periods, apostrophes
    private static final Pattern LEGAL_NAME_PATTERN = Pattern.compile(
            "^[\\p{L}\\s.'\\-]{2,100}$"
    );

    // Business contact phone: optional +, digits, spaces, hyphens, parentheses, 7 to 20 chars
    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "^\\+?[0-9\\s\\-()]{7,20}$"
    );

    // Corporate designation / title pattern
    private static final Pattern DESIGNATION_PATTERN = Pattern.compile(
            "^[a-zA-Z0-9\\s&/\\-,.]{2,100}$"
    );

    // Recognized legal capacities and bases of corporate representation
    private static final Set<String> ALLOWED_AUTHORIZATION_TYPES = Set.of(
            "DIRECTOR",
            "MANAGING_DIRECTOR",
            "PARTNER",
            "DESIGNATED_PARTNER",
            "PARTNERSHIP_DEED",
            "SOLE_PROPRIETOR",
            "FOUNDER_OWNER",
            "AUTHORIZED_SIGNATORY",
            "BOARD_RESOLUTION",
            "POWER_OF_ATTORNEY",
            "LETTER_OF_AUTHORIZATION",
            "AUTHORIZATION_LETTER",
            "COMPANY_SECRETARY",
            "LEGAL_COUNSEL",
            "OTHER"
    );

    /**
     * Normalizes text by trimming whitespace.
     */
    public String normalize(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    /**
     * Validates full payload for AUTHORIZED_REPRESENTATIVE verification stage.
     */
    public void validateRepresentative(Map<String, Object> data) {
        if (data == null || data.isEmpty()) {
            throw new BadRequestException("Authorized representative information is required before submitting stage: AUTHORIZED_REPRESENTATIVE");
        }

        String name = data.get("representativeName") != null ? String.valueOf(data.get("representativeName")).trim() : null;
        String designation = data.get("designation") != null ? String.valueOf(data.get("designation")).trim() : null;
        String email = data.get("officialEmail") != null ? String.valueOf(data.get("officialEmail")).trim() : null;
        String authType = data.get("authorizationType") != null ? String.valueOf(data.get("authorizationType")).trim() : null;

        validateRepresentativeName(name);
        validateDesignation(designation);
        validateOfficialEmail(email);
        validateAuthorizationType(authType);

        // Optional contact phone
        if (data.containsKey("contactNumber") || data.containsKey("contactPhone") || data.containsKey("phone")) {
            Object phoneObj = data.get("contactNumber");
            if (phoneObj == null) phoneObj = data.get("contactPhone");
            if (phoneObj == null) phoneObj = data.get("phone");
            if (phoneObj != null && StringUtils.hasText(String.valueOf(phoneObj))) {
                validateContactPhone(String.valueOf(phoneObj).trim());
            }
        }
    }

    public String validateRepresentativeName(String name) {
        if (!StringUtils.hasText(name)) {
            throw new BadRequestException("Representative legal name cannot be empty.");
        }
        String clean = name.trim();
        if (clean.length() < 2 || clean.length() > 100) {
            throw new BadRequestException("Representative legal name must be between 2 and 100 characters.");
        }
        if (!LEGAL_NAME_PATTERN.matcher(clean).matches()) {
            throw new BadRequestException("Representative legal name contains invalid characters. Only letters, spaces, hyphens, periods, and apostrophes are allowed.");
        }
        return clean;
    }

    public String validateOfficialEmail(String email) {
        if (!StringUtils.hasText(email)) {
            throw new BadRequestException("Representative official business email cannot be empty.");
        }
        String clean = email.trim();
        if (!EMAIL_PATTERN.matcher(clean).matches()) {
            throw new BadRequestException("Invalid representative email address format: '" + clean + "'.");
        }
        return clean.toLowerCase(Locale.ROOT);
    }

    public String validateDesignation(String designation) {
        if (!StringUtils.hasText(designation)) {
            throw new BadRequestException("Representative corporate designation / title cannot be empty.");
        }
        String clean = designation.trim();
        if (clean.length() < 2 || clean.length() > 100) {
            throw new BadRequestException("Representative designation must be between 2 and 100 characters.");
        }
        if (!DESIGNATION_PATTERN.matcher(clean).matches()) {
            throw new BadRequestException("Representative designation contains invalid characters.");
        }
        return clean;
    }

    public String validateAuthorizationType(String authType) {
        if (!StringUtils.hasText(authType)) {
            throw new BadRequestException("Legal capacity / authorization basis cannot be empty.");
        }
        String normalized = authType.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
        if (!ALLOWED_AUTHORIZATION_TYPES.contains(normalized)) {
            throw new BadRequestException("Invalid authorization type '" + authType + "'. Supported capacities include: "
                    + "DIRECTOR, MANAGING_DIRECTOR, PARTNER, DESIGNATED_PARTNER, SOLE_PROPRIETOR, "
                    + "AUTHORIZED_SIGNATORY, BOARD_RESOLUTION, POWER_OF_ATTORNEY, LETTER_OF_AUTHORIZATION, OTHER.");
        }
        return normalized;
    }

    public String validateContactPhone(String phone) {
        if (!StringUtils.hasText(phone)) {
            return null;
        }
        String clean = phone.trim();
        if (!PHONE_PATTERN.matcher(clean).matches()) {
            throw new BadRequestException("Invalid contact phone number format. Expected 7 to 20 digits with optional country code (e.g., +1-555-0199 or +91 9876543210).");
        }
        return clean;
    }

    /**
     * Masks an email address for safe display (e.g. j***e@domain.com)
     */
    public String maskEmail(String email) {
        if (!StringUtils.hasText(email) || !email.contains("@")) {
            return "****";
        }
        int atIndex = email.indexOf('@');
        String name = email.substring(0, atIndex);
        String domain = email.substring(atIndex);
        if (name.length() <= 2) {
            return name.charAt(0) + "***" + domain;
        }
        return name.charAt(0) + "***" + name.charAt(name.length() - 1) + domain;
    }

    /**
     * Masks a phone number for privacy (e.g. +91*****3210)
     */
    public String maskPhone(String phone) {
        if (!StringUtils.hasText(phone) || phone.length() < 4) {
            return "****";
        }
        String clean = phone.trim();
        if (clean.length() <= 6) {
            return "****" + clean.substring(clean.length() - 2);
        }
        return clean.substring(0, 3) + "****" + clean.substring(clean.length() - 4);
    }

    /**
     * Masks representative full name for audit or unauthorized logs (e.g. Jane D**).
     */
    public String maskName(String name) {
        if (!StringUtils.hasText(name)) {
            return "****";
        }
        String clean = name.trim();
        String[] parts = clean.split("\\s+");
        if (parts.length == 1) {
            if (parts[0].length() <= 2) return parts[0];
            return parts[0].charAt(0) + "***" + parts[0].charAt(parts[0].length() - 1);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append(" ");
            if (i == 0) {
                sb.append(parts[i]);
            } else {
                sb.append(parts[i].charAt(0)).append("**");
            }
        }
        return sb.toString();
    }
}
