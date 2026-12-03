package com.hyrrapp.modules.superadmin.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.dto.*;
import com.hyrrapp.modules.superadmin.service.ApiIntegrationsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/super-admin/integrations", "/api/admin/integrations", "/api/app/admin/integrations", "/api/v1/system-roles/integrations", "/api/system-admin/integrations"})
@PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'SECURITY_ADMIN')")
@RequiredArgsConstructor
public class ApiIntegrationsController {

    private final ApiIntegrationsService integrationsService;

    @GetMapping
    public ResponseEntity<ApiResponse<ApiIntegrationsResponse>> getIntegrationsOverview() {
        ApiIntegrationsResponse response = integrationsService.getIntegrationsOverview();
        return ResponseEntity.ok(ApiResponse.success("API Integrations overview retrieved successfully", response));
    }

    @PutMapping("/google-oauth")
    public ResponseEntity<ApiResponse<IntegrationCardDto>> updateGoogleOAuth(
            @Valid @RequestBody UpdateGoogleOauthRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        IntegrationCardDto response = integrationsService.updateGoogleOAuth(request, currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Google OAuth configuration updated successfully", response));
    }

    @PostMapping("/google-oauth/toggle")
    public ResponseEntity<ApiResponse<IntegrationCardDto>> toggleGoogleOAuth(
            @RequestParam boolean disconnect,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        IntegrationCardDto response = integrationsService.toggleGoogleOAuth(disconnect, currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Google OAuth status updated successfully", response));
    }

    @PutMapping("/database")
    public ResponseEntity<ApiResponse<IntegrationCardDto>> updateDatabaseConfig(
            @Valid @RequestBody UpdateDatabaseConfigRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        IntegrationCardDto response = integrationsService.updateDatabaseConfig(request, currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Database configuration updated successfully", response));
    }

    @PostMapping("/database/test")
    public ResponseEntity<ApiResponse<IntegrationTestResultDto>> testDatabaseConnection(
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        IntegrationTestResultDto response = integrationsService.testDatabaseConnection(currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Database connection test completed", response));
    }

    @PutMapping("/smtp")
    public ResponseEntity<ApiResponse<IntegrationCardDto>> updateSmtpConfig(
            @Valid @RequestBody UpdateSmtpConfigRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        IntegrationCardDto response = integrationsService.updateSmtpConfig(request, currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("SMTP Email Gateway configuration updated successfully", response));
    }

    @PostMapping("/smtp/test")
    public ResponseEntity<ApiResponse<IntegrationTestResultDto>> sendTestEmail(
            @Valid @RequestBody SendIntegrationTestEmailRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        IntegrationTestResultDto response = integrationsService.sendTestEmail(request, currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Test email sent successfully", response));
    }

    @PutMapping("/rest-api")
    public ResponseEntity<ApiResponse<IntegrationCardDto>> updateRestApiConfig(
            @RequestBody UpdateRestApiConfigRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        IntegrationCardDto response = integrationsService.updateRestApiConfig(request, currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("REST API v1 parameters updated successfully", response));
    }

    @PostMapping("/rest-api/regenerate-key")
    public ResponseEntity<ApiResponse<IntegrationCardDto>> regenerateApiKey(
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        IntegrationCardDto response = integrationsService.regenerateApiKey(currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("API key regenerated successfully", response));
    }

    @RequestMapping(value = "/test-all", method = {RequestMethod.GET, RequestMethod.POST})
    public ResponseEntity<ApiResponse<List<IntegrationTestResultDto>>> testAllIntegrations(
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        List<IntegrationTestResultDto> response = integrationsService.testAllIntegrations(currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("All integrations tested successfully", response));
    }

    @GetMapping("/logs")
    public ResponseEntity<ApiResponse<List<IntegrationLogDto>>> getIntegrationLogs() {
        List<IntegrationLogDto> response = integrationsService.getIntegrationLogs();
        return ResponseEntity.ok(ApiResponse.success("Integration logs retrieved successfully", response));
    }

    @GetMapping("/webhooks")
    public ResponseEntity<ApiResponse<List<WebhookConfigDto>>> getWebhooks() {
        List<WebhookConfigDto> response = integrationsService.getWebhooks();
        return ResponseEntity.ok(ApiResponse.success("Webhooks retrieved successfully", response));
    }

    @PostMapping("/webhooks")
    public ResponseEntity<ApiResponse<WebhookConfigDto>> createWebhook(
            @Valid @RequestBody CreateWebhookRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        WebhookConfigDto response = integrationsService.createWebhook(request, currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Webhook created successfully", response));
    }

    @DeleteMapping("/webhooks/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteWebhook(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        integrationsService.deleteWebhook(id, currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Webhook deleted successfully", null));
    }

    @GetMapping("/system-health")
    public ResponseEntity<ApiResponse<SystemHealthDto>> getSystemHealth() {
        SystemHealthDto response = integrationsService.getSystemHealth();
        return ResponseEntity.ok(ApiResponse.success("System health metrics retrieved successfully", response));
    }

    @GetMapping("/docs")
    public ResponseEntity<ApiResponse<ApiDocumentationDto>> getApiDocumentationOverview() {
        ApiDocumentationDto response = integrationsService.getApiDocumentation("overview");
        return ResponseEntity.ok(ApiResponse.success("API documentation retrieved successfully", response));
    }

    @GetMapping("/docs/{topicKey}")
    public ResponseEntity<ApiResponse<ApiDocumentationDto>> getApiDocumentationByTopic(@PathVariable String topicKey) {
        ApiDocumentationDto response = integrationsService.getApiDocumentation(topicKey);
        return ResponseEntity.ok(ApiResponse.success("API documentation for " + topicKey + " retrieved successfully", response));
    }
}
