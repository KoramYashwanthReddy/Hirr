package com.hyrrapp.modules.integration.vault.dto;

import com.hyrrapp.modules.integration.vault.model.CredentialType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Request payload for storing or replacing credentials.
 * Credentials field is write-only.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StoreCredentialRequest {

    @NotNull(message = "credentialType is required")
    private CredentialType credentialType;

    @NotNull(message = "credentials map is required")
    private Map<String, String> credentials;

    private LocalDateTime expiresAt;
}
