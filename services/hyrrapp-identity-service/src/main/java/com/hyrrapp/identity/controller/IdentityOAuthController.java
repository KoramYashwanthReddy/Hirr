package com.hyrrapp.identity.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.identity.dto.AuthResponse;
import com.hyrrapp.identity.security.IdentityUserPrincipal;
import com.hyrrapp.identity.service.IdentityAuthService;
import com.hyrrapp.identity.service.IdentityOAuthService;
import com.hyrrapp.identity.service.IdentityOAuthHandoffStore;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth/oauth")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "hyrrapp.identity", name = "native-auth-persistence-enabled", havingValue = "true")
public class IdentityOAuthController {
    private static final String COOKIE_PREFIX = "HYRR_OAUTH_TX_";
    private static final SecureRandom RANDOM = new SecureRandom();
    private final IdentityOAuthService oauthService;
    private final IdentityAuthService authService;
    private final IdentityOAuthHandoffStore handoffs;
    @Value("${hyrrapp.auth.refresh-cookie-secure:true}") private boolean secureCookie;
    @Value("${hyrrapp.jwt.refresh-expiration-ms:604800000}") private long refreshCookieMaxAgeMs;
    @Value("${hyrrapp.auth.oauth-frontend-callback-path:/oauth-callback}") private String frontendCallbackPath;

    @GetMapping("/{provider}/url")
    public ResponseEntity<ApiResponse<Map<String, String>>> url(@PathVariable String provider,
            @RequestParam(defaultValue = "LOGIN") String intent,
            @AuthenticationPrincipal IdentityUserPrincipal principal, HttpServletResponse response) {
        boolean linking = "LINK".equalsIgnoreCase(intent);
        if (!linking && !"LOGIN".equalsIgnoreCase(intent)) throw new BadRequestException("OAuth intent is invalid");
        if ("apple".equalsIgnoreCase(provider) && !secureCookie)
            throw new BadRequestException("Apple OAuth requires secure HTTPS cookies");
        Long userId = linking ? userId(principal) : null;
        String binding = randomBinding();
        String stateAndUrl = oauthService.createAuthorizationUrl(provider, binding, linking ? "LINK" : "LOGIN", userId);
        // State is carried in the provider URL; recover it for the browser-specific cookie name.
        String state = queryParam(stateAndUrl, "state");
        setBindingCookie(response, state, binding, provider);
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(ApiResponse.success("OAuth authorization URL generated",
                        Map.of("provider", provider.toUpperCase(java.util.Locale.ROOT), "authUrl", stateAndUrl, "state", state)));
    }

    @GetMapping("/{provider}")
    public ResponseEntity<?> start(@PathVariable String provider,
            @RequestHeader(value = "Accept", required = false) String accept, HttpServletResponse response) {
        ResponseEntity<ApiResponse<Map<String, String>>> generated = url(provider, "LOGIN", null, response);
        String authUrl = generated.getBody().getData().get("authUrl");
        if (accept == null || !accept.contains("application/json") || accept.contains("text/html"))
            return ResponseEntity.status(302).header(HttpHeaders.CACHE_CONTROL, "no-store").location(URI.create(authUrl)).build();
        return generated;
    }

    @GetMapping("/{provider}/callback")
    public ResponseEntity<ApiResponse<AuthResponse>> callbackGet(@PathVariable String provider,
            @RequestParam String code, @RequestParam String state, HttpServletRequest request, HttpServletResponse response) {
        return authenticateCallback(provider, code, state, request, response);
    }

    @PostMapping({"/{provider}/callback", "/callback"})
    public ResponseEntity<ApiResponse<AuthResponse>> callbackPost(@PathVariable(required = false) String provider,
            @RequestParam(required = false) String code, @RequestParam(required = false) String state,
            @RequestBody(required = false) CallbackRequest body, HttpServletRequest request, HttpServletResponse response) {
        String resolvedCode = body != null && StringUtils.hasText(body.code()) ? body.code() : code;
        String resolvedState = body != null && StringUtils.hasText(body.state()) ? body.state() : state;
        String resolvedProvider = body != null && StringUtils.hasText(body.provider()) ? body.provider() : provider;
        return authenticateCallback(resolvedProvider, resolvedCode, resolvedState, request, response);
    }

