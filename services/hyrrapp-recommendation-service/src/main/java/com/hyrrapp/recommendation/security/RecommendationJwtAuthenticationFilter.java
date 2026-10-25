package com.hyrrapp.recommendation.security;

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
@RequiredArgsConstructor
public class RecommendationJwtAuthenticationFilter extends OncePerRequestFilter {

    private final RecommendationJwtTokenProvider tokenProvider;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        try {
            String jwt = extractJwtFromRequest(request);

            if (StringUtils.hasText(jwt) && tokenProvider.validateToken(jwt)) {
                Long userId = tokenProvider.getUserId(jwt);
                String email = tokenProvider.getEmail(jwt);
                String role = tokenProvider.getRole(jwt);
                Long companyId = tokenProvider.getCompanyId(jwt);

                RecommendationPrincipal principal = RecommendationPrincipal.of(userId, email, role, companyId);
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        principal.getAuthorities()
                );
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } else {
                // Check if gateway forwarded authenticated headers
                String userIdHeader = request.getHeader("X-User-Id");
                String userEmailHeader = request.getHeader("X-User-Email");
                if (StringUtils.hasText(userIdHeader) || StringUtils.hasText(userEmailHeader)) {
                    Long userId = null;
                    if (StringUtils.hasText(userIdHeader)) {
                        try {
                            userId = Long.parseLong(userIdHeader.trim());
                        } catch (NumberFormatException ignored) {
                        }
                    }
                    String role = request.getHeader("X-User-Role");
                    String companyIdHeader = request.getHeader("X-Company-Id");
                    Long companyId = null;
                    if (StringUtils.hasText(companyIdHeader)) {
                        try {
                            companyId = Long.parseLong(companyIdHeader.trim());
                        } catch (NumberFormatException ignored) {
                        }
                    }

                    RecommendationPrincipal principal = RecommendationPrincipal.of(
                            userId,
                            userEmailHeader != null ? userEmailHeader : ("user" + userId + "@hyrrapp.com"),
                            role != null ? role : "USER",
                            companyId
                    );
                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                            principal,
                            null,
                            principal.getAuthorities()
                    );
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
        } catch (Exception ex) {
            log.error("Could not set user authentication in recommendation security context: {}", ex.getMessage());
        }

        filterChain.doFilter(request, response);
    }

    private String extractJwtFromRequest(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}
