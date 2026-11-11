package com.hyrrapp.modules.superadmin.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.service.PlatformGovernanceService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;

/**
 * Filter that enforces platform-wide maintenance mode.
 *
 * When maintenance mode is active, non-admin HTTP traffic is blocked with HTTP 503 Service Unavailable,
 * while preserving essential administrative recovery paths (Super Admin, auth, health, static assets)
 * so platform administrators are never locked out.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlatformMaintenanceFilter extends OncePerRequestFilter {

    private final PlatformGovernanceService platformGovernanceService;
    private final ObjectMapper objectMapper;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String method = request.getMethod();
        if ("OPTIONS".equalsIgnoreCase(method)) {
            return true;
        }

        String uri = request.getRequestURI();
        // Whitelisted administrative, recovery, health, and static asset routes
        return uri.startsWith("/api/super-admin") ||
               uri.startsWith("/api/v1/admin") ||
               uri.startsWith("/app/superadmin") ||
               uri.startsWith("/app/admin") ||
               uri.startsWith("/api/auth") ||
               uri.startsWith("/api/v1/auth") ||
               uri.startsWith("/actuator") ||
               uri.startsWith("/css/") ||
               uri.startsWith("/js/") ||
               uri.startsWith("/assets/") ||
               uri.startsWith("/landing/") ||
               uri.startsWith("/dist/") ||
               uri.equals("/") ||
               uri.equals("/index.html") ||
               uri.equals("/favicon.ico");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        if (platformGovernanceService.isMaintenanceActive()) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            boolean isAdmin = false;

            if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof UserPrincipal principal) {
                isAdmin = principal.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .anyMatch(role -> role.equals("ROLE_SUPER_ADMIN") || role.equals("ROLE_ADMIN"));
            }

            if (!isAdmin) {
                log.warn("Maintenance mode active: blocking non-admin request to URI={}", request.getRequestURI());
                response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setHeader("Retry-After", "300");

                Map<String, Object> errorBody = Map.of(
                        "success", false,
                        "error", Map.of(
                                "code", "MAINTENANCE_MODE_ACTIVE",
                                "message", "HirrApp is currently undergoing scheduled platform maintenance. Please try again shortly."
                        )
                );

                objectMapper.writeValue(response.getOutputStream(), errorBody);
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}
