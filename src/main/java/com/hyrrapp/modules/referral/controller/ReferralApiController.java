package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.service.ReferralApiMetadataService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller providing administrative visibility into the Referral API Architecture,
 * endpoint contracts registry, standardized error codes, live payload validation,
 * and diagnostic error simulation sweeps (Module 04).
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/referrals/api", "/api/v1/admin/referral/api"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
public class ReferralApiController {

    private final ReferralApiMetadataService apiMetadataService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<ReferralApiOverviewDto>> getApiOverview() {
        log.debug("Fetching Referral API architecture overview and telemetry");
        ReferralApiOverviewDto overview = apiMetadataService.getApiOverview();
        return ResponseEntity.ok(ApiResponse.success("Referral API architecture overview retrieved successfully", overview));
    }

    @GetMapping("/endpoints")
    public ResponseEntity<ApiResponse<List<ReferralEndpointContractDto>>> getEndpointContracts() {
        log.debug("Fetching Referral API registered endpoint contracts");
        List<ReferralEndpointContractDto> contracts = apiMetadataService.getEndpointContracts();
        return ResponseEntity.ok(ApiResponse.success("Referral endpoint contracts retrieved successfully", contracts));
    }

    @GetMapping("/errors")
    public ResponseEntity<ApiResponse<List<ReferralErrorCodeDto>>> getErrorCodeCatalog() {
        log.debug("Fetching Referral standardized error code catalogue");
        List<ReferralErrorCodeDto> errors = apiMetadataService.getErrorCodeCatalog();
        return ResponseEntity.ok(ApiResponse.success("Referral error code catalogue retrieved successfully", errors));
    }

    @PostMapping("/validate-payload")
    public ResponseEntity<ApiResponse<ReferralPayloadValidationResultDto>> validateSamplePayload(
            @Valid @RequestBody ReferralPayloadValidationRequest request) {
        log.info("Received request to validate sample referral payload for candidate: {}", request.getCandidateEmail());
        ReferralPayloadValidationResultDto result = apiMetadataService.validateSamplePayload(request);
        return ResponseEntity.ok(ApiResponse.success("Referral payload validation completed successfully", result));
    }

    @PostMapping("/simulate-error")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> simulateError(
            @Valid @RequestBody ReferralErrorSimulationRequest request) {
        log.info("Received request to simulate referral error: type={}", request.getErrorType());
        apiMetadataService.simulateError(request);
        return ResponseEntity.ok().build();
    }
}

