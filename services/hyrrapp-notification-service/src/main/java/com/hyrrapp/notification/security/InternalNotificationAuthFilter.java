package com.hyrrapp.notification.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Component
public class InternalNotificationAuthFilter extends OncePerRequestFilter {

    private final String expectedSecretKey;
    private final ObjectMapper objectMapper;

    private static final Set<String> APPROVED_CALLERS = Set.of(
            "identity", "identity-service", "hyrrapp-identity-service", "hirrapp-identity-service",
            "profile", "profile-service", "hyrrapp-profile-service",
            "jobs", "jobs-service", "hyrrapp-jobs-service",
            "company", "company-service", "hyrrapp-company-service",
            "application", "application-service", "hyrrapp-application-service",
            "billing", "billing-service", "hyrrapp-billing-service",
            "notification", "notification-service", "hyrrapp-notification-service",
            "gateway", "hyrrapp-gateway", "hirrapp-gateway",
            "monolith", "hyrrapp-monolith",
            "interview", "interview-service", "hyrrapp-interview-service", "hirrapp-interview",
            "social", "messaging", "recommendation"
    );

    public InternalNotificationAuthFilter(
            @Value("${hyrrapp.services.internal-service-key:internal-service-secret-key-min-32-chars-long}") String expectedSecretKey
    ) {
        this.expectedSecretKey = expectedSecretKey;
        this.objectMapper = new ObjectMapper().findAndRegisterModules();
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String path = request.getRequestURI();
        if (!path.startsWith("/internal/")) {
            filterChain.doFilter(request, response);
            return;
        }

        String providedKey = request.getHeader("X-Internal-Service-Key");
        if (providedKey == null) {
            providedKey = request.getHeader("X-Internal-Secret");
        }
        String callerService = request.getHeader("X-Caller-Service");

        if (!StringUtils.hasText(providedKey) || !providedKey.equals(expectedSecretKey)) {
            log.warn("Blocked unauthorized internal request to {} with invalid service key", path);
            sendError(response, HttpServletResponse.SC_FORBIDDEN, "UNAUTHORIZED_INTERNAL_CALL", "Invalid or missing internal service key");
            return;
        }

        if (StringUtils.hasText(callerService) && !APPROVED_CALLERS.contains(callerService.trim().toLowerCase())) {
            log.warn("Blocked internal request to {} from unapproved caller service '{}'", path, callerService);
            sendError(response, HttpServletResponse.SC_FORBIDDEN, "UNAUTHORIZED_CALLER_SERVICE", "Caller service identity is not authorized");
            return;
        }

        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                callerService != null ? callerService : "internal-caller",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_INTERNAL_SERVICE"), new SimpleGrantedAuthority("ROLE_ADMIN"))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);

        filterChain.doFilter(request, response);
    }

    private void sendError(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), Map.of(
                "success", false,
                "error", Map.of(
                        "code", code,
                        "message", message
                )
        ));
    }
}