    @PostMapping(value = "/{provider}/callback", consumes = org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<?> callbackFormPost(@PathVariable String provider,
            @RequestParam String code, @RequestParam String state, HttpServletRequest request, HttpServletResponse response) {
        if (!"APPLE".equalsIgnoreCase(provider)) throw new BadRequestException("Form-post OAuth callback is not supported for this provider");
        validate(code, state);
        try {
            var completion = oauthService.completeFormPost(provider, code, state, readBinding(request, state));
            HandoffPayload handoff;
            if ("LINK".equals(completion.intent())) {
                handoff = new HandoffPayload("LINK", null, true);
            } else {
                AuthResponse auth = authService.loginWithExternalIdentity(completion.user(), request);
                if (auth.getRefreshToken() != null) setRefreshCookie(response, auth.getRefreshToken(), "Lax");
                auth.setRefreshToken(null);
                handoff = new HandoffPayload("LOGIN", auth, false);
            }
            String handoffHandle = handoffs.create(new IdentityOAuthHandoffStore.HandoffResult(
                    handoff.intent(), handoff.authentication(), handoff.linked()));
            setHandoffCookie(response, handoffHandle);
            response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
            response.setHeader(HttpHeaders.PRAGMA, "no-cache");
            return ResponseEntity.status(303).location(callbackLocation(request)).build();
        } finally {
            clearBindingCookie(response, state);
        }
    }

    @PostMapping("/{provider}/handoff")
    public ResponseEntity<ApiResponse<IdentityOAuthHandoffStore.HandoffResult>> handoff(@PathVariable String provider,
            HttpServletRequest request, HttpServletResponse response) {
        if (!"APPLE".equalsIgnoreCase(provider)) throw new BadRequestException("OAuth handoff is not supported for this provider");
        String handle = readCookie(request, "HYRR_OAUTH_HANDOFF");
        try {
            return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").header(HttpHeaders.PRAGMA, "no-cache")
                    .body(ApiResponse.success("OAuth handoff consumed", handoffs.consume(handle)));
        } finally {
            response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from("HYRR_OAUTH_HANDOFF", "")
                    .httpOnly(true).secure(secureCookie).sameSite("Lax").path("/api/auth/oauth")
                    .maxAge(Duration.ZERO).build().toString());
        }
    }

