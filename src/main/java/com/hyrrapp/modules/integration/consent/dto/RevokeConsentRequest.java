package com.hyrrapp.modules.integration.consent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RevokeConsentRequest {

    @NotBlank(message = "Revocation reason is required")
    @Size(max = 500, message = "Revocation reason must not exceed 500 characters")
    private String reason;

    /**
     * Whether to attempt remote OAuth provider token revocation if supported.
     */
    @Builder.Default
    private boolean attemptProviderRevocation = true;
}
