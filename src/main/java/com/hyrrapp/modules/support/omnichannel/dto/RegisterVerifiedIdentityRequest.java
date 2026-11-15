package com.hyrrapp.modules.support.omnichannel.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegisterVerifiedIdentityRequest {

    @NotNull(message = "User ID is required")
    private Long userId;

    @NotBlank(message = "User email is required")
    private String userEmail;

    @NotBlank(message = "Channel ID is required")
    private String channelId;

    @NotBlank(message = "External endpoint is required")
    private String externalEndpoint;

    private String verificationStatus; // VERIFIED, PENDING_VERIFICATION, UNVERIFIED, REVOKED
    private String verificationMethod;
    private String companyId;
}

