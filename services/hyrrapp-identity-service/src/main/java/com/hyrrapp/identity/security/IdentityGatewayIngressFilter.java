package com.hyrrapp.identity.security;

import com.hyrrapp.common.communication.InternalServiceProperties;
import com.hyrrapp.common.communication.InternalTenantContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Restricts public identity APIs to authenticated gateway forwarding. */
@Component
@RequiredArgsConstructor
public class IdentityGatewayIngressFilter extends OncePerRequestFilter {

    private final InternalServiceProperties serviceProperties;

    @Value("${hyrrapp.security.gateway-only-auth:true}")
    private boolean gatewayOnlyAuth;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!gatewayOnlyAuth) return true;
        String path = request.getServletPath();
        if (!StringUtils.hasText(path)) path = request.getRequestURI();
        return !(path.startsWith("/api/auth/") || path.startsWith("/api/v1/identity/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String presentedKey = request.getHeader(InternalTenantContext.HEADER_INTERNAL_KEY);
        String caller = request.getHeader(InternalTenantContext.HEADER_CALLER_SERVICE);
        String configuredKey = serviceProperties.getInternalServiceKey();
        boolean validKey = StringUtils.hasText(configuredKey) && StringUtils.hasText(presentedKey)
                && MessageDigest.isEqual(configuredKey.getBytes(StandardCharsets.UTF_8),
                presentedKey.getBytes(StandardCharsets.UTF_8));
        boolean gatewayCaller = "hyrrapp-gateway".equalsIgnoreCase(caller)
                || "hirrapp-gateway".equalsIgnoreCase(caller);

        if (!validKey || !gatewayCaller || !serviceProperties.isCallerAllowed(caller)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Identity authentication APIs require trusted gateway ingress");
            return;
        }
        chain.doFilter(request, response);
    }
}
