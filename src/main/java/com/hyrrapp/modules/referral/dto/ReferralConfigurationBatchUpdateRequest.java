package com.hyrrapp.modules.referral.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.util.List;

/**
 * Request payload for atomic batch updates of multiple related referral configuration settings (Module 08).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralConfigurationBatchUpdateRequest {

    private String scope;

    private Long companyId;

    private String changeReason;

    @NotEmpty(message = "At least one configuration update item is required")
    @Valid
    private List<ReferralConfigurationUpdateRequest> updates;
}

