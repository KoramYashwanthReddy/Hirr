package com.hyrrapp.messaging.security;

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
public class InternalMessagingAuthFilter extends OncePerRequestFilter {

    private final String expectedSecretKey;
    private final ObjectMapper objectMapper;

    private static final Set<String> APPROVED_CALLERS = Set.of(
            "identity", "identity-service", "profile", "jobs", "company", "application", "billing", "notification", "gateway", "monolith", "interview", "social", "recommendation"
    );

    public InternalMessagingAuthFilter(
            @Value("${hyrrapp.services.internal-service-key}") String expectedSecretKey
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
        String callerService = request.getHeader("X-Caller-Service");

        if (!StringUtils.hasText(providedKey) || !providedKey.equals(expectedSecretKey)) {
            log.warn("Blocked unauthorized internal request to {} with invalid service key", path);
            sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHORIZED_INTERNAL_CALL", "Invalid or missing internal service key");
            return;
        }

        if (!StringUtils.hasText(callerService) || !APPROVED_CALLERS.contains(callerService.toLowerCase())) {
            log.warn("Blocked internal request to {} from unapproved caller: {}", path, callerService);
            sendError(response, HttpServletResponse.SC_FORBIDDEN, "FORBIDDEN_CALLER", "Caller service is not authorized");
            return;
        }

        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                "internal:" + callerService,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_INTERNAL_SERVICE"))
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);

        filterChain.doFilter(request, response);
    }

    private void sendError(HttpServletResponse response, int status, String errorCode, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        Map<String, Object> errorBody = Map.of(
                "success", false,
                "error", errorCode,
                "message", message
        );
        response.getWriter().write(objectMapper.writeValueAsString(errorBody));
    }
}
