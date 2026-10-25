package com.hyrrapp.profile.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.InternalServiceProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
public class InternalProfileAuthFilter extends OncePerRequestFilter {

    private final InternalServiceProperties internalServiceProperties;
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !path.startsWith("/internal/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String serviceKey = request.getHeader("X-Internal-Service-Key");
        String callerService = request.getHeader("X-Caller-Service");

        if (serviceKey == null || !serviceKey.equals(internalServiceProperties.getInternalServiceKey())) {
            log.warn("Blocked unauthorized internal request to {} with invalid service key", request.getRequestURI());
            writeErrorResponse(response, HttpStatus.FORBIDDEN, "FORBIDDEN_INTERNAL_ACCESS", "Invalid internal service credentials");
            return;
        }

        if (!internalServiceProperties.isCallerAllowed(callerService)) {
            log.warn("Blocked internal request to {} from unapproved caller: {}", request.getRequestURI(), callerService);
            writeErrorResponse(response, HttpStatus.FORBIDDEN, "FORBIDDEN_CALLER_SERVICE", "Caller service is not authorized");
            return;
        }

        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                callerService, null, List.of(new SimpleGrantedAuthority("ROLE_INTERNAL_SERVICE")));
        SecurityContextHolder.getContext().setAuthentication(authentication);

        filterChain.doFilter(request, response);
    }

    private void writeErrorResponse(HttpServletResponse response, HttpStatus status, String code, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ApiResponse<?> apiResponse = ApiResponse.error(code, message);
        response.getWriter().write(objectMapper.writeValueAsString(apiResponse));
    }
}