    @GetMapping("/linked")
    public ResponseEntity<ApiResponse<List<String>>> linked(@AuthenticationPrincipal IdentityUserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success("Linked OAuth providers retrieved", oauthService.linkedProviders(userId(principal))));
    }

    @PostMapping("/{provider}/link")
    public ResponseEntity<ApiResponse<Void>> link(@PathVariable String provider, @RequestParam(required = false) String code,
            @RequestParam(required = false) String state, @RequestBody(required = false) CallbackRequest body,
            @AuthenticationPrincipal IdentityUserPrincipal principal, HttpServletRequest request, HttpServletResponse response) {
        String resolvedCode = body != null && StringUtils.hasText(body.code()) ? body.code() : code;
        String resolvedState = body != null && StringUtils.hasText(body.state()) ? body.state() : state;
        String binding = readBinding(request, resolvedState);
        try { oauthService.link(userId(principal), provider, resolvedCode, resolvedState, binding); }
        finally { clearBindingCookie(response, resolvedState); }
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(ApiResponse.success("OAuth provider linked successfully", null));
    }

    private ResponseEntity<ApiResponse<AuthResponse>> authenticateCallback(String provider, String code, String state,
            HttpServletRequest request, HttpServletResponse response) {
        validate(code, state);
        try {
            var user = oauthService.authenticate(provider, code, state, readBinding(request, state));
            return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .body(ApiResponse.success("OAuth authentication successful", authService.loginWithExternalIdentity(user, request)));
        } finally { clearBindingCookie(response, state); }
    }

    private void validate(String code, String state) {
        if (!StringUtils.hasText(code) || code.length() > 2048) throw new BadRequestException("Authorization code is invalid");
        if (!StringUtils.hasText(state) || state.length() > 256 || !state.matches("^[A-Za-z0-9_-]+$"))
            throw new BadRequestException("OAuth state parameter is invalid");
    }
    private Long userId(IdentityUserPrincipal principal) {
        if (principal == null || principal.getId() == null) throw new UnauthorizedException("Authentication is required");
        return principal.getId();
    }
    private String randomBinding() { byte[] raw = new byte[32]; RANDOM.nextBytes(raw); return Base64.getUrlEncoder().withoutPadding().encodeToString(raw); }
    private void setBindingCookie(HttpServletResponse response, String state, String binding, String provider) {
        boolean apple = "apple".equalsIgnoreCase(provider);
        if (apple && !secureCookie) throw new BadRequestException("Apple OAuth requires secure HTTPS cookies");
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(cookieName(state), binding).httpOnly(true).secure(secureCookie)
                .sameSite(apple ? "None" : "Lax").path("/api/auth/oauth").maxAge(Duration.ofMinutes(5)).build().toString());
    }
    private void clearBindingCookie(HttpServletResponse response, String state) {
        if (!StringUtils.hasText(state) || state.length() > 256) return;
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(cookieName(state), "").httpOnly(true).secure(secureCookie)
                .sameSite("Lax").path("/api/auth/oauth").maxAge(Duration.ZERO).build().toString());
    }
    private String readBinding(HttpServletRequest request, String state) {
        return readCookie(request, cookieName(state));
    }
    private String readCookie(HttpServletRequest request, String name) {
        if (request.getCookies() != null) for (Cookie cookie : request.getCookies()) if (name.equals(cookie.getName())) return cookie.getValue();
        return null;
    }
    private void setHandoffCookie(HttpServletResponse response, String handle) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from("HYRR_OAUTH_HANDOFF", handle).httpOnly(true)
                .secure(secureCookie).sameSite("Lax").path("/api/auth/oauth").maxAge(Duration.ofSeconds(45)).build().toString());
    }
    private void setRefreshCookie(HttpServletResponse response, String token, String sameSite) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from("HYRR_REFRESH_TOKEN", token).httpOnly(true)
                .secure(secureCookie).sameSite(sameSite).path("/api").maxAge(Duration.ofMillis(refreshCookieMaxAgeMs)).build().toString());
    }
    private URI callbackLocation(HttpServletRequest request) {
        if (frontendCallbackPath == null || !frontendCallbackPath.startsWith("/") || frontendCallbackPath.startsWith("//")
                || frontendCallbackPath.contains("?") || frontendCallbackPath.contains("#") || frontendCallbackPath.contains("\\"))
            throw new IllegalStateException("OAuth frontend callback path must be a same-origin absolute path");
        return URI.create(request.getContextPath() + frontendCallbackPath + "?provider=apple&oauth_handoff=1");
    }
    private String cookieName(String state) {
        if (!StringUtils.hasText(state) || state.length() > 256) throw new BadRequestException("OAuth state parameter is invalid");
        try { return COOKIE_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(state.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception ex) { throw new IllegalStateException("SHA-256 is unavailable", ex); }
    }
    private String queryParam(String url, String name) {
        for (String pair : URI.create(url).getRawQuery().split("&")) {
            String[] parts = pair.split("=", 2);
            if (parts.length == 2 && name.equals(parts[0])) return java.net.URLDecoder.decode(parts[1], StandardCharsets.UTF_8);
        }
        throw new IllegalStateException("OAuth provider URL is missing state");
    }

    public record CallbackRequest(String provider, String code, String state) {}
    private record HandoffPayload(String intent, AuthResponse authentication, boolean linked) {}
}
