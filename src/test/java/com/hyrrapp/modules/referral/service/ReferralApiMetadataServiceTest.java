package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.exception.*;
import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import com.hyrrapp.modules.referral.service.impl.ReferralApiMetadataServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 04: Referral API Metadata & Error Handling Service Tests")
class ReferralApiMetadataServiceTest {

    private ReferralApiMetadataService service;

    @BeforeEach
    void setUp() {
        service = new ReferralApiMetadataServiceImpl();
    }

    @Test
    @DisplayName("Should return API architecture overview with accurate telemetry")
    void shouldReturnApiOverview() {
        ReferralApiOverviewDto overview = service.getApiOverview();

        assertThat(overview).isNotNull();
        assertThat(overview.getArchitectureStatus()).isEqualTo("OPERATIONAL");
        assertThat(overview.getTotalEndpoints()).isGreaterThanOrEqualTo(25);
        assertThat(overview.getTotalErrorCodes()).isGreaterThanOrEqualTo(15);
        assertThat(overview.getSupportedVersions()).contains("v1");
        assertThat(overview.isCorrelationTracingActive()).isTrue();
        assertThat(overview.isCentralizedExceptionHandlingActive()).isTrue();
        assertThat(overview.getCorrelationHeader()).isEqualTo("X-Request-ID");
        assertThat(overview.getAltCorrelationHeader()).isEqualTo("X-Correlation-ID");
    }

    @Test
    @DisplayName("Should return all registered endpoint contracts across Modules 01-04")
    void shouldReturnEndpointContracts() {
        List<ReferralEndpointContractDto> contracts = service.getEndpointContracts();

        assertThat(contracts).isNotEmpty();
        assertThat(contracts.size()).isGreaterThanOrEqualTo(25);

        // Verify representative contracts
        assertThat(contracts).anyMatch(c -> c.getPath().equals("/api/v1/admin/referral/readiness") && c.getModuleCode().equals("MOD-01"));
        assertThat(contracts).anyMatch(c -> c.getPath().equals("/api/v1/referrals/domain/overview") && c.getModuleCode().equals("MOD-02"));
        assertThat(contracts).anyMatch(c -> c.getPath().equals("/api/v1/referrals/schema/status") && c.getModuleCode().equals("MOD-03"));
        assertThat(contracts).anyMatch(c -> c.getPath().equals("/api/v1/referrals/api/endpoints") && c.getModuleCode().equals("MOD-04"));
    }

    @Test
    @DisplayName("Should return complete standardized error code catalogue")
    void shouldReturnErrorCodeCatalog() {
        List<ReferralErrorCodeDto> errors = service.getErrorCodeCatalog();

        assertThat(errors).isNotEmpty();
        assertThat(errors.size()).isGreaterThanOrEqualTo(15);

        assertThat(errors).anyMatch(e -> e.getCode().equals("REFERRAL_VALIDATION_FAILED") && e.getHttpStatus() == 400);
        assertThat(errors).anyMatch(e -> e.getCode().equals("SELF_REFERRAL_PROHIBITED") && e.getHttpStatus() == 422);
        assertThat(errors).anyMatch(e -> e.getCode().equals("DUPLICATE_CANDIDATE_REFERRAL") && e.getHttpStatus() == 409);
        assertThat(errors).anyMatch(e -> e.getCode().equals("REFERRAL_RESOURCE_NOT_FOUND") && e.getHttpStatus() == 404);
        assertThat(errors).anyMatch(e -> e.getCode().equals("REFERRAL_TENANT_ACCESS_DENIED") && e.getHttpStatus() == 403);
        assertThat(errors).anyMatch(e -> e.getCode().equals("REFERRAL_RATE_LIMIT_EXCEEDED") && e.getHttpStatus() == 429);
        assertThat(errors).anyMatch(e -> e.getCode().equals("INTERNAL_REFERRAL_ERROR") && e.getHttpStatus() == 500);
    }

