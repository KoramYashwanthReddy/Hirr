package com.hyrrapp.notification.security;

import com.hyrrapp.common.communication.InternalTenantContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Slf4j
@Component
public class NotificationJwtAuthenticationFilter extends OncePerRequestFilter {

    private final NotificationJwtTokenProvider tokenProvider;
    private final String expectedInternalServiceKey;

    public NotificationJwtAuthenticationFilter(
            NotificationJwtTokenProvider tokenProvider,
            @org.springframework.beans.factory.annotation.Value("${hyrrapp.services.internal-service-key:internal-service-secret-key-min-32-chars-long}") String expectedInternalServiceKey
    ) {
        this.tokenProvider = tokenProvider;
        this.expectedInternalServiceKey = expectedInternalServiceKey;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        boolean tenantBoundByJwt = false;
        try {
            String jwt = extractJwtFromRequest(request);
            Long resolvedCompanyId = null;

            if (StringUtils.hasText(jwt) && tokenProvider.validateToken(jwt)) {
                Long userId = tokenProvider.getUserId(jwt);
                String email = tokenProvider.getEmail(jwt);
                String role = tokenProvider.getRole(jwt);
                Long companyId = tokenProvider.getCompanyId(jwt);
                resolvedCompanyId = companyId;

                NotificationPrincipal principal = NotificationPrincipal.of(userId, email, role, companyId);
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        principal.getAuthorities()
                );
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } else {
                // Only accept gateway-propagated identity headers when accompanied by a verified internal service key
                String userIdHeader = request.getHeader("X-User-Id");
                String userEmailHeader = request.getHeader("X-User-Email");
                if (StringUtils.hasText(userIdHeader) || StringUtils.hasText(userEmailHeader)) {
                    String internalKey = request.getHeader("X-Internal-Service-Key");
                    if (internalKey == null) {
                        internalKey = request.getHeader("X-Internal-Secret");
                    }
                    if (StringUtils.hasText(internalKey) && internalKey.equals(expectedInternalServiceKey)) {
                        Long userId = null;
                        if (StringUtils.hasText(userIdHeader)) {
                            try {
                                userId = Long.parseLong(userIdHeader.trim());
                            } catch (NumberFormatException ignored) {
                            }
                        }
                        String role = request.getHeader("X-User-Role");
                        String companyIdStr = request.getHeader("X-Company-Id");
                        Long companyId = null;
                        if (StringUtils.hasText(companyIdStr)) {
                            try {
                                companyId = Long.parseLong(companyIdStr.trim());
                            } catch (NumberFormatException ignored) {
                            }
                        }
                        resolvedCompanyId = companyId;
                        NotificationPrincipal principal = NotificationPrincipal.of(userId, userEmailHeader, role, companyId);
                        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                                principal,
                                null,
                                principal.getAuthorities()
                        );
                        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    } else {
                        log.warn("Rejected unverified identity headers (X-User-Id / X-User-Role) on URI {} without valid gateway/internal key",
                                request.getRequestURI());
                    }
                }
            }

            if (resolvedCompanyId != null && InternalTenantContext.getCompanyId() == null) {
                InternalTenantContext.setTenantId(resolvedCompanyId);
                tenantBoundByJwt = true;
            }
        } catch (Exception ex) {
            log.error("Could not set user authentication in Notification Service context", ex);
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            if (tenantBoundByJwt) {
                InternalTenantContext.clear();
            }
        }
    }

    private String extractJwtFromRequest(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}
