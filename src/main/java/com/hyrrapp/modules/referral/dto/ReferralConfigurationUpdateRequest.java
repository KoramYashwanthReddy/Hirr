package com.hyrrapp.modules.referral.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

/**
 * Request payload for updating a single platform or company referral configuration setting or feature flag (Module 08).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralConfigurationUpdateRequest {

    @NotBlank(message = "configKey is required")
    private String configKey;

    private String scope;

    private Long companyId;

    @NotBlank(message = "value is required")
    private String value;

    private Long expectedVersion;

    private String changeReason;
}

