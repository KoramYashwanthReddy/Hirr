package com.hyrrapp.modules.integration.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DisconnectIntegrationRequest {

    @Size(max = 500, message = "Disconnection reason must not exceed 500 characters")
    private String reason;

    @Builder.Default
    private boolean revokeExternalTokens = true;
}
