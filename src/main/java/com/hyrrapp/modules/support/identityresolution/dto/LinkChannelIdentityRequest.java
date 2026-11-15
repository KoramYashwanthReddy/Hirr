package com.hyrrapp.modules.support.identityresolution.dto;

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
public class LinkChannelIdentityRequest {
    @NotNull(message = "channelType is required")
    private ChannelType channelType;

    @NotBlank(message = "channelIdentifier is required")
    private String channelIdentifier;

    private String verificationMethod;
    private String verificationEvidence;
    private boolean setPrimary;
}

