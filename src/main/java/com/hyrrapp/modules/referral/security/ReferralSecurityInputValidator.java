package com.hyrrapp.modules.referral.security;

import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Enterprise Input Sanitization, Boundary Validation & Query Safety Validator (Module 91).
 * Enforces structural constraints, pagination bounds, date-range bounds, sort-property whitelisting,
 * and numeric positivity across referral and Hirr Credits APIs.
 */
@Slf4j
@Component
public class ReferralSecurityInputValidator {

    public static final int DEFAULT_MAX_PAGE_SIZE = 100;
    public static final int DEFAULT_MAX_DATE_RANGE_DAYS = 730; // 2 years
    private static final Pattern IDEMPOTENCY_KEY_PATTERN = Pattern.compile("^[a-zA-Z0-9_\\-\\.:]{1,128}$");

    /**
     * Sanitizes and bounds a Spring Data Pageable instance.
     * Prevents unbounded page sizes, negative offsets, and unwhitelisted sort properties.
     */
    public Pageable validateAndSanitizePageable(Pageable pageable, Set<String> allowedSortProperties, int maxPageSize) {
        if (pageable == null || pageable.isUnpaged()) {
            return PageRequest.of(0, Math.min(20, maxPageSize));
        }

        int page = Math.max(0, pageable.getPageNumber());
        int size = Math.max(1, Math.min(pageable.getPageSize(), maxPageSize));

        if (!pageable.getSort().isSorted()) {
            return PageRequest.of(page, size);
        }

        List<Sort.Order> safeOrders = new ArrayList<>();
        for (Sort.Order order : pageable.getSort()) {
            String property = order.getProperty();
            if (property == null || property.isBlank()) {
                continue;
            }

            // Strip potential punctuation/path traversal
            String cleanProperty = property.trim();

            if (allowedSortProperties != null && !allowedSortProperties.isEmpty()) {
                if (!allowedSortProperties.contains(cleanProperty)) {
                    log.warn("Rejected unwhitelisted sort property '{}' in referral query", cleanProperty);
                    throw new ReferralValidationException(
                            "ERR_INVALID_SORT_PROPERTY",
                            "Invalid sort property '" + cleanProperty + "'. Allowed sort properties: " + allowedSortProperties
                    );
                }
            } else {
                // If no explicit whitelist, ensure safe alphanumeric property name (no dots, semicolons, brackets)
                if (!cleanProperty.matches("^[a-zA-Z0-9_]+$")) {
                    log.warn("Rejected illegal sort property format '{}' in referral query", cleanProperty);
                    throw new ReferralValidationException(
                            "ERR_MALFORMED_SORT_PROPERTY",
                            "Invalid sort property format: " + cleanProperty
                    );
                }
            }

            safeOrders.add(order.isAscending() ? Sort.Order.asc(cleanProperty) : Sort.Order.desc(cleanProperty));
        }

        Sort safeSort = safeOrders.isEmpty() ? Sort.unsorted() : Sort.by(safeOrders);
        return PageRequest.of(page, size, safeSort);
    }

    public Pageable validateAndSanitizePageable(Pageable pageable, Set<String> allowedSortProperties) {
        return validateAndSanitizePageable(pageable, allowedSortProperties, DEFAULT_MAX_PAGE_SIZE);
    }

    /**
     * Validates date window integrity.
     */
    public void validateDateRange(LocalDateTime fromDate, LocalDateTime toDate, int maxDays) {
        if (fromDate != null && toDate != null) {
            if (fromDate.isAfter(toDate)) {
                throw new ReferralValidationException(
                        "ERR_INVALID_DATE_RANGE",
                        "Start date (fromDate: " + fromDate + ") must not be after end date (toDate: " + toDate + ")"
                );
            }

            long daysBetween = ChronoUnit.DAYS.between(fromDate, toDate);
            if (maxDays > 0 && daysBetween > maxDays) {
                throw new ReferralValidationException(
                        "ERR_DATE_RANGE_EXCEEDED",
                        "Query date window (" + daysBetween + " days) exceeds maximum allowable limit of " + maxDays + " days"
                );
            }
        }
    }

    public void validateDateRange(LocalDateTime fromDate, LocalDateTime toDate) {
        validateDateRange(fromDate, toDate, DEFAULT_MAX_DATE_RANGE_DAYS);
    }

    /**
     * Enforces non-negative numeric constraints on credit and financial inputs.
     */
    public void validateNonNegative(Number value, String fieldName) {
        if (value == null) return;
        if (value instanceof BigDecimal bd && bd.compareTo(BigDecimal.ZERO) < 0) {
            throw new ReferralValidationException("ERR_NEGATIVE_VALUE", fieldName + " must not be negative: " + value);
        } else if (value.doubleValue() < 0) {
            throw new ReferralValidationException("ERR_NEGATIVE_VALUE", fieldName + " must not be negative: " + value);
        }
    }

    /**
     * Enforces strictly positive numeric constraints on credit values.
     */
    public void validatePositive(Number value, String fieldName) {
        if (value == null) {
            throw new ReferralValidationException("ERR_MISSING_VALUE", fieldName + " is required and must be positive");
        }
        if (value instanceof BigDecimal bd && bd.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReferralValidationException("ERR_NON_POSITIVE_VALUE", fieldName + " must be strictly positive: " + value);
        } else if (value.doubleValue() <= 0) {
            throw new ReferralValidationException("ERR_NON_POSITIVE_VALUE", fieldName + " must be strictly positive: " + value);
        }
    }

    /**
     * Validates idempotency key format to prevent header injection or unbounded persistence.
     */
    public void validateIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return; // Idempotency key is optional unless enforced on specific endpoints
        }
        if (!IDEMPOTENCY_KEY_PATTERN.matcher(idempotencyKey.trim()).matches()) {
            throw new ReferralValidationException(
                    "ERR_INVALID_IDEMPOTENCY_KEY",
                    "Idempotency key format is invalid. Must be 1-128 alphanumeric characters, dashes, dots, or underscores."
            );
        }
    }

    /**
     * Sanitizes search and filter query text.
     */
    public String sanitizeSearchQuery(String query, int maxLength) {
        if (query == null || query.isBlank()) {
            return null;
        }
        String clean = query.trim().replaceAll("[\\p{Cntrl}]", "");
        if (clean.length() > maxLength) {
            clean = clean.substring(0, maxLength);
        }
        return clean.isBlank() ? null : clean;
    }
}

