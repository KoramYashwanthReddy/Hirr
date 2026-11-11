package com.hyrrapp.modules.referral.security;

import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 91: Referral Security Input Validator Tests")
class ReferralSecurityInputValidatorTest {

    private ReferralSecurityInputValidator validator;

    @BeforeEach
    void setUp() {
        validator = new ReferralSecurityInputValidator();
    }

    @Test
    @DisplayName("Whitelisted sort property is safely accepted and preserved")
    void testValidatePageable_AllowedSortProperty_Accepted() {
        Set<String> allowed = Set.of("id", "createdAt", "transactionAmount");
        Pageable raw = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "createdAt"));

        Pageable sanitized = validator.validateAndSanitizePageable(raw, allowed, 100);

        assertThat(sanitized.getPageNumber()).isEqualTo(0);
        assertThat(sanitized.getPageSize()).isEqualTo(20);
        assertThat(sanitized.getSort().getOrderFor("createdAt")).isNotNull();
        assertThat(sanitized.getSort().getOrderFor("createdAt").isDescending()).isTrue();
    }

    @Test
    @DisplayName("Unwhitelisted sort property throws ReferralValidationException")
    void testValidatePageable_UnwhitelistedSortProperty_ThrowsException() {
        Set<String> allowed = Set.of("id", "createdAt");
        Pageable raw = PageRequest.of(0, 20, Sort.by(Sort.Direction.ASC, "userPasswordHash"));

        assertThatThrownBy(() -> validator.validateAndSanitizePageable(raw, allowed, 100))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("userPasswordHash");
    }

    @Test
    @DisplayName("Malformed sort property with SQL / injection symbols is rejected")
    void testValidatePageable_MalformedSortProperty_Rejected() {
        Pageable raw = PageRequest.of(0, 20, Sort.by(Sort.Direction.ASC, "createdAt; DROP TABLE users--"));

        assertThatThrownBy(() -> validator.validateAndSanitizePageable(raw, null, 100))
                .isInstanceOf(ReferralValidationException.class);
    }

    @Test
    @DisplayName("Oversized page size is clamped to maximum allowed boundary")
    void testValidatePageable_OversizedPageSize_Clamped() {
        Pageable raw = PageRequest.of(2, 5000);

        Pageable sanitized = validator.validateAndSanitizePageable(raw, Set.of("id"), 100);

        assertThat(sanitized.getPageNumber()).isEqualTo(2);
        assertThat(sanitized.getPageSize()).isEqualTo(100);
    }

    @Test
    @DisplayName("Valid date range passes validation")
    void testValidateDateRange_ValidWindow_Passes() {
        LocalDateTime start = LocalDateTime.now().minusDays(10);
        LocalDateTime end = LocalDateTime.now();

        validator.validateDateRange(start, end, 365);
    }

    @Test
    @DisplayName("Inverted date range (start after end) throws ReferralValidationException")
    void testValidateDateRange_InvertedRange_ThrowsException() {
        LocalDateTime start = LocalDateTime.now().plusDays(5);
        LocalDateTime end = LocalDateTime.now();

        assertThatThrownBy(() -> validator.validateDateRange(start, end, 365))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("must not be after end date");
    }

    @Test
    @DisplayName("Date range exceeding maximum allowable days throws ReferralValidationException")
    void testValidateDateRange_ExceedsMaxDays_ThrowsException() {
        LocalDateTime start = LocalDateTime.now().minusDays(800);
        LocalDateTime end = LocalDateTime.now();

        assertThatThrownBy(() -> validator.validateDateRange(start, end, 730))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("exceeds maximum allowable limit");
    }

    @Test
    @DisplayName("Non-negative numeric validation accepts zero and positive numbers")
    void testValidateNonNegative_ZeroAndPositive_Accepted() {
        validator.validateNonNegative(BigDecimal.ZERO, "credits");
        validator.validateNonNegative(BigDecimal.valueOf(100), "credits");
        validator.validateNonNegative(0L, "credits");
        validator.validateNonNegative(50L, "credits");
    }

    @Test
    @DisplayName("Non-negative numeric validation throws ReferralValidationException on negative number")
    void testValidateNonNegative_Negative_ThrowsException() {
        assertThatThrownBy(() -> validator.validateNonNegative(BigDecimal.valueOf(-5), "credits"))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("must not be negative");

        assertThatThrownBy(() -> validator.validateNonNegative(-10L, "credits"))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("must not be negative");
    }

    @Test
    @DisplayName("Strictly positive numeric validation accepts positive and rejects zero/negative")
    void testValidatePositive() {
        validator.validatePositive(BigDecimal.valueOf(10), "credits");
        validator.validatePositive(1L, "credits");

        assertThatThrownBy(() -> validator.validatePositive(BigDecimal.ZERO, "credits"))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("strictly positive");

        assertThatThrownBy(() -> validator.validatePositive(-1L, "credits"))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("strictly positive");

        assertThatThrownBy(() -> validator.validatePositive(null, "credits"))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("is required and must be positive");
    }

    @Test
    @DisplayName("Valid idempotency key is accepted")
    void testValidateIdempotencyKey_Valid() {
        validator.validateIdempotencyKey("idem-ref-12345-abc_DEF.99");
        validator.validateIdempotencyKey(null);
        validator.validateIdempotencyKey("");
    }

    @Test
    @DisplayName("Malformed idempotency key with special characters throws ReferralValidationException")
    void testValidateIdempotencyKey_Malformed_ThrowsException() {
        assertThatThrownBy(() -> validator.validateIdempotencyKey("idem<script>alert(1)</script>"))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("Idempotency key format is invalid");

        assertThatThrownBy(() -> validator.validateIdempotencyKey("key with spaces"))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("Idempotency key format is invalid");
    }

    @Test
    @DisplayName("Search query sanitization removes control characters and truncates length")
    void testSanitizeSearchQuery() {
        String input = "Software Engineer\r\n\t\0 Senior";
        String sanitized = validator.sanitizeSearchQuery(input, 50);

        assertThat(sanitized).doesNotContain("\r", "\n", "\t", "\0");
        assertThat(sanitized).contains("Software Engineer");

        String longInput = "A".repeat(200);
        String truncated = validator.sanitizeSearchQuery(longInput, 30);
        assertThat(truncated).hasSize(30);
    }
}

