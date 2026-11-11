package com.hyrrapp.modules.referral.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RevokeReferralTokenRequest {

    @Size(max = 255, message = "Revocation reason cannot exceed 255 characters")
    private String reason;

    @Size(max = 64, message = "Revocation reason code cannot exceed 64 characters")
    @Builder.Default
    private String reasonCode = "MANUAL_OVERRIDE";
}

