package com.hyrrapp.modules.support.identityresolution.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerifyChannelIdentityRequest {
    @NotBlank(message = "verificationEvidence or PIN token is required")
    private String verificationToken;
}

