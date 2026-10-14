package com.hyrrapp.modules.integration.oauth.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.oauth.dto.*;
import com.hyrrapp.modules.integration.oauth.service.IntegrationOAuthService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Slf4j
@RestController
@RequestMapping("/api/v1/integrations/oauth")
public class IntegrationOAuthController {

    private final IntegrationOAuthService oauthService;

    public IntegrationOAuthController(IntegrationOAuthService oauthService) {
        this.oauthService = oauthService;
    }

    /**
     * Initiates OAuth 2.0 authorization code flow with PKCE, returning the external consent URL.
     */
    @PostMapping("/initiate")
    public ResponseEntity<ApiResponse<OAuthInitiateResponse>> initiate(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody OAuthInitiateRequest request) {
        OAuthInitiateResponse response = oauthService.initiateAuthorization(principal, request);
        return ResponseEntity.ok(ApiResponse.success("OAuth authorization initiated successfully", response));
    }

    /**
     * Handles browser redirect callback from external OAuth provider.
     */
    @GetMapping("/callback")
    public void handleBrowserCallback(
            @RequestParam("state") String state,
            @RequestParam(value = "code", required = false) String code,
            @RequestParam(value = "error", required = false) String error,
            @RequestParam(value = "error_description", required = false) String errorDescription,
            HttpServletResponse httpResponse) throws IOException {

        OAuthCallbackRequest callbackReq = OAuthCallbackRequest.builder()
                .state(state)
                .code(code)
                .error(error)
                .errorDescription(errorDescription)
                .build();

        try {
            ExternalAccountDto account = oauthService.handleCallback(callbackReq);
            String redirectUrl = "/app/integrations/index.html?oauth_status=success&instance_id=" + account.getInstanceId()
                    + "&provider_id=" + URLEncoder.encode(account.getProviderId(), StandardCharsets.UTF_8);
            httpResponse.sendRedirect(redirectUrl);
        } catch (Exception e) {
            log.error("OAuth callback processing failed: {}", e.getMessage());
            String errorRedirect = "/app/integrations/index.html?oauth_status=error&error_message="
                    + URLEncoder.encode(e.getMessage() != null ? e.getMessage() : "OAuth authorization failed", StandardCharsets.UTF_8);
            httpResponse.sendRedirect(errorRedirect);
        }
    }

    /**
     * REST endpoint to programmatically process an OAuth callback.
     */
    @PostMapping("/callback")
    public ResponseEntity<ApiResponse<ExternalAccountDto>> handleJsonCallback(
            @Valid @RequestBody OAuthCallbackRequest request) {
        ExternalAccountDto account = oauthService.handleCallback(request);
        return ResponseEntity.ok(ApiResponse.success("OAuth authorization completed successfully", account));
    }

    /**
     * Retrieves sanitized external account metadata for an integration instance.
     */
    @GetMapping("/instances/{instanceId}/account")
    public ResponseEntity<ApiResponse<ExternalAccountDto>> getAccount(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long instanceId) {
        ExternalAccountDto account = oauthService.getExternalAccount(principal, instanceId);
        return ResponseEntity.ok(ApiResponse.success("External account metadata retrieved successfully", account));
    }

    /**
     * Refreshes OAuth access tokens using the refresh token stored in the vault.
     */
    @PostMapping("/instances/{instanceId}/refresh")
    public ResponseEntity<ApiResponse<ExternalAccountDto>> refresh(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long instanceId) {
        ExternalAccountDto account = oauthService.refreshTokens(principal, instanceId);
        return ResponseEntity.ok(ApiResponse.success("OAuth access token refreshed successfully", account));
    }

    /**
     * Initiates reauthorization for an existing instance requiring renewed consent.
     */
    @PostMapping("/instances/{instanceId}/reauthorize")
    public ResponseEntity<ApiResponse<OAuthInitiateResponse>> reauthorize(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long instanceId) {
        OAuthInitiateResponse response = oauthService.reauthorize(principal, instanceId);
        return ResponseEntity.ok(ApiResponse.success("Reauthorization initiated successfully", response));
    }

    /**
     * Disconnects an external account connection, revoking tokens remotely if supported.
     */
    @PostMapping("/instances/{instanceId}/disconnect")
    public ResponseEntity<ApiResponse<OAuthDisconnectionResponse>> disconnect(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long instanceId,
            @RequestParam(value = "reason", required = false) String reason) {
        OAuthDisconnectionResponse response = oauthService.disconnectExternalAccount(principal, instanceId, reason);
        return ResponseEntity.ok(ApiResponse.success("External account disconnected successfully", response));
    }
}
