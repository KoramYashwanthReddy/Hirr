package com.hyrrapp.modules.referral.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload for candidate referral link generation and retrieval (Module 74 Section 6).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateOrGetReferralLinkRequest {

    @NotNull(message = "Campaign ID is mandatory")
    private Long campaignId;

    private Long jobId;

    private String channelHint;
}

