package com.hyrrapp.billing.security;

import com.hyrrapp.common.communication.InternalServiceProperties;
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
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Filter that establishes authenticated principal and tenant context from either
 * a direct Bearer JWT token or a trusted, signed Gateway internal delegation.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BillingJwtAuthenticationFilter extends OncePerRequestFilter {

    private final BillingJwtTokenProvider tokenProvider;
    private final InternalServiceProperties internalProperties;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        try {
            boolean authenticated = false;

            // 1. Direct Bearer JWT Authentication
            String authHeader = request.getHeader("Authorization");
            if (StringUtils.hasText(authHeader) && authHeader.trim().regionMatches(true, 0, "Bearer ", 0, 7)) {
                String token = authHeader.trim().substring(7).trim();
                if (tokenProvider.validateToken(token)) {
                    Long userId = tokenProvider.getUserId(token);
                    String email = tokenProvider.getEmail(token);
                    String role = tokenProvider.getRole(token);
                    Long companyId = tokenProvider.getCompanyId(token);

                    BillingPrincipal principal = BillingPrincipal.builder()
                            .userId(userId)
                            .email(email)
                            .role(role)
                            .companyId(companyId)
                            .build();

                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                    SecurityContextHolder.getContext().setAuthentication(authentication);

                    if (companyId != null) {
                        InternalTenantContext.setTenantId(companyId);
                    }
                    authenticated = true;
                }
            }

            // 2. Trusted Internal Gateway Delegation (Validated by Pre-Shared Key)
            if (!authenticated) {
                String internalKeyHeader = request.getHeader(InternalTenantContext.HEADER_INTERNAL_KEY);
                String expectedKey = internalProperties.getInternalServiceKey();

                if (StringUtils.hasText(expectedKey) && StringUtils.hasText(internalKeyHeader)) {
                    byte[] expectedBytes = expectedKey.getBytes(StandardCharsets.UTF_8);
                    byte[] actualBytes = internalKeyHeader.trim().getBytes(StandardCharsets.UTF_8);

                    if (MessageDigest.isEqual(expectedBytes, actualBytes)) {
                        String userHeader = request.getHeader("X-Authenticated-User");
                        String userIdHeader = request.getHeader("X-User-Id");
                        String roleHeader = request.getHeader("X-User-Roles");
                        String tenantIdHeader = request.getHeader("X-Tenant-Id");
                        if (!StringUtils.hasText(tenantIdHeader)) {
                            tenantIdHeader = request.getHeader("X-Company-Id");
                        }

                        if (StringUtils.hasText(userHeader) || StringUtils.hasText(userIdHeader)) {
                            Long userId = null;
                            if (StringUtils.hasText(userIdHeader)) {
                                try {
                                    userId = Long.parseLong(userIdHeader.trim());
                                } catch (NumberFormatException ignored) {}
                            }
                            Long companyId = null;
                            if (StringUtils.hasText(tenantIdHeader)) {
                                try {
                                    companyId = Long.parseLong(tenantIdHeader.trim());
                                } catch (NumberFormatException ignored) {}
                            }

                            BillingPrincipal principal = BillingPrincipal.builder()
                                    .userId(userId)
                                    .email(userHeader != null ? userHeader.trim() : null)
                                    .role(roleHeader != null ? roleHeader.trim() : "USER")
                                    .companyId(companyId)
                                    .build();

                            UsernamePasswordAuthenticationToken authentication =
                                    new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
                            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                            SecurityContextHolder.getContext().setAuthentication(authentication);

                            if (companyId != null) {
                                InternalTenantContext.setTenantId(companyId);
                            }
                        }
                    }
                }
            }

            filterChain.doFilter(request, response);
        } finally {
            InternalTenantContext.clear();
        }
    }
}
