package com.hyrrapp.modules.auth.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.OAuthCallbackRequest;
import com.hyrrapp.modules.auth.dto.OAuthInitResponse;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import com.hyrrapp.modules.auth.service.OAuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth/oauth")
@RequiredArgsConstructor
public class OAuthController {

    private final OAuthService oAuthService;

    @GetMapping("/{provider}/url")
    public ResponseEntity<ApiResponse<OAuthInitResponse>> getAuthUrl(@PathVariable("provider") String providerStr) {
        OAuthProvider provider = OAuthProvider.valueOf(providerStr.toUpperCase());
        OAuthInitResponse response = oAuthService.getAuthUrl(provider);
        return ResponseEntity.ok(ApiResponse.success("OAuth authorization URL generated", response));
    }

    @GetMapping("/{provider}")
    public ResponseEntity<?> initiateOAuth(
            @PathVariable("provider") String providerStr,
            @RequestHeader(value = "Accept", required = false) String acceptHeader) {
        OAuthProvider provider = OAuthProvider.valueOf(providerStr.toUpperCase());
        OAuthInitResponse response = oAuthService.getAuthUrl(provider);

        // If accessed directly from browser navigation or non-JSON client, redirect 302 Found
        if (acceptHeader == null || !acceptHeader.contains("application/json") || acceptHeader.contains("text/html")) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FOUND)
                    .location(java.net.URI.create(response.getAuthUrl()))
                    .build();
        }

        return ResponseEntity.ok(ApiResponse.success("OAuth authorization URL generated", response));
    }

    @GetMapping("/{provider}/callback")
    public ResponseEntity<ApiResponse<AuthResponse>> handleGetCallback(
            @PathVariable("provider") String providerStr,
            @RequestParam("code") String code,
            @RequestParam(value = "state", required = false) String state) {
        OAuthProvider provider = OAuthProvider.valueOf(providerStr.toUpperCase());
        if (state == null || state.isBlank()) {
            throw new com.hyrrapp.common.exception.BadRequestException("State parameter is required");
        }
        AuthResponse response = oAuthService.processCallback(provider, code, state);
        return ResponseEntity.ok(ApiResponse.success("OAuth authentication successful", response));
    }

    @PostMapping("/{provider}/callback")
    public ResponseEntity<ApiResponse<AuthResponse>> handlePostProviderCallback(
            @PathVariable("provider") String providerStr,
            @RequestParam(value = "code", required = false) String codeParam,
            @RequestParam(value = "state", required = false) String stateParam,
            @RequestBody(required = false) OAuthCallbackRequest requestBody) {
        OAuthProvider provider = OAuthProvider.valueOf(providerStr.toUpperCase());
        String code = (requestBody != null && requestBody.getCode() != null && !requestBody.getCode().isBlank())
                ? requestBody.getCode() : codeParam;
        String state = (requestBody != null && requestBody.getState() != null && !requestBody.getState().isBlank())
                ? requestBody.getState() : stateParam;

        if (code == null || code.isBlank()) {
            throw new com.hyrrapp.common.exception.BadRequestException("Authorization code is required");
        }
        if (state == null || state.isBlank()) {
            throw new com.hyrrapp.common.exception.BadRequestException("State parameter is required");
        }

        AuthResponse response = oAuthService.processCallback(provider, code, state);
        return ResponseEntity.ok(ApiResponse.success("OAuth authentication successful", response));
    }

    @PostMapping("/callback")
    public ResponseEntity<ApiResponse<AuthResponse>> handlePostCallback(@Valid @RequestBody OAuthCallbackRequest request) {
        AuthResponse response = oAuthService.processCallback(request.getProvider(), request.getCode(), request.getState());
        return ResponseEntity.ok(ApiResponse.success("OAuth authentication successful", response));
    }
}