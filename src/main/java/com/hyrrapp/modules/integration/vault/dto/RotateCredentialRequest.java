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
 * Request payload for rotating an existing credential.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RotateCredentialRequest {

    private CredentialType credentialType;

    @NotNull(message = "newCredentials map is required")
    private Map<String, String> newCredentials;

    private LocalDateTime expiresAt;

    private String reason;
}
