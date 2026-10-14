package com.hyrrapp.modules.integration.consent.dto;

import com.hyrrapp.modules.integration.consent.model.AuthorizationMethod;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateConsentRequest {

    @NotNull(message = "Target instanceId is required")
    private Long instanceId;

    @NotEmpty(message = "At least one requested scope is required")
    private Set<String> requestedScopes;

    @Size(max = 500, message = "Access purpose description must not exceed 500 characters")
    private String accessPurpose;

    @Builder.Default
    private String disclosureVersion = "v1.0";

    @Builder.Default
    private AuthorizationMethod authorizationMethod = AuthorizationMethod.OAUTH2_PKCE;

    /**
     * Optional duration in days for consent validity. Defaults to 365 days if null.
     */
    private Integer expiresInDays;
}
