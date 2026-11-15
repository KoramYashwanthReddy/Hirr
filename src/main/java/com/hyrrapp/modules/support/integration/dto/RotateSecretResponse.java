package com.hyrrapp.modules.support.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RotateSecretResponse {
    private String integrationId;
    private String integrationKey;
    private String newSigningSecret; // Plaintext returned only once during rotation!
    private String signingSecretMasked;
    private Instant rotatedAt;

    public String getPlaintextSecret() {
        return newSigningSecret;
    }

    public String getMaskedSecret() {
        return signingSecretMasked;
    }
}

