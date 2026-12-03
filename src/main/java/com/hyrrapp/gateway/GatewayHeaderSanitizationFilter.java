package com.hyrrapp.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.config.CorrelationContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;

/**
 * Gateway filter that sanitizes incoming external requests, strips forged internal identity
 * assertions, and enforces quarantine on internal endpoints. X-Company-ID remains an untrusted
 * tenant selector; downstream tenant authorization must validate membership before use.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GatewayHeaderSanitizationFilter extends OncePerRequestFilter {

    private final GatewayProperties properties;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        if (!properties.isEnabled()) {
            filterChain.doFilter(request, response);
            return;
        }

        String uri = request.getRequestURI();

        // Check if direct external ingress to internal service endpoints is strictly blocked
        if (uri.startsWith("/internal/") && properties.isBlockDirectInternalAccess()) {
            log.warn("Blocked direct external access attempt to internal endpoint: {} from remote: {}",
                    uri, request.getRemoteAddr());
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);

            GatewayErrorResponse error = GatewayErrorResponse.builder()
                    .timestamp(Instant.now())
                    .status(HttpStatus.FORBIDDEN.value())
                    .code("FORBIDDEN_INTERNAL_ROUTE")
                    .message("Direct external access to internal service routes is prohibited")
                    .path(uri)
                    .correlationId(CorrelationContext.getCorrelationId())
                    .build();

            objectMapper.writeValue(response.getWriter(), error);
            return;
        }

        // Apply untrusted header sanitization wrapper for all public ingress paths
        if (properties.isStripUntrustedHeaders() && !uri.startsWith("/internal/")) {
            for (String headerName : SanitizedHeaderHttpServletRequestWrapper.UNTRUSTED_EXTERNAL_HEADERS) {
                if (request.getHeader(headerName) != null) {
                    log.warn("Stripped untrusted inbound header [{}] from external request on URI: {}", headerName, uri);
                }
            }

            SanitizedHeaderHttpServletRequestWrapper wrappedRequest = new SanitizedHeaderHttpServletRequestWrapper(request);
            filterChain.doFilter(wrappedRequest, response);
            return;
        }

        filterChain.doFilter(request, response);
    }
}
