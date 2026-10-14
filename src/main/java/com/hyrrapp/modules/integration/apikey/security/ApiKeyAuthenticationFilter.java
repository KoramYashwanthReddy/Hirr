package com.hyrrapp.modules.integration.apikey.security;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.apikey.entity.PlatformApiKey;
import com.hyrrapp.modules.integration.apikey.service.PlatformApiKeyService;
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

        // Only authenticate if security context has not already been populated
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            String apiKeyHeader = extractApiKey(request);

            if (StringUtils.hasText(apiKeyHeader)) {
                Optional<PlatformApiKey> keyOpt = apiKeyService.authenticateKey(apiKeyHeader);
                if (keyOpt.isPresent()) {
                    PlatformApiKey key = keyOpt.get();
                    UserPrincipal principal = resolvePrincipal(key);
                    ApiKeyAuthenticationToken auth = new ApiKeyAuthenticationToken(key, principal, apiKeyHeader);
                    SecurityContextHolder.getContext().setAuthentication(auth);
                    log.debug("Successfully authenticated request with API key identifier={}", key.getKeyIdentifier());
                } else {
                    log.warn("Failed API key authentication attempt on URI: {}", request.getRequestURI());
                }
            }
        }

        filterChain.doFilter(request, response);
    }

    private String extractApiKey(HttpServletRequest request) {
        String xApiKey = request.getHeader(API_KEY_HEADER);
        if (StringUtils.hasText(xApiKey)) {
            return xApiKey.trim();
        }

        String authHeader = request.getHeader("Authorization");
        if (StringUtils.hasText(authHeader) && authHeader.startsWith("Bearer hyrr_")) {
            return authHeader.substring(7).trim();
        }

        return null;
    }

    private com.hyrrapp.modules.auth.security.UserPrincipal resolvePrincipal(PlatformApiKey key) {
        if (key.getOwnerUserId() != null) {
            return userRepository.findById(key.getOwnerUserId())
                    .map(com.hyrrapp.modules.auth.security.UserPrincipal::create)
                    .orElse(null);
        }
        return null;
    }
}
