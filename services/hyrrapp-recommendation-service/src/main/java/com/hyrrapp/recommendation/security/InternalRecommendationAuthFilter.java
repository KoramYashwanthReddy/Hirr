package com.hyrrapp.recommendation.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Slf4j
@Component
public class InternalRecommendationAuthFilter extends OncePerRequestFilter {

    private final String expectedInternalKey;

    public InternalRecommendationAuthFilter(
            @Value("${hyrrapp.services.internal-service-key:internal-service-secret-key-min-32-chars-long}") String internalKey
    ) {
        this.expectedInternalKey = internalKey;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String path = request.getRequestURI();
        if (path.startsWith("/internal/")) {
            String providedKey = request.getHeader("X-Internal-Service-Key");
            String callerService = request.getHeader("X-Caller-Service");

            if (!StringUtils.hasText(providedKey) || !expectedInternalKey.equals(providedKey)) {
                log.warn("Blocked unauthorized internal request to '{}' from caller '{}'", path, callerService);
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json");
                response.getWriter().write("{\"success\":false,\"message\":\"Invalid or missing internal service key\"}");
                return;
            }

            RecommendationPrincipal internalPrincipal = RecommendationPrincipal.builder()
                    .id(0L)
                    .email(callerService != null ? callerService : "internal-caller")
                    .role("INTERNAL_SERVICE")
                    .enabled(true)
                    .authorities(List.of(new SimpleGrantedAuthority("ROLE_INTERNAL_SERVICE")))
                    .build();

            UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                    internalPrincipal,
                    null,
                    internalPrincipal.getAuthorities()
            );
            SecurityContextHolder.getContext().setAuthentication(auth);
        }

        filterChain.doFilter(request, response);
    }
}
