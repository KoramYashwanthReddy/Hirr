package com.hyrrapp.modules.support.security.protection.dto;

import lombok.*;

/**
 * One-time issuance response containing the raw secret API key.
 * This key is NEVER persisted in plaintext and cannot be retrieved again after issuance.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ServiceKeyIssuedResponse {

    private String serviceCode;

    private String serviceName;

    private String apiKeyPrefix;

    private String rawApiKey; // Displayed ONCE, never stored in DB

    private String allowedScopes;

    private Integer rateLimitRpm;

    @Builder.Default
    private String warning = "Store this API key securely immediately. It will not be shown again and cannot be recovered.";
}

