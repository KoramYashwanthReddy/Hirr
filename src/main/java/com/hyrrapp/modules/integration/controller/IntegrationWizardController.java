package com.hyrrapp.modules.integration.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.dto.WizardRequests.*;
import com.hyrrapp.modules.integration.dto.WizardRequirementsDto;
import com.hyrrapp.modules.integration.dto.WizardSessionDto;
import com.hyrrapp.modules.integration.service.IntegrationWizardService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for Module 06: Universal Add Integration Wizard.
 * Exposes endpoints for managing multi-stage integration setup sessions,
 * validating configuration, dispatching authorization & verification, and completing setup.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/integrations/wizard/sessions")
@RequiredArgsConstructor
public class IntegrationWizardController {

    private final IntegrationWizardService wizardService;

    @PostMapping
    public ResponseEntity<ApiResponse<WizardSessionDto>> createSession(
            @AuthenticationPrincipal UserPrincipal principal) {
        validatePrincipal(principal);
        log.info("Creating new integration wizard session for user: {}", principal.getId());
        WizardSessionDto session = wizardService.createSession(principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Wizard session created successfully", session));
    }

    @GetMapping("/{sessionId}")
    public ResponseEntity<ApiResponse<WizardSessionDto>> getSession(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String sessionId) {
        validatePrincipal(principal);
        WizardSessionDto session = wizardService.getSession(principal, sessionId);
        return ResponseEntity.ok(ApiResponse.success("Wizard session retrieved successfully", session));
    }

    @PutMapping("/{sessionId}/provider")
    public ResponseEntity<ApiResponse<WizardSessionDto>> selectProvider(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String sessionId,
            @Valid @RequestBody SelectProviderRequest request) {
        validatePrincipal(principal);
        log.info("User {} selecting provider {} for wizard session {}", principal.getId(), request.getProviderId(), sessionId);
        WizardSessionDto session = wizardService.selectProvider(principal, sessionId, request);
        return ResponseEntity.ok(ApiResponse.success("Provider selected successfully", session));
    }

    @PutMapping("/{sessionId}/scope")
    public ResponseEntity<ApiResponse<WizardSessionDto>> selectScope(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String sessionId,
            @Valid @RequestBody SelectScopeRequest request) {
        validatePrincipal(principal);
        log.info("User {} selecting scope {} for wizard session {}", principal.getId(), request.getScope(), sessionId);
        WizardSessionDto session = wizardService.selectScope(principal, sessionId, request);
        return ResponseEntity.ok(ApiResponse.success("Ownership scope selected successfully", session));
    }

    @GetMapping("/{sessionId}/requirements")
    public ResponseEntity<ApiResponse<WizardRequirementsDto>> getRequirements(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String sessionId) {
        validatePrincipal(principal);
        WizardRequirementsDto requirements = wizardService.getRequirements(principal, sessionId);
        return ResponseEntity.ok(ApiResponse.success("Provider requirements retrieved successfully", requirements));
    }

    @PutMapping("/{sessionId}/configuration")
    public ResponseEntity<ApiResponse<WizardSessionDto>> submitConfiguration(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String sessionId,
            @Valid @RequestBody SubmitConfigurationRequest request) {
        validatePrincipal(principal);
        log.info("User {} submitting configuration for wizard session {}", principal.getId(), sessionId);
        WizardSessionDto session = wizardService.submitConfiguration(principal, sessionId, request);
        return ResponseEntity.ok(ApiResponse.success("Configuration saved successfully", session));
    }

    @PostMapping("/{sessionId}/authorize")
    public ResponseEntity<ApiResponse<WizardSessionDto>> initiateAuthorization(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String sessionId,
            @RequestBody(required = false) AuthorizeRequest request) {
        validatePrincipal(principal);
        AuthorizeRequest safeRequest = request != null ? request : new AuthorizeRequest();
        log.info("User {} initiating authorization for wizard session {}", principal.getId(), sessionId);
        WizardSessionDto session = wizardService.initiateAuthorization(principal, sessionId, safeRequest);
        return ResponseEntity.ok(ApiResponse.success("Authorization processed", session));
    }

    @PostMapping("/{sessionId}/validate")
    public ResponseEntity<ApiResponse<WizardSessionDto>> validateConnection(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String sessionId) {
        validatePrincipal(principal);
        log.info("User {} validating connection for wizard session {}", principal.getId(), sessionId);
        WizardSessionDto session = wizardService.validateConnection(principal, sessionId);
        return ResponseEntity.ok(ApiResponse.success("Connection validated", session));
    }

    @PostMapping("/{sessionId}/complete")
    public ResponseEntity<ApiResponse<WizardSessionDto>> completeSetup(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String sessionId,
            @Valid @RequestBody CompleteSetupRequest request) {
        validatePrincipal(principal);
        log.info("User {} completing integration setup for wizard session {}", principal.getId(), sessionId);
        WizardSessionDto session = wizardService.completeSetup(principal, sessionId, request);
        return ResponseEntity.ok(ApiResponse.success("Integration setup completed successfully", session));
    }

    @DeleteMapping("/{sessionId}")
    public ResponseEntity<ApiResponse<Void>> cancelSession(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String sessionId) {
        validatePrincipal(principal);
        log.info("User {} cancelling wizard session {}", principal.getId(), sessionId);
        wizardService.cancelSession(principal, sessionId);
        return ResponseEntity.ok(ApiResponse.success("Wizard session cancelled successfully", null));
    }

    private void validatePrincipal(UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("User must be authenticated to access the integration wizard");
        }
    }
}
