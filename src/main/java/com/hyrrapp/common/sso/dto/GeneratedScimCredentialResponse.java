package com.hyrrapp.common.sso.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GeneratedScimCredentialResponse {
    private String credentialId;
    private String name;
    private String rawBearerToken; // Displayed ONCE, NEVER persisted plaintext
    private String tokenPreview;
    private String scimEndpointUrl;
    private Instant expiresAt;
    private String warning;
}

