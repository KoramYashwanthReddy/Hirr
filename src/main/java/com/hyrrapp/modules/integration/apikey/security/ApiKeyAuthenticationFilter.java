package com.hyrrapp.modules.integration.apikey.security;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.security.CustomUserDetailsService;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.config.RateLimitService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.integration.apikey.entity.PlatformApiKey;
import com.hyrrapp.modules.integration.apikey.model.ApiKeyScopePermission;
import com.hyrrapp.modules.integration.apikey.service.PlatformApiKeyService;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;
import java.util.Set;

/**
 * Filter that authenticates machine-to-machine HTTP requests carrying an API key
 * via the `X-API-Key` or `Authorization: Bearer hyrr_...` header.
 *
 * Placed in the filter chain before JwtAuthenticationFilter.
 * If a valid API key is presented, sets ApiKeyAuthenticationToken in SecurityContextHolder.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    public static final String API_KEY_HEADER = "X-API-Key";
    private final PlatformApiKeyService apiKeyService;
    private final com.hyrrapp.modules.auth.repository.UserRepository userRepository;
    private final CustomUserDetailsService userDetailsService;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final RateLimitService rateLimitService;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) throws ServletException {
        // Skip for OPTIONS and static web assets
        String path = request.getRequestURI();
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        return path.endsWith(".html") || path.endsWith(".css") || path.endsWith(".js")
                || path.endsWith(".png") || path.endsWith(".ico")
                || path.startsWith("/assets/") || path.startsWith("/app/");
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {

        String keyHeader = request.getHeader(API_KEY_HEADER);
        String authorization = request.getHeader("Authorization");
        boolean bearerKey = authorization != null && authorization.regionMatches(true, 0, "Bearer hyrr_", 0, 12);
        if (keyHeader == null && !bearerKey) {
            filterChain.doFilter(request, response);
            return;
        }
        if (keyHeader != null && StringUtils.hasText(authorization)) {
            reject(response, HttpServletResponse.SC_BAD_REQUEST, "Ambiguous authentication credentials");
            return;
        }
        String rawKey = keyHeader != null ? keyHeader.trim() : authorization.substring(7).trim();
        if (!StringUtils.hasText(rawKey) || SecurityContextHolder.getContext().getAuthentication() != null) {
            reject(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid API key");
            return;
        }
        Optional<PlatformApiKey> keyResult = apiKeyService.authenticateKey(rawKey);
        if (keyResult.isEmpty()) {
            reject(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid API key");
            return;
        }
        PlatformApiKey key = keyResult.get();
        UserPrincipal owner = resolvePrincipal(key);
        if (owner == null || !owner.isEnabled() || !owner.isAccountNonLocked()
                || !owner.isAccountNonExpired() || !owner.isCredentialsNonExpired()) {
            reject(response, HttpServletResponse.SC_UNAUTHORIZED, "API key owner is unavailable");
            return;
        }
        if (!validOwnership(key, owner, request)) {
            reject(response, HttpServletResponse.SC_FORBIDDEN, "API key ownership is no longer valid");
            return;
        }
        if (!allowedRoute(key, request)) {
            reject(response, HttpServletResponse.SC_FORBIDDEN, "API key scope does not authorize this endpoint");
            return;
        }
        int limit = key.getRateLimitPerMinute() == null ? 60 : key.getRateLimitPerMinute();
        if (limit < 1 || limit > 1000) {
            reject(response, HttpServletResponse.SC_FORBIDDEN, "API key rate policy is invalid");
            return;
        }
        RateLimitService.RateLimitResult rate = rateLimitService.checkLimit("api_key", key.getKeyIdentifier(), limit);
        if (!rate.allowed()) {
            response.setHeader("Retry-After", String.valueOf(Math.max(1, rate.resetSeconds())));
            reject(response, 429, "API key rate limit exceeded");
            return;
        }
        ApiKeyAuthenticationToken authentication = new ApiKeyAuthenticationToken(key, owner, rawKey);
        SecurityContextHolder.getContext().setAuthentication(authentication);
        try {
            filterChain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private boolean allowedRoute(PlatformApiKey key, HttpServletRequest request) {
        // This is the complete machine credential route contract. New endpoints
        // must be deliberately mapped to a scope before keys can reach them.
        String path = request.getRequestURI();
        try {
            return "GET".equalsIgnoreCase(request.getMethod())
                    && path.matches("^/api/v1/integrations/adapters(?:/[^/]+)?$")
                    && (key.getScopePermissions().contains(ApiKeyScopePermission.MANAGE_INTEGRATIONS)
                        || key.getScopePermissions().contains(ApiKeyScopePermission.PLATFORM_ADMIN));
        } catch (RuntimeException invalidScope) {
            return false;
        }
    }

    private boolean validOwnership(PlatformApiKey key, UserPrincipal owner, HttpServletRequest request) {
        if (key.getOwnershipScope() == IntegrationScope.COMPANY) {
            Long companyId = key.getCompanyId();
            String selectedCompany = request.getHeader("X-Company-ID");
            return companyId != null && companyId.toString().equals(selectedCompany)
                    && tenantAuthorizationService.isUserAuthorizedForTenant(owner.getId(), companyId);
        }
        if (request.getHeader("X-Company-ID") != null || request.getHeader("X-Tenant-ID") != null) return false;
        if (key.getOwnershipScope() == IntegrationScope.PERSONAL_USER) return true;
        try {
            return Set.of(IntegrationScope.PLATFORM, IntegrationScope.SYSTEM).contains(key.getOwnershipScope())
                    && Set.of(Role.ADMIN, Role.SUPER_ADMIN).contains(owner.getRole())
                    && key.getScopePermissions().contains(ApiKeyScopePermission.PLATFORM_ADMIN);
        } catch (RuntimeException invalidScope) {
            return false;
        }
    }

    private UserPrincipal resolvePrincipal(PlatformApiKey key) {
        if (key.getOwnerUserId() == null) return null;
        try {
            return userRepository.findById(key.getOwnerUserId())
                    .filter(user -> user.getEmail() != null)
                    .map(user -> userDetailsService.loadUserByUsername(user.getEmail()))
                    .filter(UserPrincipal.class::isInstance)
                    .map(UserPrincipal.class::cast)
                    .filter(principal -> key.getOwnerUserId().equals(principal.getId()))
                    .orElse(null);
        } catch (RuntimeException unavailableOwner) {
            return null;
        }
    }

    private void reject(HttpServletResponse response, int status, String message) throws IOException {
        SecurityContextHolder.clearContext();
        response.setStatus(status);
        response.setContentType("application/json");
        response.setHeader("Cache-Control", "no-store");
        response.getWriter().write("{\"success\":false,\"message\":\"" + message + "\"}");
    }
}
