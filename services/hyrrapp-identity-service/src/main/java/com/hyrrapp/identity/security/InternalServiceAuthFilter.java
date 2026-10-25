package com.hyrrapp.identity.security;

import com.hyrrapp.common.communication.InternalServiceProperties;
import com.hyrrapp.common.communication.InternalTenantContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class InternalServiceAuthFilter extends OncePerRequestFilter {

    private final InternalServiceProperties internalServiceProperties;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String path = request.getRequestURI();
        if (path.startsWith("/internal/")) {
            String key = request.getHeader(InternalTenantContext.HEADER_INTERNAL_KEY);
            String caller = request.getHeader(InternalTenantContext.HEADER_CALLER_SERVICE);

            if (key != null && key.equals(internalServiceProperties.getInternalServiceKey())
                    && internalServiceProperties.isCallerAllowed(caller)) {

                UsernamePasswordAuthenticationToken internalAuth =
                        new UsernamePasswordAuthenticationToken(
                                caller,
                                null,
                                List.of(new SimpleGrantedAuthority("ROLE_INTERNAL_SERVICE"))
                        );
                SecurityContextHolder.getContext().setAuthentication(internalAuth);
            }
        }

        filterChain.doFilter(request, response);
    }
}
