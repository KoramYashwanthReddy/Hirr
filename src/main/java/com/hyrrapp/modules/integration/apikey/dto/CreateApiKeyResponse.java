package com.hyrrapp.modules.integration.apikey.dto;

import lombok.*;

/**
 * One-time reveal response returned ONLY upon creation or rotation.
 * The raw API key is never stored in plaintext and cannot be retrieved again.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateApiKeyResponse {

    private ApiKeyMetadataDto metadata;
    private String rawApiKey;
    private String warning;
}