    @Test
    @DisplayName("Should successfully validate a valid sample referral payload")
    void shouldValidateSamplePayload() {
        ReferralPayloadValidationRequest req = ReferralPayloadValidationRequest.builder()
                .referrerUserId("usr_88192")
                .candidateEmail("candidate@example.com")
                .jobId("job_10293")
                .candidateName("John Doe")
                .attributionChannel("EMPLOYEE")
                .build();

        ReferralPayloadValidationResultDto result = service.validateSamplePayload(req);

        assertThat(result).isNotNull();
        assertThat(result.isValid()).isTrue();
        assertThat(result.getEvaluatedFieldCount()).isEqualTo(5);
        assertThat(result.getValidationOutcome()).isEqualTo("PASSED_ALL_CONSTRAINTS");
        assertThat(result.getCandidateEmail()).isEqualTo("candidate@example.com");
    }

    @Test
    @DisplayName("Should simulate VALIDATION_ERROR throwing ReferralValidationException")
    void shouldSimulateValidationError() {
        ReferralErrorSimulationRequest req = ReferralErrorSimulationRequest.builder()
                .errorType("VALIDATION_ERROR")
                .targetField("candidateEmail")
                .customMessage("Email syntax invalid")
                .build();

        assertThatThrownBy(() -> service.simulateError(req))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessage("Email syntax invalid")
                .satisfies(ex -> {
                    ReferralValidationException rve = (ReferralValidationException) ex;
                    assertThat(rve.getFieldErrors()).containsKey("candidateEmail");
                    assertThat(rve.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                });
    }

    @Test
    @DisplayName("Should simulate NOT_FOUND throwing ReferralNotFoundException")
    void shouldSimulateNotFound() {
        ReferralErrorSimulationRequest req = ReferralErrorSimulationRequest.builder()
                .errorType("NOT_FOUND")
                .customMessage("Campaign not found")
                .build();

        assertThatThrownBy(() -> service.simulateError(req))
                .isInstanceOf(ReferralNotFoundException.class)
                .hasMessage("Campaign not found")
                .satisfies(ex -> assertThat(((ReferralNotFoundException) ex).getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    @DisplayName("Should simulate CONFLICT throwing ReferralConflictException")
    void shouldSimulateConflict() {
        ReferralErrorSimulationRequest req = ReferralErrorSimulationRequest.builder()
                .errorType("CONFLICT")
                .customMessage("Duplicate submission")
                .build();

        assertThatThrownBy(() -> service.simulateError(req))
                .isInstanceOf(ReferralConflictException.class)
                .hasMessage("Duplicate submission")
                .satisfies(ex -> assertThat(((ReferralConflictException) ex).getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    @DisplayName("Should simulate ACCESS_DENIED throwing ReferralAccessDeniedException")
    void shouldSimulateAccessDenied() {
        ReferralErrorSimulationRequest req = ReferralErrorSimulationRequest.builder()
                .errorType("ACCESS_DENIED")
                .customMessage("Cross-tenant access forbidden")
                .build();

        assertThatThrownBy(() -> service.simulateError(req))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessage("Cross-tenant access forbidden")
                .satisfies(ex -> assertThat(((ReferralAccessDeniedException) ex).getHttpStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    @DisplayName("Should simulate RATE_LIMIT throwing ReferralRateLimitException")
    void shouldSimulateRateLimit() {
        ReferralErrorSimulationRequest req = ReferralErrorSimulationRequest.builder()
                .errorType("RATE_LIMIT")
                .customMessage("Too many requests")
                .build();

        assertThatThrownBy(() -> service.simulateError(req))
                .isInstanceOf(ReferralRateLimitException.class)
                .satisfies(ex -> {
                    ReferralRateLimitException rle = (ReferralRateLimitException) ex;
                    assertThat(rle.getHttpStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    assertThat(rle.getRetryAfterSeconds()).isEqualTo(60);
                });
    }

    @Test
    @DisplayName("Should simulate INTERNAL_ERROR throwing ReferralDomainException with 500 status")
    void shouldSimulateInternalError() {
        ReferralErrorSimulationRequest req = ReferralErrorSimulationRequest.builder()
                .errorType("INTERNAL_ERROR")
                .customMessage("Server fault")
                .build();

        assertThatThrownBy(() -> service.simulateError(req))
                .isInstanceOf(ReferralDomainException.class)
                .satisfies(ex -> assertThat(((ReferralDomainException) ex).getHttpStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR));
    }
}

