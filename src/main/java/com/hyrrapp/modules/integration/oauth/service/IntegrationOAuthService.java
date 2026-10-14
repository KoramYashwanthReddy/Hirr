package com.hyrrapp.modules.integration.oauth.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.oauth.dto.*;

/**
 * Enterprise OAuth 2.0 and External Account Connection Service.
 * Manages authorization initiation, callback processing, token persistence via Module 09 vault,
 * external identity association, token refresh, and disconnection.
 */
public interface IntegrationOAuthService {

    /**
     * Initiates an OAuth 2.0 authorization code flow with PKCE, state generation, and ownership validation.
     */
    OAuthInitiateResponse initiateAuthorization(UserPrincipal principal, OAuthInitiateRequest request);

    /**
     * Processes an OAuth 2.0 redirect callback, validates single-use state, exchanges the authorization code,
     * persists tokens into Module 09 vault, and connects the external account.
     */
    ExternalAccountDto handleCallback(OAuthCallbackRequest request);

    /**
     * Refreshes expired or expiring OAuth access tokens using the refresh token stored in the vault.
     */
    ExternalAccountDto refreshTokens(UserPrincipal principal, Long instanceId);

    /**
     * Retrieves sanitized external account metadata for an integration instance.
     */
    ExternalAccountDto getExternalAccount(UserPrincipal principal, Long instanceId);

    /**
     * Disconnects an external account connection, attempts remote provider revocation if supported,
     * and revokes vault credentials.
     */
    OAuthDisconnectionResponse disconnectExternalAccount(UserPrincipal principal, Long instanceId, String reason);

    /**
     * Initiates reauthorization for an existing instance requiring renewed consent or refreshed scopes.
     */
    OAuthInitiateResponse reauthorize(UserPrincipal principal, Long instanceId);
}
