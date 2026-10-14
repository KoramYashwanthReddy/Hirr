package com.hyrrapp.modules.integration.apikey.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.apikey.dto.*;
import com.hyrrapp.modules.integration.apikey.model.ApiKeyStatus;
import com.hyrrapp.modules.integration.apikey.service.PlatformApiKeyService;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/integrations/api-keys")
@RequiredArgsConstructor
public class PlatformApiKeyController {

    private final PlatformApiKeyService apiKeyService;

    /**
     * Creates a new Platform API key with one-time raw secret reveal.
     */
    @PostMapping
    public ResponseEntity<ApiResponse<CreateApiKeyResponse>> createApiKey(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateApiKeyRequest request) {
        CreateApiKeyResponse response = apiKeyService.createApiKey(principal, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("API key created successfully", response));
    }

    /**
     * Lists visible API keys with multi-tenant filtering and pagination.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<ApiKeyMetadataDto>>> listApiKeys(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) IntegrationScope scope,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) ApiKeyStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<ApiKeyMetadataDto> resultPage = apiKeyService.listApiKeys(principal, scope, companyId, status, search, pageable);
        return ResponseEntity.ok(ApiResponse.success("API keys retrieved successfully", PageResponse.of(resultPage)));
    }

    /**
     * Retrieves sanitized metadata for an individual API key.
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ApiKeyMetadataDto>> getApiKey(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        ApiKeyMetadataDto metadata = apiKeyService.getApiKeyMetadata(principal, id);
        return ResponseEntity.ok(ApiResponse.success(metadata));
    }

    /**
     * Updates permitted metadata (name, description, rate limits, expiry).
     */
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ApiKeyMetadataDto>> updateApiKey(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody UpdateApiKeyRequest request) {
        ApiKeyMetadataDto updated = apiKeyService.updateApiKey(principal, id, request);
        return ResponseEntity.ok(ApiResponse.success("API key updated successfully", updated));
    }

    /**
     * Rotates an API key: generates a new key and revokes the old key.
     */
    @PostMapping("/{id}/rotate")
    public ResponseEntity<ApiResponse<CreateApiKeyResponse>> rotateApiKey(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody(required = false) RotateApiKeyRequest request) {
        CreateApiKeyResponse response = apiKeyService.rotateApiKey(principal, id, request);
        return ResponseEntity.ok(ApiResponse.success("API key rotated successfully", response));
    }

    /**
     * Revokes an API key. Revoked keys immediately fail authentication.
     */
    @PostMapping("/{id}/revoke")
    public ResponseEntity<ApiResponse<ApiKeyMetadataDto>> revokeApiKey(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody(required = false) RevokeApiKeyRequest request) {
        ApiKeyMetadataDto revoked = apiKeyService.revokeApiKey(principal, id, request);
        return ResponseEntity.ok(ApiResponse.success("API key revoked successfully", revoked));
    }
}
