package com.hyrrapp.modules.integration.oauth.dto;

import com.hyrrapp.modules.integration.oauth.model.ExternalAccountStatus;
import com.hyrrapp.modules.integration.oauth.model.RemoteRevocationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Sanitized public metadata projection of a connected external account.
 * Secrets, access tokens, and refresh tokens are STRICTLY EXCLUDED.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExternalAccountDto {

    private Long instanceId;
    private String providerId;
    private String externalAccountId;
    private String displayName;
    private String email;
    private String grantedScopes;
    private ExternalAccountStatus status;
    private LocalDateTime connectedAt;
    private LocalDateTime lastAuthorizedAt;
    private LocalDateTime tokenExpiresAt;
    private LocalDateTime lastRefreshAt;
    private RemoteRevocationStatus remoteRevocationStatus;
}
