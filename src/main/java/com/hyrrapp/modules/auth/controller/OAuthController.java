package com.hyrrapp.modules.auth.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.OAuthCallbackRequest;
import com.hyrrapp.modules.auth.dto.OAuthInitResponse;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.OAuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.List;

@RestController
@RequestMapping("/api/auth/oauth")
@RequiredArgsConstructor
public class OAuthController {

    private static final String COOKIE_PREFIX = "HYRR_OAUTH_TX_";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private final OAuthService oAuthService;

    @GetMapping("/{provider}/url")
    public ResponseEntity<ApiResponse<OAuthInitResponse>> getAuthUrl(
            @PathVariable("provider") String providerStr, HttpServletResponse httpResponse) {
        OAuthProvider provider = parseProvider(providerStr);
        OAuthInitResponse response = initiateBoundTransaction(provider, httpResponse);
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(ApiResponse.success("OAuth authorization URL generated", response));
    }

    @GetMapping("/{provider}")
    public ResponseEntity<?> initiateOAuth(
            @PathVariable("provider") String providerStr,
            @RequestHeader(value = "Accept", required = false) String acceptHeader,
            HttpServletResponse httpResponse) {
        OAuthProvider provider = parseProvider(providerStr);
        OAuthInitResponse response = initiateBoundTransaction(provider, httpResponse);

        // If accessed directly from browser navigation or non-JSON client, redirect 302 Found
        if (acceptHeader == null || !acceptHeader.contains("application/json") || acceptHeader.contains("text/html")) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FOUND)
                    .header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .location(java.net.URI.create(response.getAuthUrl()))
                    .build();
        }

        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(ApiResponse.success("OAuth authorization URL generated", response));
    }

    @GetMapping("/{provider}/callback")
    public ResponseEntity<ApiResponse<AuthResponse>> handleGetCallback(
            @PathVariable("provider") String providerStr,
            @RequestParam("code") String code,
            @RequestParam(value = "state", required = false) String state,
            HttpServletRequest request,
            HttpServletResponse response) {
        OAuthProvider provider = parseProvider(providerStr);
        validateCallbackInput(code, state);
        if (state == null || state.isBlank()) {
            throw new com.hyrrapp.common.exception.BadRequestException("State parameter is required");
        }
        try {
            AuthResponse authResponse = oAuthService.processCallback(provider, code, state, request, readBinding(request, state));
            return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .body(ApiResponse.success("OAuth authentication successful", authResponse));
        } finally {
            clearBindingCookie(response, state);
        }
    }

    @PostMapping("/{provider}/callback")
    public ResponseEntity<ApiResponse<AuthResponse>> handlePostProviderCallback(
            @PathVariable("provider") String providerStr,
            @RequestParam(value = "code", required = false) String codeParam,
            @RequestParam(value = "state", required = false) String stateParam,
            @RequestBody(required = false) OAuthCallbackRequest requestBody,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        OAuthProvider provider = OAuthProvider.valueOf(providerStr.toUpperCase());
        String code = (requestBody != null && requestBody.getCode() != null && !requestBody.getCode().isBlank())
                ? requestBody.getCode() : codeParam;
        String state = (requestBody != null && requestBody.getState() != null && !requestBody.getState().isBlank())
                ? requestBody.getState() : stateParam;

        validateCallbackInput(code, state);

        try {
            AuthResponse authResponse = oAuthService.processCallback(provider, code, state, httpRequest, readBinding(httpRequest, state));
            return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .body(ApiResponse.success("OAuth authentication successful", authResponse));
        } finally {
            clearBindingCookie(httpResponse, state);
        }
    }

    @PostMapping("/callback")
    public ResponseEntity<ApiResponse<AuthResponse>> handlePostCallback(
            @Valid @RequestBody OAuthCallbackRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        String state = request.getState();
        validateCallbackInput(request.getCode(), state);
        try {
            AuthResponse authResponse = oAuthService.processCallback(request.getProvider(), request.getCode(), state,
                    httpRequest, readBinding(httpRequest, state));
            return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .body(ApiResponse.success("OAuth authentication successful", authResponse));
        } finally {
            clearBindingCookie(httpResponse, state);
        }
    }

    @GetMapping("/linked")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<OAuthProvider>>> getLinkedProviders(
            @AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new com.hyrrapp.common.exception.UnauthorizedException("Authentication is required");
        }
        return ResponseEntity.ok(ApiResponse.success("Linked OAuth providers retrieved",
                oAuthService.getLinkedProviders(principal.getId())));
    }

    @PostMapping("/{provider}/link")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> linkProvider(
            @PathVariable("provider") String providerStr,
            @RequestParam(value = "code", required = false) String codeParam,
            @RequestParam(value = "state", required = false) String stateParam,
            @RequestBody(required = false) OAuthCallbackRequest requestBody,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        if (principal == null || principal.getId() == null) {
            throw new com.hyrrapp.common.exception.UnauthorizedException("Authentication is required");
        }
        OAuthProvider provider = parseProvider(providerStr);
        String code = (requestBody != null && requestBody.getCode() != null && !requestBody.getCode().isBlank())
                ? requestBody.getCode() : codeParam;
        String state = (requestBody != null && requestBody.getState() != null && !requestBody.getState().isBlank())
                ? requestBody.getState() : stateParam;

        validateCallbackInput(code, state);
        try {
            oAuthService.linkProvider(principal.getId(), provider, code, state, readBinding(httpRequest, state));
            return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .body(ApiResponse.success("OAuth provider linked successfully", null));
        } finally {
            clearBindingCookie(httpResponse, state);
        }
    }

    private OAuthInitResponse initiateBoundTransaction(OAuthProvider provider, HttpServletResponse response) {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        String binding = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        OAuthInitResponse authResponse = oAuthService.getAuthUrl(provider, binding);
        ResponseCookie cookie = ResponseCookie.from(cookieName(authResponse.getState()), binding)
                .httpOnly(true)
                .secure(true)
                .sameSite("Lax")
                .path("/api/auth/oauth")
                .maxAge(Duration.ofMinutes(5))
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return authResponse;
    }

    private OAuthProvider parseProvider(String provider) {
        if (provider == null || provider.isBlank() || provider.length() > 32) {
            throw new com.hyrrapp.common.exception.BadRequestException("OAuth provider is invalid");
        }
        try {
            return OAuthProvider.valueOf(provider.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new com.hyrrapp.common.exception.BadRequestException("OAuth provider is invalid");
        }
    }

    private void validateCallbackInput(String code, String state) {
        if (code == null || code.isBlank() || code.length() > 2048) {
            throw new com.hyrrapp.common.exception.BadRequestException("Authorization code is invalid");
        }
        if (state == null || state.isBlank() || state.length() > 256
                || !state.matches("^[A-Za-z0-9_-]+$")) {
            throw new com.hyrrapp.common.exception.BadRequestException("State parameter is invalid");
        }
    }

    private String readBinding(HttpServletRequest request, String state) {
        String expectedName = cookieName(state);
        if (request.getCookies() == null) return null;
        for (jakarta.servlet.http.Cookie cookie : request.getCookies()) {
            if (expectedName.equals(cookie.getName())) return cookie.getValue();
        }
        return null;
    }

    private void clearBindingCookie(HttpServletResponse response, String state) {
        if (state == null || state.isBlank() || state.length() > 256) return;
        ResponseCookie cookie = ResponseCookie.from(cookieName(state), "")
                .httpOnly(true)
                .secure(true)
                .sameSite("Lax")
                .path("/api/auth/oauth")
                .maxAge(Duration.ZERO)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private String cookieName(String state) {
        if (state == null || state.isBlank() || state.length() > 256) {
            throw new com.hyrrapp.common.exception.BadRequestException("OAuth state parameter is invalid");
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(state.getBytes(StandardCharsets.UTF_8));
            return COOKIE_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
