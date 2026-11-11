package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ErrorResponse;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.exception.*;
import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 04: GlobalExceptionHandler Referral Error Normalization Tests")
class ReferralExceptionHandlerTest {

    private GlobalExceptionHandler exceptionHandler;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        exceptionHandler = new GlobalExceptionHandler();
        request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/referrals/test");
    }

    @Test
    @DisplayName("Should handle ReferralValidationException with HTTP 400 and field errors")
    void shouldHandleReferralValidationException() {
        Map<String, String> fieldErrors = Map.of("candidateEmail", "Invalid domain format");
        ReferralValidationException ex = new ReferralValidationException("Validation failed", fieldErrors);

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleReferralDomainException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isFalse();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
        assertThat(response.getBody().getCode()).isEqualTo("REFERRAL_VALIDATION_FAILED");
        assertThat(response.getBody().getFieldErrors()).containsEntry("candidateEmail", "Invalid domain format");
        assertThat(response.getBody().getPath()).isEqualTo("/api/v1/referrals/test");
    }

    @Test
    @DisplayName("Should handle ReferralNotFoundException with HTTP 404")
    void shouldHandleReferralNotFoundException() {
        ReferralNotFoundException ex = new ReferralNotFoundException("ReferralSubmission", 9999L);

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleReferralDomainException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(404);
        assertThat(response.getBody().getCode()).isEqualTo("REFERRAL_RESOURCE_NOT_FOUND");
        assertThat(response.getBody().getMessage()).contains("not found with identifier: 9999");
    }

    @Test
    @DisplayName("Should handle ReferralConflictException with HTTP 409")
    void shouldHandleReferralConflictException() {
        ReferralConflictException ex = new ReferralConflictException(
                "REF-DOM-011",
                ReferralErrorCode.DUPLICATE_CANDIDATE_REFERRAL,
                "Candidate has already been referred for this vacancy"
        );

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleReferralDomainException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(409);
        assertThat(response.getBody().getCode()).isEqualTo("DUPLICATE_CANDIDATE_REFERRAL");
        assertThat(response.getBody().getFieldErrors()).containsEntry("ruleId", "REF-DOM-011");
    }

    @Test
    @DisplayName("Should handle ReferralAccessDeniedException with HTTP 403")
    void shouldHandleReferralAccessDeniedException() {
        ReferralAccessDeniedException ex = new ReferralAccessDeniedException(
                "REF-DOM-009",
                ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED,
                "Cross-company tenant access forbidden"
        );

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleReferralDomainException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(403);
        assertThat(response.getBody().getCode()).isEqualTo("REFERRAL_TENANT_ACCESS_DENIED");
    }

    @Test
    @DisplayName("Should handle ReferralRateLimitException with HTTP 429 and Retry-After header")
    void shouldHandleReferralRateLimitException() {
        ReferralRateLimitException ex = new ReferralRateLimitException("Hourly limit exceeded", 120);

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleReferralDomainException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(response.getHeaders().getFirst("Retry-After")).isEqualTo("120");
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(429);
        assertThat(response.getBody().getCode()).isEqualTo("REFERRAL_RATE_LIMIT_EXCEEDED");
    }

    @Test
    @DisplayName("Should handle domain policy rule exception with HTTP 422")
    void shouldHandleDomainPolicyException() {
        ReferralDomainException ex = new ReferralDomainException(
                "REF-DOM-010",
                ReferralErrorCode.SELF_REFERRAL_PROHIBITED,
                "Referrer cannot refer oneself"
        );

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleReferralDomainException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(422);
        assertThat(response.getBody().getCode()).isEqualTo("SELF_REFERRAL_PROHIBITED");
        assertThat(response.getBody().getFieldErrors()).containsEntry("ruleId", "REF-DOM-010");
    }
}

