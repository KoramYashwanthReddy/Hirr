package com.hyrrapp.modules.referral.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request payload for simulating multi-tenant referral isolation and cross-tenant boundary checks (Module 06).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralTenantIsolationSimulationRequest {

    @NotBlank(message = "scenarioType is required")
    private String scenarioType;

    private Long actorCompanyId;

    private Long targetCompanyId;

    private Long targetResourceId;

    private List<Long> bulkResourceCompanyIds;
}

