package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;

import java.util.List;

/**
 * Service managing Referral API Architecture metadata contracts, error code catalogue,
 * live payload validation, and diagnostic error simulation sweeps (Module 04).
 */
public interface ReferralApiMetadataService {

    /**
     * Retrieves overall API architecture health, registered endpoint counts, supported versions,
     * and correlation tracing metadata.
     */
    ReferralApiOverviewDto getApiOverview();

    /**
     * Retrieves the comprehensive registry of all registered referral API endpoint contracts.
     */
    List<ReferralEndpointContractDto> getEndpointContracts();

    /**
     * Retrieves the standardized catalogue of machine-readable referral error codes with HTTP status mappings.
     */
    List<ReferralErrorCodeDto> getErrorCodeCatalog();

    /**
     * Validates a sample referral request payload and returns the structured evaluation report.
     */
    ReferralPayloadValidationResultDto validateSamplePayload(ReferralPayloadValidationRequest request);

    /**
     * Simulates a specific error condition to test GlobalExceptionHandler response normalization.
     */
    void simulateError(ReferralErrorSimulationRequest request);
}

